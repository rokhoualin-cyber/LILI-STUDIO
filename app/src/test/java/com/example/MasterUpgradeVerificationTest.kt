package com.example

import com.example.data.iptv.M3uClient
import com.example.data.iptv.M3uParser
import com.example.data.iptv.SessionCookieJar
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.XtreamClient
import com.example.data.model.VodType
import com.example.data.smart.AppFolder
import com.example.data.smart.RemoteShortcut
import com.example.data.smart.SmartLauncherBackup
import com.example.data.smart.SmartLauncherHelper
import com.example.data.smart.SmartProfile
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ServerSocket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class MasterUpgradeVerificationTest {

    private data class Resp(
        val code: Int = 200,
        val status: String = "OK",
        val contentType: String = "application/json",
        val body: String = "",
        val headers: Map<String, String> = emptyMap()
    )

    private fun startServer(
        handler: (path: String, reqHeaders: Map<String, String>) -> Resp
    ): Pair<ServerSocket, () -> Unit> {
        val ss = ServerSocket(0)
        val running = AtomicBoolean(true)
        val th = thread(isDaemon = true) {
            while (running.get() && !ss.isClosed) {
                val socket = runCatching { ss.accept() }.getOrNull() ?: break
                socket.use { s ->
                    val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                    val reqLine = reader.readLine().orEmpty()
                    val hdrs = mutableMapOf<String, String>()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        val idx = line.indexOf(':')
                        if (idx > 0) hdrs[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                    }
                    val path = reqLine.split(" ").getOrNull(1).orEmpty()
                    val resp = handler(path, hdrs)
                    val bytes = resp.body.toByteArray(Charsets.UTF_8)
                    val writer = OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8)
                    writer.write("HTTP/1.1 ${resp.code} ${resp.status}\r\n")
                    writer.write("Content-Type: ${resp.contentType}\r\n")
                    resp.headers.forEach { (k, v) -> writer.write("$k: $v\r\n") }
                    writer.write("Content-Length: ${bytes.size}\r\n")
                    writer.write("Connection: close\r\n\r\n")
                    writer.write(resp.body)
                    writer.flush()
                }
            }
        }
        return ss to {
            running.set(false)
            runCatching { ss.close() }
            th.join(1000)
        }
    }

    private fun testClient(): OkHttpClient = OkHttpClient.Builder()
        .cookieJar(SessionCookieJar())
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    @Test
    fun `large m3u 2200 entries parses cleanly and keeps subscription isolation`() {
        val sb = StringBuilder("#EXTM3U\n")
        for (i in 1..2200) {
            sb.append("#EXTINF:-1 group-title=\"General\",Channel ").append(i).append('\n')
            sb.append("http://stream.local/live/ch_").append(i).append(".m3u8\n")
        }
        val parsed = M3uParser.parse(sb.toString(), subscriptionId = 42L)
        assertEquals(2200, parsed.channels.size)
        assertTrue(parsed.channels.all { it.subscriptionId == 42L })
    }

    @Test
    fun `m3u client rejects waf html response loudly`() = runBlocking {
        val (server, stop) = startServer { _, _ ->
            Resp(
                code = 200,
                contentType = "text/html",
                body = "<html><head><title>Attention Required! | Cloudflare</title></head><body>cf-ray</body></html>"
            )
        }
        try {
            val client = M3uClient(testClient())
            val err = runCatching {
                client.fetchAndParse(1L, "http://127.0.0.1:${server.localPort}/list.m3u", "WAF Test")
            }.exceptionOrNull()
            assertNotNull(err)
            assertTrue(err!!.message.orEmpty().contains("Cloudflare", ignoreCase = true) ||
                err.message.orEmpty().contains("HTML", ignoreCase = true) ||
                err.message.orEmpty().contains("WAF", ignoreCase = true))
        } finally {
            stop()
        }
    }

    @Test
    fun `session cookie jar scopes cookies by host`() {
        val jar = SessionCookieJar()
        val urlA = "http://panel-a.example.com/api".toHttpUrl()
        val urlB = "http://panel-b.example.com/api".toHttpUrl()
        val c = Cookie.Builder().name("token").value("xyz").domain("panel-a.example.com").path("/").build()
        jar.saveFromResponse(urlA, listOf(c))
        assertEquals(1, jar.loadForRequest(urlA).size)
        assertEquals(0, jar.loadForRequest(urlB).size)
    }

    @Test
    fun `expiry validation accepts empty zero negative unlimited malformed and rejects past`() {
        val nowSec = 1_760_000_000L
        listOf(null, "", "0", "-1", "Unlimited", "not-a-number").forEach { raw ->
            val eval = XtreamClient.evaluateAccount(
                authFlag = "1",
                rawStatus = "Active",
                rawExpDate = raw,
                rawMaxConnections = "1",
                nowEpochSeconds = nowSec
            )
            assertTrue("Expected accepted for expDate=$raw", eval.accepted)
        }
        val expired = XtreamClient.evaluateAccount(
            authFlag = "1",
            rawStatus = "Active",
            rawExpDate = (nowSec - 86_400L).toString(),
            rawMaxConnections = "1",
            nowEpochSeconds = nowSec
        )
        assertTrue(!expired.accepted)
    }

    @Test
    fun `smart launcher backup json round trip and app categorization`() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val original = SmartLauncherBackup(
            version = 1,
            favoriteApps = listOf("com.netflix.mediaclient"),
            hiddenApps = listOf("com.example.hidden"),
            lockedApps = listOf("com.example.locked"),
            customFolders = listOf(AppFolder("f1", "Cinéma", listOf("com.netflix.mediaclient"))),
            profiles = listOf(SmartProfile("p1", "Salon", 0xFFFFD54F, false)),
            activeProfileId = "p1",
            watchLaterKeys = listOf("VOD_10", "VOD_20"),
            recommendationsEnabled = true,
            episodeRemindersEnabled = true,
            screensaverEnabled = true,
            screensaverTimeoutMinutes = 8,
            remoteShortcuts = listOf(RemoteShortcut("Jaune", "FILMS")),
            backdropRotationSeconds = 45
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<SmartLauncherBackup>(encoded)
        assertEquals(original, decoded)
        assertEquals("Streaming", SmartLauncherHelper.categorizeApp("com.netflix.mediaclient", "Netflix"))
        assertEquals("Jeux", SmartLauncherHelper.categorizeApp("com.mojang.minecraftpe", "Minecraft"))
        assertEquals("Système & Outils", SmartLauncherHelper.categorizeApp("com.android.settings", "Settings"))
    }
}
