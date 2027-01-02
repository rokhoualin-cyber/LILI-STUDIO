package com.example.qr

import com.example.data.model.SubscriptionDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Embedded local HTTP/1.1 onboarding portal so a phone on the same Wi-Fi network can scan
 * the QR code shown on TV/Tablet and submit an IPTV subscription directly into LILI STUDIO.
 *
 * Security properties (LILI STUDIO):
 *  - every QR session uses a fresh cryptographically random 128-bit token (never reused);
 *  - the exposed QR only contains the LAN portal URL + ephemeral token, never credentials;
 *  - the session expires after [SESSION_TTL_MS] and accepts exactly one submission;
 *  - tokens are compared in constant time and request bodies are strictly size-limited.
 */
class LocalQrOnboardingServer(
    private val scope: CoroutineScope,
    private val onSubscriptionReceived: (SubscriptionDraft) -> Unit
) {
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val secureRandom = SecureRandom()
    @Volatile private var sessionToken: String = ""
    @Volatile private var expiresAtMs: Long = 0L
    private val consumed = AtomicBoolean(true)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    var activeUrl: String? = null
        private set

    fun start(): String? {
        stop()
        // A localhost QR is unusable from a phone. Do not display a QR
        // unless the TV has a real LAN address reachable by another device.
        val ip = findLocalIpv4Address() ?: return null
        val socket = runCatching { ServerSocket(8488) }.getOrElse {
            runCatching { ServerSocket(0) }.getOrNull()
        } ?: return null

        val freshToken = ByteArray(16).also(secureRandom::nextBytes)
            .joinToString("") { "%02x".format(it) }
        sessionToken = freshToken
        expiresAtMs = System.currentTimeMillis() + SESSION_TTL_MS
        consumed.set(false)
        serverSocket = socket
        val url = "http://$ip:${socket.localPort}/lilistudio?t=$freshToken"
        activeUrl = url

        acceptJob = scope.launch(Dispatchers.IO) {
            while (!socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch { handleClient(client) }
            }
        }
        return url
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        activeUrl = null
        sessionToken = ""
        expiresAtMs = 0L
        consumed.set(true)
    }

    /** Exposed for tests: milliseconds until the current QR session expires (0 when inactive). */
    fun remainingValidityMs(nowMs: Long = System.currentTimeMillis()): Long =
        (expiresAtMs - nowMs).coerceAtLeast(0L)

    private fun isTokenValid(candidate: String?): Boolean {
        val expected = sessionToken
        if (candidate.isNullOrEmpty() || expected.isEmpty()) return false
        return MessageDigest.isEqual(
            candidate.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8)
        )
    }

    private fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        sessionToken.isEmpty() || nowMs > expiresAtMs

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0).orEmpty()
            val path = parts.getOrNull(1).orEmpty()

            var contentLength = 0
            while (true) {
                val header = reader.readLine() ?: break
                if (header.isEmpty()) break
                if (header.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = header.substringAfter(":").trim().toIntOrNull() ?: 0
                }
            }

            val bodyTooLarge = contentLength > MAX_BODY_CHARS
            val body = if (method == "POST" && contentLength > 0 && !bodyTooLarge) {
                val buf = CharArray(contentLength)
                var readTotal = 0
                while (readTotal < buf.size) {
                    val r = reader.read(buf, readTotal, buf.size - readTotal)
                    if (r <= 0) break
                    readTotal += r
                }
                String(buf, 0, readTotal)
            } else ""

            val writer = OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8)
            when {
                method == "GET" && path.substringBefore('?') == "/portal.js" -> {
                    writeHttpResponse(writer, 200, "application/javascript; charset=utf-8", PORTAL_JS)
                }
                method == "GET" && path.substringBefore('?') == "/lilistudio" -> {
                    val token = queryParam(path, "t")
                    when {
                        !isTokenValid(token) ->
                            writeHttpResponse(writer, 403, "text/plain; charset=utf-8", "Session QR invalide")
                        isExpired() ->
                            writeHttpResponse(writer, 410, "text/plain; charset=utf-8", "QR expiré. Générez un nouveau QR sur la TV.")
                        else ->
                            writeHttpResponse(writer, 200, "text/html; charset=utf-8", buildMobilePortalHtml())
                    }
                }
                method == "POST" && path.substringBefore('?') == "/api/subscribe" -> {
                    val token = queryParam(path, "t")
                    when {
                        !isTokenValid(token) -> writeHttpResponse(
                            writer, 403, "application/json; charset=utf-8",
                            """{"ok":false,"message":"Session QR invalide"}"""
                        )
                        isExpired() -> writeHttpResponse(
                            writer, 410, "application/json; charset=utf-8",
                            """{"ok":false,"message":"QR expiré. Générez un nouveau QR sur la TV."}"""
                        )
                        bodyTooLarge -> writeHttpResponse(
                            writer, 413, "application/json; charset=utf-8",
                            """{"ok":false,"message":"Données trop volumineuses"}"""
                        )
                        consumed.get() -> writeHttpResponse(
                            writer, 409, "application/json; charset=utf-8",
                            """{"ok":false,"message":"Ce QR a déjà été utilisé. Générez un nouveau QR sur la TV."}"""
                        )
                        else -> {
                            val draft = parseFormOrJson(body)
                            if (draft != null && draft.serverUrl.isNotBlank()) {
                                if (!consumed.compareAndSet(false, true)) {
                                    writeHttpResponse(
                                        writer, 409, "application/json; charset=utf-8",
                                        """{"ok":false,"message":"Ce QR a déjà été utilisé. Générez un nouveau QR sur la TV."}"""
                                    )
                                } else {
                                    val accepted = runCatching { onSubscriptionReceived(draft) }.isSuccess
                                    if (!accepted) consumed.set(false)
                                    writeHttpResponse(
                                        writer,
                                        if (accepted) 200 else 500,
                                        "application/json; charset=utf-8",
                                        if (accepted) """{"ok":true,"message":"Abonnement transmis à LILI STUDIO"}"""
                                        else """{"ok":false,"message":"Échec de l'enregistrement dans LILI STUDIO"}"""
                                    )
                                }
                            } else {
                                writeHttpResponse(
                                    writer,
                                    400,
                                    "application/json; charset=utf-8",
                                    """{"ok":false,"message":"URL serveur requise"}"""
                                )
                            }
                        }
                    }
                }
                else -> {
                    writeHttpResponse(writer, 404, "text/plain; charset=utf-8", "Not Found")
                }
            }
            writer.flush()
        }
    }

    private fun queryParam(requestTarget: String, key: String): String? {
        val query = requestTarget.substringAfter('?', "")
        return query.split("&").firstNotNullOfOrNull { pair ->
            val index = pair.indexOf('=')
            if (index <= 0) null else {
                val name = URLDecoder.decode(pair.substring(0, index), "UTF-8")
                if (name == key) URLDecoder.decode(pair.substring(index + 1), "UTF-8") else null
            }
        }
    }

    private fun parseFormOrJson(body: String): SubscriptionDraft? {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return null
        val draft: SubscriptionDraft = if (trimmed.startsWith("{")) {
            val rawText = jsonStringField(trimmed, "rawText").ifBlank { jsonStringField(trimmed, "text") }
            if (rawText.isNotBlank()) {
                draftFromRawText(rawText) ?: return null
            } else {
                runCatching { json.decodeFromString<SubscriptionDraft>(trimmed) }.getOrNull() ?: return null
            }
        } else {
            val params = trimmed.split("&").mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null else {
                    val k = runCatching { URLDecoder.decode(pair.substring(0, idx), "UTF-8") }.getOrDefault(pair.substring(0, idx))
                    val v = runCatching { URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }.getOrDefault(pair.substring(idx + 1))
                    k to v
                }
            }.toMap()
            val rawText = params["rawText"] ?: params["text"] ?: params["payload"] ?: ""
            if (rawText.isNotBlank() && params["serverUrl"].isNullOrBlank()) {
                draftFromRawText(rawText) ?: return null
            } else {
                val server = params["serverUrl"] ?: params["url"] ?: return null
                SubscriptionDraft(
                    name = params["name"].orEmpty().ifBlank { "Abonnement Mobile" },
                    type = params["type"].orEmpty().ifBlank { "XTREAM" },
                    serverUrl = server,
                    username = params["username"].orEmpty(),
                    password = params["password"].orEmpty(),
                    macAddress = params["macAddress"].orEmpty()
                )
            }
        }
        // If the fields are incomplete (pasted link/message, Stalker coller sans MAC, etc.)
        // try the universal parser on the raw URL or text.
        val complete = when (draft.resolvedType()) {
            com.example.data.model.SubscriptionType.XTREAM -> draft.serverUrl.isNotBlank() && draft.username.isNotBlank() && draft.password.isNotBlank()
            com.example.data.model.SubscriptionType.STALKER -> draft.serverUrl.isNotBlank() && draft.macAddress.isNotBlank()
            else -> draft.serverUrl.isNotBlank()
        }
        if (complete) return draft
        return draftFromRawText(draft.serverUrl) ?: draft.takeIf { it.serverUrl.isNotBlank() }
    }

    /** Extracts a string field (top-level or nested) from JSON without org.json, which is unavailable in JVM unit tests. */
    private fun jsonStringField(jsonText: String, field: String): String {
        return runCatching {
            val root = Json.parseToJsonElement(jsonText)
            fun find(element: kotlinx.serialization.json.JsonElement, depth: Int): String? {
                if (depth > 4) return null
                val obj = element as? kotlinx.serialization.json.JsonObject ?: return null
                val direct = obj[field] as? kotlinx.serialization.json.JsonPrimitive
                if (direct != null && direct.isString) return direct.content
                for ((_, value) in obj) {
                    if (value is kotlinx.serialization.json.JsonObject) {
                        val nested = find(value, depth + 1)
                        if (!nested.isNullOrBlank()) return nested
                    } else if (value is kotlinx.serialization.json.JsonArray) {
                        for (item in value) {
                            val nested = find(item, depth + 1)
                            if (!nested.isNullOrBlank()) return nested
                        }
                    }
                }
                return null
            }
            find(root, 0).orEmpty()
        }.getOrDefault("")
    }

    private fun draftFromRawText(raw: String): SubscriptionDraft? {
        val parsed = UniversalSubscriptionParser.parse(raw) ?: return null
        if (parsed.type == "unknown") return null
        val playlist = parsed.type == "m3u" || parsed.type == "m3u8"
        val server = if (playlist) parsed.playlistUrl.ifBlank { parsed.server } else parsed.server
        if (server.isBlank()) return null
        return SubscriptionDraft(
            name = parsed.name.ifBlank { "Abonnement Mobile" },
            type = when (parsed.type) {
                "xtream" -> "XTREAM"
                "stalker" -> "STALKER"
                "m3u8" -> "M3U8"
                else -> "M3U"
            },
            serverUrl = server,
            username = parsed.username,
            password = parsed.password,
            macAddress = parsed.mac
        )
    }

    private fun writeHttpResponse(
        writer: OutputStreamWriter,
        statusCode: Int,
        contentType: String,
        body: String
    ) {
        val statusText = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            else -> "Not Found"
        }
        val bytes = body.toByteArray(Charsets.UTF_8)
        writer.write("HTTP/1.1 $statusCode $statusText\r\n")
        writer.write("Content-Type: $contentType\r\n")
        writer.write("Content-Length: ${bytes.size}\r\n")
        writer.write("Connection: close\r\n\r\n")
        writer.write(body)
    }

    private fun findLocalIpv4Address(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            val candidates = java.util.Collections.list(interfaces)
                .filter { iface ->
                    iface.isUp && !iface.isLoopback &&
                        !iface.name.contains("tun", ignoreCase = true) &&
                        !iface.name.contains("ppp", ignoreCase = true) &&
                        !iface.name.contains("vpn", ignoreCase = true)
                }
                .sortedBy { iface ->
                    when {
                        iface.name.startsWith("wlan", ignoreCase = true) -> 0
                        iface.name.startsWith("wifi", ignoreCase = true) -> 0
                        iface.name.startsWith("eth", ignoreCase = true) -> 1
                        iface.name.startsWith("en", ignoreCase = true) -> 1
                        else -> 2
                    }
                }
            for (iface in candidates) {
                for (addr in java.util.Collections.list(iface.inetAddresses)) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        return@runCatching addr.hostAddress
                    }
                }
            }
            null
        }.getOrNull()
    }

    private fun buildMobilePortalHtml(): String = """
        <!DOCTYPE html>
        <html lang="fr">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>LILI STUDIO — Ajout Rapide</title>
          <style>
            body { margin:0; font-family: -apple-system, BlinkMacSystemFont, sans-serif; background: radial-gradient(circle at top, #0f2143, #040914); color:#f8fafc; min-height:100vh; display:flex; justify-content:center; align-items:center; padding:20px; }
            .card { width:100%; max-width:440px; background:rgba(9,20,40,0.92); border:1px solid rgba(212,175,55,0.4); border-radius:20px; padding:26px; box-shadow:0 24px 60px rgba(0,0,0,0.6); }
            .brand { text-align:center; font-size:26px; letter-spacing:3px; font-weight:700; margin-bottom:6px; }
            .gold { color:#d4af37; }
            .sub { text-align:center; color:#94a3b8; font-size:13px; margin-bottom:22px; }
            label { display:block; font-size:12px; color:#cbd5e1; margin-bottom:6px; margin-top:14px; }
            input, select { width:100%; box-sizing:border-box; padding:12px 14px; border-radius:12px; border:1px solid rgba(212,175,55,0.28); background:#081226; color:#f8fafc; font-size:15px; outline:none; }
            button { width:100%; margin-top:22px; padding:14px; border:none; border-radius:14px; background:linear-gradient(135deg,#f3e5ab,#d4af37); color:#040914; font-weight:700; font-size:15px; cursor:pointer; }
            .msg { margin-top:14px; text-align:center; font-size:14px; color:#10b981; }
            textarea { width:100%; box-sizing:border-box; padding:12px 14px; border-radius:12px; border:1px solid rgba(212,175,55,0.28); background:#081226; color:#f8fafc; font-size:13px; font-family:ui-monospace,monospace; outline:none; }
            .smart { border:1px solid rgba(212,175,55,0.35); border-radius:14px; padding:12px; margin-bottom:18px; background:rgba(8,18,38,0.7); }
            .smart-title { color:#f3e5ab; font-size:13px; font-weight:700; margin-bottom:6px; }
            .smart p { color:#94a3b8; font-size:11.5px; line-height:1.5; margin:0 0 8px; }
            .smart-btn { margin-top:10px !important; padding:11px !important; font-size:13px !important; }
            .smart-status { min-height:1.1em; color:#f3e5ab; font-size:12px; margin-top:8px; }
          </style>
        </head>
        <body data-token="$sessionToken">
          <div class="card">
            <div class="brand">LILI <span class="gold">STUDIO</span></div>
            <div class="sub">Ajout sécurisé d'abonnement IPTV uniquement (aucun accès aux réglages TV)</div>
            <div class="smart">
              <div class="smart-title">Lire un abonnement (détection automatique)</div>
              <p>Collez n'importe quel lien ou message : M3U / M3U8, Xtream (get.php, player_api.php, xtream://), Stalker + adresse MAC, JSON ou QR. Les champs se remplissent automatiquement.</p>
              <textarea id="smart-text" rows="4" placeholder="Ex. : http://host:8080/get.php?username=...&amp;password=... ou le message complet du fournisseur"></textarea>
              <button type="button" id="smart-apply" class="smart-btn">Analyser et remplir</button>
              <div id="smart-status" class="smart-status"></div>
            </div>
            <form id="f">
              <label>Protocole</label>
              <select id="type" onchange="toggleFields()">
                <option value="XTREAM">Xtream Codes</option>
                <option value="M3U">Playlist M3U</option>
                <option value="M3U8">Flux M3U8</option>
                <option value="STALKER">Portail Stalker (MAC)</option>
              </select>
              <label>Nom de l'abonnement</label>
              <input id="name" placeholder="Mon Abonnement Cinéma" />
              <label>URL du serveur / Playlist</label>
              <input id="serverUrl" required placeholder="http://exemple.com:8080" />
              <div id="xtreamFields">
                <label>Nom d'utilisateur</label>
                <input id="username" placeholder="Utilisateur" />
                <label>Mot de passe</label>
                <input id="password" type="password" placeholder="Mot de passe" />
              </div>
              <div id="stalkerFields" style="display:none;">
                <label>Adresse MAC</label>
                <input id="macAddress" placeholder="00:1A:79:XX:XX:XX" />
              </div>
              <button type="submit">Envoyer vers LILI STUDIO</button>
              <div id="msg" class="msg"></div>
            </form>
          </div>
          <script>
            function toggleFields() {
              const t = document.getElementById('type').value;
              document.getElementById('xtreamFields').style.display = t === 'XTREAM' ? 'block' : 'none';
              document.getElementById('stalkerFields').style.display = t === 'STALKER' ? 'block' : 'none';
            }
            document.getElementById('f').addEventListener('submit', async (e) => {
              e.preventDefault();
              const payload = {
                type: document.getElementById('type').value,
                name: document.getElementById('name').value,
                serverUrl: document.getElementById('serverUrl').value,
                username: document.getElementById('username').value,
                password: document.getElementById('password').value,
                macAddress: document.getElementById('macAddress').value
              };
              const res = await fetch('/api/subscribe?t=$sessionToken', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(payload)
              });
              const data = await res.json();
              document.getElementById('msg').innerText = data.message || 'Envoyé !';
            });
          </script>
          <script src="/portal.js" defer></script>
        </body>
        </html>
    """.trimIndent()


    private companion object {
        /** QR pairing sessions stay valid for 10 minutes. */
        const val SESSION_TTL_MS = 10 * 60 * 1000L
        /** Maximum accepted onboarding POST body (characters). */
        const val MAX_BODY_CHARS = 16_384
        /** Universal subscription detector bundled for the LAN onboarding page. */
        const val PORTAL_JS = "(()=>{var G=new Set([\"xtream\",\"xc\",\"xciptv\",\"xtreamcodes\",\"xtreamcode\",\"xcode\"]),Z=new Set([\"stb\",\"stalker\",\"mag\",\"portal\"]),ee=new Set([\"m3u\",\"m3u8\",\"playlist\"]),T=new Set([\"get.php\",\"player_api.php\",\"panel_api.php\"]),H=/[\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u206F\\uFEFF\\u00A0]/g,te=/(?:https?|xtream|xc|xciptv|xtreamcodes|xtreamcode|xcode|stb|stalker|mag|portal|m3u8|m3u|playlist):\\/\\/[^\\s<>\"'`]+/i,K=/^(?:(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,}|(?:\\d{1,3}\\.){3}\\d{1,3})(?::\\d{1,5})?(?:[/?#]\\S*)?\$/i,se=/(?:^|[^0-9a-f])([0-9a-f]{2})([:\\-]?)([0-9a-f]{2})\\2([0-9a-f]{2})\\2([0-9a-f]{2})\\2([0-9a-f]{2})\\2([0-9a-f]{2})(?=\$|[^0-9a-f])/i;function re(e){return String(e!=null?e:\"\").replace(H,\" \").replace(/\\r\\n?/g,`\n`).trim()}function v(e){return String(e!=null?e:\"\").replace(H,\"\").replace(/[\\r\\n\\t]+/g,\" \").trim()}function z(e){let s=e.replace(/\\+/g,\"%2B\");try{return decodeURIComponent(s)}catch{try{return decodeURIComponent(e)}catch{return e}}}function U(e){let s=v(e),r=s.replace(/[^0-9a-fA-F]/g,\"\").toUpperCase();return r.length===12?r.match(/.{2}/g).join(\":\"):s.replace(/-/g,\":\").toUpperCase()}function E(e){let s=v(e).replace(/&amp;/gi,\"&\");if(s=s.replace(/^[(\"'<\\[]+/,\"\").replace(/[)\"'>,.;!?]+\$/,\"\"),!s)return null;let r=\"\",n=/^([a-z][a-z0-9+.-]*):\\/\\/(.*)\$/i.exec(s);if(n){let x=n[1].toLowerCase(),k=n[2];if(G.has(x))r=\"xtream\",s=\"http://\"+k;else if(Z.has(x))r=\"stalker\",s=\"http://\"+k;else if(ee.has(x))r=x===\"m3u8\"?\"m3u8\":\"m3u\",s=\"http://\"+k;else if(x===\"http\"||x===\"https\")s=x+\"://\"+k;else return null}else{if(s=s.replace(/^\\/\\//,\"\"),/^[a-z][a-z0-9+.-]*:\\/\\//i.test(s)||!K.test(s))return null;s=\"http://\"+s}let t=/^(https?):\\/\\/([^/?#]*)([^?#]*)(\\?[^#]*)?(#.*)?\$/i.exec(s);if(!t)return null;let o=t[1].toLowerCase(),i=t[2]||\"\",c=\"\",p=i.lastIndexOf(\"@\");if(p>=0&&(c=i.slice(0,p),i=i.slice(p+1)),!i)return null;let l=i.toLowerCase(),f=t[3]||\"\",a=new URLSearchParams((t[4]||\"\").replace(/^\\?/,\"\")),u=i.replace(/:\\d+\$/,\"\").toLowerCase(),S=`\${o}://\${i}\${f}\${t[4]||\"\"}`;return a.__hint=r,{scheme:o,userinfo:c,host:i,path:f,query:a,full:S}}function ne(e){return(e.query.__hint||\"\").toLowerCase()}function C(e,s){let r=new Map;e.forEach((n,t)=>{let o=t.toLowerCase();r.has(o)||r.set(o,n)});for(let n of s){let t=r.get(n);if(t!==void 0&&t.trim()!==\"\")return v(t)}return\"\"}function ae(e){return e.split(\"/\").filter(s=>s.length>0).map(z)}function R(e,s){let r=s.length?\"/\"+s.map(encodeURIComponent).join(\"/\"):\"\";return`\${e.scheme}://\${e.host}\${r}`}function B(e,s){let r=ne(e),n=ae(e.path),t=e.path.split(\"/\").filter(m=>m.length>0),o=(n[n.length-1]||\"\").toLowerCase(),i=\"/\"+n.join(\"/\"),c=e.query,p=C(c,[\"username\",\"user\",\"login\"]),l=C(c,[\"password\",\"pass\",\"pwd\"]),f=\"\",a=\"\";if(e.userinfo){let m=e.userinfo.indexOf(\":\");f=v(z(m>=0?e.userinfo.slice(0,m):e.userinfo)),a=m>=0?v(z(e.userinfo.slice(m+1))):\"\"}let g=-1;for(let m=0;m<t.length;m++){let b=n[m].toLowerCase();if(b===\"live\"||b===\"movie\"||b===\"series\"){t.length>m+2&&n[m+1]&&n[m+2]&&(g=m);break}}let u=g>=0?v(n[g+1]):\"\",y=g>=0?v(n[g+2]):\"\",S=T.has(o),x=r===\"stalker\"||/\\/stalker_portal(?:\\/|\$)/i.test(i)||/\\/portal\\.php\$/i.test(i)||/\\/server\\/load\\.php\$/i.test(i)||/^\\/c\\/?\$/i.test(e.path)&&!p&&!l&&!f;if(!x&&(f||p&&l||p&&o===\"get.php\"||l&&o===\"get.php\"||u)){let m,b=\"\",\$=\"\";return f?(b=f,\$=a,m=o.endsWith(\".php\")?t.slice(0,-1):t):p||l?(b=p,\$=l,m=o.endsWith(\".php\")?t.slice(0,-1):t):(b=u,\$=y,m=t.slice(0,g)),w(\"xtream\",R(e,m),b,\$,\"\",\"\",e.host,e.full,s)}if(x){let m=e.full.split(\"#\")[0].split(\"?\")[0].replace(/\\/+\$/,\"\");return w(\"stalker\",m,\"\",\"\",M(s),\"\",e.host,e.full,s)}if(r===\"xtream\"||S){let m=S?t.slice(0,-1):t,b=F(s);return w(\"xtream\",R(e,m),b.username,b.password,\"\",\"\",e.host,e.full,s)}let k=r===\"m3u8\"||/\\.m3u8\$/i.test(o)?\"m3u8\":/\\.m3u\$/i.test(o)||r===\"m3u\"?\"m3u\":\"\";if(k)return w(k,e.full,\"\",\"\",\"\",e.full,e.host,e.full,s);let _=C(c,[\"type\",\"output\",\"format\"]).toLowerCase(),D=/(^|_)(m3u8?|m3u_plus)(\$|_)/.test(_)||_===\"m3u8\"||_===\"m3u\",J=o.endsWith(\".php\")&&!T.has(o),Q=/\\/(?:getlist|playlist|playlists|list|lists|download|x)/i.test(i),X=new Set;c.forEach((m,b)=>X.add(b.toLowerCase()));let Y=[\"token\",\"api_key\",\"apikey\",\"key\",\"code\",\"hash\",\"auth\"].some(m=>X.has(m));if(D)return w(\"m3u\",e.full,\"\",\"\",\"\",e.full,e.host,e.full,s);let P=F(s);if(P.username&&P.password){let m=o.endsWith(\".php\")?t.slice(0,-1):t;return w(\"xtream\",R(e,m),P.username,P.password,\"\",\"\",e.host,e.full,s)}return o===\"getlist\"||J||Q||Y&&(e.path.length>1||e.query.toString().length>0)&&![\"index.php\",\"\"].includes(o)?w(\"m3u\",e.full,\"\",\"\",\"\",e.full,e.host,e.full,s):w(\"unknown\",e.full,\"\",\"\",\"\",\"\",e.host,e.full,s)}function M(e){let s=/(?:mac(?:\\s*address)?|mac_address|adresse\\s*mac|sn)\\s*[:=]\\s*([0-9a-f:\\- ]{12,23})/i.exec(e);if(s){let n=U(s[1]);if(/^([0-9A-F]{2}:){5}[0-9A-F]{2}\$/.test(n))return n}let r=se.exec(e);if(r){let n=U(r[0].replace(/^[^0-9a-f]/i,\"\"));if(/^([0-9A-F]{2}:){5}[0-9A-F]{2}\$/.test(n))return n}return\"\"}function j(e){var o,i,c,p,l,f,a,g;let s=((i=(o=/(?:^|\\n)\\s*(?:host|hôte|server|serveur|url|link|lien|address|adresse|السيرفر|السرفر|الرابط|الخادم|العنوان)\\s*[:=]\\s*(\\S+)/i.exec(e))==null?void 0:o[1])==null?void 0:i.trim())||\"\",r=((p=(c=/(?:^|\\n)\\s*(?:username|user\\s*name|user|login|identifiant|utilisateur|المستخدم|اسم\\s*المستخدم|اليوزر|اليوزرنيم|المستعمل)\\s*[:=]\\s*(\\S+)/i.exec(e))==null?void 0:c[1])==null?void 0:p.trim())||\"\",n=((f=(l=/(?:^|\\n)\\s*(?:password|pass|pwd|mot\\s*de\\s*passe?|كلمة\\s*(?:ال)?(?:مرور|السر|السر)|الباسورد|باسورد|كلمة\\s*المرور)\\s*[:=]\\s*(\\S+)/i.exec(e))==null?void 0:l[1])==null?void 0:f.trim())||\"\",t=((g=(a=/(?:^|\\n)\\s*(?:name|nom|label|title|titre|الاسم|اسم)\\s*[:=]\\s*(.+)/i.exec(e))==null?void 0:a[1])==null?void 0:g.trim())||\"\";return{host:s,username:v(r),password:v(n),name:t}}function F(e){let s=j(e);return{username:v(s.username),password:v(s.password)}}function w(e,s,r,n,t,o,i,c,p){let l=j(p);return{type:e,name:v(l.name),server:s,username:v(r),password:v(n),mac:t||\"\",playlistUrl:o,host:ie(i),rawUrl:c}}function ie(e){return e.replace(/^[^@]*@/,\"\").replace(/:\\d+\$/,\"\").toLowerCase()}function I(e,s=0){if(!e||typeof e!=\"object\"||s>2)return null;let r=new Map;for(let[u,y]of Object.entries(e))r.set(u.toLowerCase().replace(/[\\s_-]/g,\"\"),y);let n=u=>{for(let y of u){let S=r.get(y.toLowerCase().replace(/[\\s_-]/g,\"\"));if(typeof S==\"string\"&&S.trim())return v(S);if(typeof S==\"number\")return String(S)}return\"\"};for(let u of[\"subscription\",\"data\",\"payload\",\"abonnement\"]){let y=r.get(u);if(y&&typeof y==\"object\"&&!Array.isArray(y)){let S=I(y,s+1);if(S)return S}}let t=n([\"type\",\"protocol\",\"kind\",\"format\",\"sourceType\",\"source_type\"]).toLowerCase(),o=n([\"url\",\"link\",\"m3uUrl\",\"m3u_url\",\"playlistUrl\",\"playlist_url\",\"playlist\",\"m3u\",\"m3u8\"]),i=n([\"serverUrl\",\"server_url\",\"server\",\"host\",\"address\",\"portal\",\"portalUrl\",\"portal_url\",\"baseUrl\",\"base_url\",\"dns\",\"url\"]),c=n([\"username\",\"user\",\"login\",\"userName\",\"user_name\"]),p=n([\"password\",\"pass\",\"pwd\"]),l=n([\"mac\",\"macAddress\",\"mac_address\",\"macAddr\",\"mac_addr\",\"sn\"]),f=n([\"name\",\"label\",\"title\",\"nom\"]),a=null,g=o||i;if(t===\"stalker\"||t===\"mag\"||t===\"portal\"||t===\"stb\"||!t&&l&&!c){let u=i||o;u&&!/^[a-z][a-z0-9+.-]*:\\/\\//i.test(u)&&(u=\"http://\"+u),u=u.replace(/&amp;/gi,\"&\").split(\"#\")[0].split(\"?\")[0].replace(/\\/+\$/,\"\"),a=w(\"stalker\",u,\"\",\"\",l?U(l):\"\",\"\",\"\",u,\"\")}else if(g){let u=q(g,!1);if(u)a={...u},t===\"xtream\"||t===\"xc\"||t===\"xciptv\"||t===\"xtreamcodes\"?(a.type=\"xtream\",i&&a.type===\"xtream\"&&(a.server=L(i))):t===\"m3u8\"?(a.type=\"m3u8\",a.server=o||a.server,a.playlistUrl=a.server):t===\"m3u\"?(a.type=\"m3u\",a.server=o||a.server,a.playlistUrl=a.server):c&&p&&a.type!==\"xtream\"&&a.type!==\"stalker\"&&(a.type=\"xtream\",a.server=L(i||a.server),a.playlistUrl=\"\");else if(i){let y=/^[a-z][a-z0-9+.-]*:\\/\\//i.test(i)?i:\"http://\"+i;c&&p?a=w(\"xtream\",L(y),c,p,\"\",\"\",\"\",y,\"\"):l&&(a=w(\"stalker\",y.replace(/\\/+\$/,\"\"),\"\",\"\",U(l),\"\",\"\",y,\"\"))}}else if(i&&c&&p){let u=/^[a-z][a-z0-9+.-]*:\\/\\//i.test(i)?i:\"http://\"+i;a=w(\"xtream\",L(u),c,p,\"\",\"\",\"\",u,\"\")}else if(i&&l){let u=/^[a-z][a-z0-9+.-]*:\\/\\//i.test(i)?i:\"http://\"+i;a=w(\"stalker\",u.replace(/\\/+\$/,\"\"),\"\",\"\",U(l),\"\",\"\",u,\"\")}return a?(c&&a.type===\"xtream\"&&(a.username=c),p&&a.type===\"xtream\"&&(a.password=p),l&&a.type===\"stalker\"&&/^([0-9A-F]{2}:){5}[0-9A-F]{2}\$/.test(U(l))&&(a.mac=U(l)),f&&(a.name=f),a):null}function L(e){let s=v(e).replace(/&amp;/gi,\"&\"),r=/^[a-z][a-z0-9+.-]*:\\/\\//i.test(s)?s:\"http://\"+s,n=/^(https?):\\/\\/([^/?#]+)([^?#]*)/i.exec(r);if(!n)return r.replace(/\\/+\$/,\"\");let t=n[3].split(\"/\").filter(Boolean);return t.length&&T.has(t[t.length-1].toLowerCase())&&t.pop(),`\${n[1].toLowerCase()}://\${n[2]}\${t.length?\"/\"+t.join(\"/\"):\"\"}`}function N(e){let s=e.trim();if(!s.startsWith(\"{\")&&!s.startsWith(\"[\"))return null;try{let r=JSON.parse(s);if(Array.isArray(r)){for(let n of r)if(n&&typeof n==\"object\"){let t=I(n);if(t)return t}return null}if(r&&typeof r==\"object\")return I(r)}catch{return null}return null}function oe(e){let s=/^([a-z][a-z0-9+.-]*):\\/\\/[^?#]*\\?([^#]+)\$/i.exec(e.trim());if(!s)return null;let r=s[1].toLowerCase();if(r===\"http\"||r===\"https\")return null;let n=new URLSearchParams(s[2]);for(let t of[\"payload\",\"data\",\"subscription\",\"sub\",\"json\"]){let o=n.get(t);if(o){let i=z(o),c=N(i);if(c)return c}}return null}function q(e,s=!0){let r=re(e);if(!r||/^#EXTM3U/i.test(r))return null;let n=N(r);if(n)return n;let t=oe(r);if(t)return t;let o=te.exec(r.replace(/&amp;/gi,\"&\"));if(o){let l=o[0].replace(/[)\"'>,.;!?]+\$/,\"\"),f=E(l);if(f){let a=B(f,r);if(a&&a.type===\"unknown\"){let g=M(r);if(g)return{...a,type:\"stalker\",mac:g,server:a.server.replace(/\\/+\$/,\"\")};let u=F(r);if(u.username&&u.password)return{...a,type:\"xtream\",server:L(a.server),username:u.username,password:u.password}}return a}}let i=r.replace(/&amp;/gi,\"&\").split(/\\s+/).map(l=>l.replace(/^[(\"'<\\[]+/,\"\").replace(/[)\"'>,.;!?]+\$/,\"\"));for(let l of i)if(!l.includes(\"://\")&&K.test(l)&&/[./]/.test(l)){let f=E(l);if(f)return B(f,r)}if(!s)return null;let c=j(r),p=M(r);if(c.username&&c.password){let l=\"\",f=\"\";if(c.host){let a=c.host.replace(/[)\"'>,.;!?]+\$/,\"\"),g=/^[a-z][a-z0-9+.-]*:\\/\\//i.test(a)?a:\"http://\"+a,u=E(g);u&&(l=L(g),f=u.full)}return w(\"xtream\",l,c.username,c.password,\"\",\"\",\"\",f,r)}if(p){let l=\"\",f=\"\";if(c.host){let a=c.host.replace(/[)\"'>,.;!?]+\$/,\"\");l=(/^[a-z][a-z0-9+.-]*:\\/\\//i.test(a)?a:\"http://\"+a).replace(/\\/+\$/,\"\"),f=l}return w(\"stalker\",l,\"\",\"\",p,\"\",\"\",f,r)}return null}function h(e){return document.getElementById(e)}function d(e,s){let r=h(e);r&&(r.value=s||\"\")}function A(){let e=h(\"type\")?h(\"type\").value:\"XTREAM\",s=h(\"xtreamFields\"),r=h(\"stalkerFields\");s&&(s.style.display=e===\"XTREAM\"?\"block\":\"none\"),r&&(r.style.display=e===\"STALKER\"?\"block\":\"none\")}function O(e){return e.name&&e.name.trim()?e.name.trim().slice(0,80):((e.host||(e.server||\"\").replace(/^https?:\\/\\//i,\"\").split(\"/\")[0]||\"\").trim()||\"Abonnement Mobile\").slice(0,80)}function V(e,s){let r=h(\"smart-status\"),n=p=>{r&&(r.textContent=p)},t=q(e||\"\",!0);if(!t)return s&&n(\"Aucun abonnement reconnu dans ce texte. V\\xE9rifiez le lien ou les informations.\"),!1;let o=h(\"name\"),i=o?o.value.trim():\"\";if(t.type===\"xtream\")return!t.server||!t.username||!t.password?(d(\"type\",\"XTREAM\"),t.server&&d(\"serverUrl\",t.server),t.username&&d(\"username\",t.username),t.password&&d(\"password\",t.password),A(),n(\"Informations Xtream incompl\\xE8tes : v\\xE9rifiez l\\u2019adresse, le nom d\\u2019utilisateur et le mot de passe.\"),!1):(d(\"type\",\"XTREAM\"),d(\"serverUrl\",t.server),d(\"username\",t.username),d(\"password\",t.password),d(\"macAddress\",\"\"),i||d(\"name\",O(t)),A(),n(\"Abonnement Xtream d\\xE9tect\\xE9 : champs remplis. V\\xE9rifiez puis envoyez.\"),!0);if(t.type===\"stalker\")return!t.server||!t.mac?(t.server&&d(\"serverUrl\",t.server),t.mac&&d(\"macAddress\",t.mac),d(\"type\",\"STALKER\"),A(),n(\"Portail Stalker d\\xE9tect\\xE9 : ajoutez l\\u2019adresse MAC indiqu\\xE9e dans votre message d\\u2019abonnement.\"),!1):(d(\"type\",\"STALKER\"),d(\"serverUrl\",t.server),d(\"macAddress\",t.mac),d(\"username\",\"\"),d(\"password\",\"\"),i||d(\"name\",O(t)),A(),n(\"Portail Stalker d\\xE9tect\\xE9 : adresse et MAC remplies. V\\xE9rifiez puis envoyez.\"),!0);let c=t.playlistUrl||t.server;return(t.type===\"m3u\"||t.type===\"m3u8\")&&c?(d(\"type\",t.type===\"m3u8\"?\"M3U8\":\"M3U\"),d(\"serverUrl\",c),d(\"username\",\"\"),d(\"password\",\"\"),d(\"macAddress\",\"\"),i||d(\"name\",O(t)),A(),n(t.type===\"m3u8\"?\"Playlist M3U8 d\\xE9tect\\xE9e : champ rempli. V\\xE9rifiez puis envoyez.\":\"Playlist M3U d\\xE9tect\\xE9e : champ rempli. V\\xE9rifiez puis envoyez.\"),!0):(s&&n(\"Aucun abonnement reconnu dans ce texte. V\\xE9rifiez le lien ou les informations.\"),!1)}function W(){let e=h(\"type\");e&&e.addEventListener(\"change\",A),A();let s=h(\"f\");s&&s.addEventListener(\"submit\",async t=>{t.preventDefault();let o=h(\"msg\"),i=h(\"serverUrl\")?h(\"serverUrl\").value:\"\";i&&i.length>180&&V(i,!1);let c={type:h(\"type\").value,name:h(\"name\")?h(\"name\").value:\"\",serverUrl:h(\"serverUrl\")?h(\"serverUrl\").value:\"\",username:h(\"username\")?h(\"username\").value:\"\",password:h(\"password\")?h(\"password\").value:\"\",macAddress:h(\"macAddress\")?h(\"macAddress\").value:\"\"};try{let l=await(await fetch(\"/api/subscribe?t=\"+encodeURIComponent(document.body.getAttribute(\"data-token\")||\"\"),{method:\"POST\",headers:{\"Content-Type\":\"application/json\"},body:JSON.stringify(c)})).json();o&&(o.innerText=l.message||\"Envoy\\xE9 !\")}catch{o&&(o.innerText=\"Connexion impossible. V\\xE9rifiez que la TV est sur le m\\xEAme Wi-Fi.\")}});let r=h(\"smart-text\"),n=h(\"smart-apply\");r&&n&&(n.addEventListener(\"click\",()=>V(r.value,!0)),r.addEventListener(\"input\",()=>{let t=r.value;t.trim().length>=12&&(t.includes(\"://\")||t.includes(`\n`)||t.split(\":\").length>=6)&&V(t,!1)}))}document.readyState===\"loading\"?document.addEventListener(\"DOMContentLoaded\",W):W();})();"
    }
}
