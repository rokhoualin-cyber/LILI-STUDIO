package com.example

import com.example.data.iptv.M3uClient
import com.example.data.iptv.M3uHttpException
import com.example.data.iptv.PlaybackDiagnostics
import com.example.data.iptv.XtreamClient
import com.example.qr.QrCodeUtils
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class Http884RepairTest {

    @Test
    fun extractXtreamCredentialsHandlesGetPhpUppercaseSubpathAndPort() {
        val standard = XtreamClient.extractCredentialsFromUrl(
            "http://line.example.com:8080/get.php?username=alice%401&password=p%40ss&type=m3u_plus&output=ts"
        )
        assertNotNull(standard)
        assertEquals("http://line.example.com:8080", standard!!.baseUrl)
        assertEquals("alice@1", standard.username)
        assertEquals("p@ss", standard.password)

        val upperWithSubpath = XtreamClient.extractCredentialsFromUrl(
            "https://panel.example.org/portal/GET.PHP?username=bob&password=secret"
        )
        assertNotNull(upperWithSubpath)
        assertEquals("https://panel.example.org/portal", upperWithSubpath!!.baseUrl)
        assertEquals("bob", upperWithSubpath.username)
        assertEquals("secret", upperWithSubpath.password)

        val regularM3u = XtreamClient.extractCredentialsFromUrl("https://example.com/playlist.m3u8")
        assertNull(regularM3u)
    }

    @Test
    fun qrImportConvertsUppercaseGetPhpToXtream() {
        val draft = QrCodeUtils.parseSubscriptionPayload(
            "http://iptv.example.com:8080/sub/GET.PHP?username=user1&password=pw1&type=m3u_plus"
        )
        assertNotNull(draft)
        assertEquals("XTREAM", draft!!.type)
        assertEquals("http://iptv.example.com:8080/sub", draft.serverUrl)
        assertEquals("user1", draft.username)
        assertEquals("pw1", draft.password)
    }

    @Test
    fun playbackDiagnosticsFlagsHttp884ForUserAgentFallback() {
        val analysis = PlaybackDiagnostics.analyzeHttpError(884)
        assertTrue(analysis.message.contains("884"))
        assertTrue(analysis.shouldTryAlternateUserAgent)
        assertTrue(analysis.shouldTryFallback)
    }

    @Test
    fun m3uClientRetriesWithCompatibleUserAgentOnHttp884AndSucceeds() = runBlocking {
        val seenAgents = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/playlist.m3u") { ex ->
            val ua = ex.requestHeaders.getFirst("User-Agent").orEmpty()
            seenAgents.add(ua)
            if (ua == "IPTVSmartersPlayer") {
                val body = "#EXTM3U\n#EXTINF:-1 group-title=\"News\",France Info\nhttp://cdn.local/live/1.m3u8\n"
                    .toByteArray(Charsets.UTF_8)
                ex.responseHeaders.add("Content-Type", "audio/x-mpegurl")
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            } else {
                val body = "blocked".toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(884, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            }
        }
        server.start()
        try {
            val port = server.address.port
            val client = M3uClient(OkHttpClient(), userAgentProvider = { "LILI8K-Player/1.0 (Android)" })
            val result = client.fetchAndParse(
                subscriptionId = 1L,
                rawUrl = "http://127.0.0.1:$port/playlist.m3u",
                subscriptionName = "Test"
            )
            assertEquals(1, result.channels.size)
            assertEquals("France Info", result.channels.first().name)
            assertEquals("LILI8K-Player/1.0 (Android)", seenAgents.first())
            assertTrue("Expected IPTVSmartersPlayer fallback in $seenAgents", seenAgents.contains("IPTVSmartersPlayer"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun m3uClientThrowsM3uHttpException884AfterExhaustingCandidates() = runBlocking {
        val attempts = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/blocked.m3u") { ex ->
            attempts.incrementAndGet()
            val body = "blocked".toByteArray(Charsets.UTF_8)
            ex.sendResponseHeaders(884, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val port = server.address.port
            val expectedAttempts = PlaybackDiagnostics.buildUserAgentCandidates("LILI8K-Player/1.0 (Android)").size
            val client = M3uClient(OkHttpClient(), userAgentProvider = { "LILI8K-Player/1.0 (Android)" })
            try {
                client.fetchAndParse(1L, "http://127.0.0.1:$port/blocked.m3u", "Blocked")
                fail("Expected M3uHttpException(884)")
            } catch (e: M3uHttpException) {
                assertEquals(884, e.httpCode)
                assertTrue(e.message.orEmpty().contains("884"))
            }
            assertEquals(expectedAttempts, attempts.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun m3uClientTerminatesAfterBoundedRetriesOnPersistent503() = runBlocking {
        val attempts = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/down.m3u") { ex ->
            attempts.incrementAndGet()
            val body = "busy".toByteArray(Charsets.UTF_8)
            ex.sendResponseHeaders(503, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val port = server.address.port
            val client = M3uClient(OkHttpClient())
            try {
                client.fetchAndParse(1L, "http://127.0.0.1:$port/down.m3u", "Down")
                fail("Expected M3uHttpException(503)")
            } catch (e: M3uHttpException) {
                assertEquals(503, e.httpCode)
            }
            assertEquals("Expected bounded 3 attempts on HTTP 503", 3, attempts.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun m3uClientRejectsCloudflareWafHtmlPayload() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/waf.m3u") { ex ->
            val html = "<!DOCTYPE html><html><title>Just a moment...</title><body>cf-browser-verification</body></html>"
                .toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "text/html")
            ex.sendResponseHeaders(200, html.size.toLong())
            ex.responseBody.use { it.write(html) }
        }
        server.start()
        try {
            val port = server.address.port
            val client = M3uClient(OkHttpClient())
            try {
                client.fetchAndParse(1L, "http://127.0.0.1:$port/waf.m3u", "Waf")
                fail("Expected WAF/HTML diagnostic exception")
            } catch (e: IllegalStateException) {
                assertTrue(
                    "Expected Cloudflare/HTML diagnostic, got: ${e.message}",
                    e.message.orEmpty().contains("Cloudflare", ignoreCase = true) ||
                        e.message.orEmpty().contains("HTML", ignoreCase = true)
                )
            }
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun xtreamClientRetriesWithCompatibleUserAgentOnHttp884AndDoesNotRetry401() = runBlocking {
        val seenAgents = CopyOnWriteArrayList<String>()
        val auth401Attempts = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/player_api.php") { ex ->
            val query = ex.requestURI.rawQuery.orEmpty()
            if (query.contains("username=bad")) {
                auth401Attempts.incrementAndGet()
                val body = "unauthorized".toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(401, body.size.toLong())
                ex.responseBody.use { it.write(body) }
                return@createContext
            }
            val ua = ex.requestHeaders.getFirst("User-Agent").orEmpty()
            seenAgents.add(ua)
            if (ua == "IPTVSmartersPlayer") {
                val json = """{"user_info":{"auth":1,"status":"Active","exp_date":"1999999999","max_connections":"2"}}"""
                    .toByteArray(Charsets.UTF_8)
                ex.responseHeaders.add("Content-Type", "application/json")
                ex.sendResponseHeaders(200, json.size.toLong())
                ex.responseBody.use { it.write(json) }
            } else {
                val body = "blocked".toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(884, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            }
        }
        server.start()
        try {
            val port = server.address.port
            val client = XtreamClient(OkHttpClient(), userAgentProvider = { "LILI8K-Player/1.0 (Android)" })
            val auth = client.authenticate("http://127.0.0.1:$port", "alice", "secret")
            assertEquals("Active", auth.account.status)
            assertTrue("Expected IPTVSmartersPlayer fallback in $seenAgents", seenAgents.contains("IPTVSmartersPlayer"))

            try {
                client.authenticate("http://127.0.0.1:$port", "bad", "wrong")
                fail("Expected HTTP 401 failure")
            } catch (e: IllegalStateException) {
                assertTrue("Expected 401 message, got: ${e.message}", e.message.orEmpty().contains("401"))
            }
            assertEquals("HTTP 401 must not retry blindly", 1, auth401Attempts.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun detectWafOrHtmlDiagnosticRecognizesCloudflareAndIgnoresJson() {
        val cf = XtreamClient.detectWafOrHtmlDiagnostic("<html>Just a moment... __cf_chl_opt</html>", 403)
        assertNotNull(cf)
        assertTrue(cf!!.contains("Cloudflare", ignoreCase = true))

        val normalJson = XtreamClient.detectWafOrHtmlDiagnostic("""{"user_info":{"auth":1}}""", 200)
        assertNull(normalJson)
    }
}
