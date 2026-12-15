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
import java.util.UUID

/**
 * Embedded local HTTP/1.1 onboarding portal so a phone on the same Wi-Fi network can scan
 * the QR code shown on TV/Tablet and submit an IPTV subscription directly into LILI8K.
 */
class LocalQrOnboardingServer(
    private val scope: CoroutineScope,
    private val onSubscriptionReceived: (SubscriptionDraft) -> Unit
) {
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val sessionToken = UUID.randomUUID().toString().replace("-", "")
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

        serverSocket = socket
        val url = "http://$ip:${socket.localPort}/lili8k?t=$sessionToken"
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
    }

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

            val body = if (contentLength > 0) {
                val buf = CharArray(contentLength.coerceAtMost(32_768))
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
                method == "GET" && path.startsWith("/lili8k") -> {
                    if (queryParam(path, "t") != sessionToken) {
                        writeHttpResponse(writer, 403, "text/plain; charset=utf-8", "Session QR invalide")
                    } else {
                        writeHttpResponse(writer, 200, "text/html; charset=utf-8", buildMobilePortalHtml())
                    }
                }
                method == "POST" && path.startsWith("/api/subscribe") -> {
                    if (queryParam(path, "t") != sessionToken) {
                        writeHttpResponse(
                            writer, 403, "application/json; charset=utf-8",
                            """{"ok":false,"message":"Session QR invalide ou expirée"}"""
                        )
                    } else {
                        val draft = parseFormOrJson(body)
                        if (draft != null && draft.serverUrl.isNotBlank()) {
                            val accepted = runCatching { onSubscriptionReceived(draft) }.isSuccess
                            writeHttpResponse(
                                writer,
                                if (accepted) 200 else 500,
                                "application/json; charset=utf-8",
                                if (accepted) """{"ok":true,"message":"Abonnement transmis à LILI8K"}"""
                                else """{"ok":false,"message":"Échec de l'enregistrement dans LILI8K"}"""
                            )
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
        if (trimmed.startsWith("{")) {
            return runCatching { json.decodeFromString<SubscriptionDraft>(trimmed) }.getOrNull()
        }
        val params = trimmed.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null else {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
        val server = params["serverUrl"] ?: return null
        return SubscriptionDraft(
            name = params["name"].orEmpty().ifBlank { "Abonnement Mobile" },
            type = params["type"].orEmpty().ifBlank { "XTREAM" },
            serverUrl = server,
            username = params["username"].orEmpty(),
            password = params["password"].orEmpty(),
            macAddress = params["macAddress"].orEmpty()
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
          <title>LILI8K — Ajout Rapide</title>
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
          </style>
        </head>
        <body>
          <div class="card">
            <div class="brand">LILI<span class="gold">8K</span></div>
            <div class="sub">Ajout sécurisé d'abonnement IPTV uniquement (aucun accès aux réglages TV)</div>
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
              <button type="submit">Envoyer vers LILI8K</button>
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
        </body>
        </html>
    """.trimIndent()
}
