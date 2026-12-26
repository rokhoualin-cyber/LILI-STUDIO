package com.example

import com.example.data.iptv.InferredStreamFormat
import com.example.data.iptv.M3uParser
import com.example.data.iptv.PlaybackDiagnostics
import com.example.data.iptv.SessionCookieJar
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.XtreamClient
import com.example.data.model.VodType
import com.example.ui.components.LiliBackdrops
import com.example.ui.navigation.LiliNavTab
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class PremiumRebornRepairTest {

    @Test
    fun playbackDiagnostics_parsesPipeHeadersInfersFormatAndClassifiesHttpErrors() {
        val parsed = PlaybackDiagnostics.parseStreamUrlAndHeaders(
            "https://cdn.example.com/live/ch1.m3u8?k=1|user-agent=LILI%20Agent&referrer=https%3A%2F%2Fref.tv&http-cookie=a%3Db"
        )
        assertEquals("https://cdn.example.com/live/ch1.m3u8?k=1", parsed.cleanUrl)
        assertEquals("LILI Agent", parsed.headers["User-Agent"])
        assertEquals("https://ref.tv", parsed.headers["Referer"])
        assertEquals("a=b", parsed.headers["Cookie"])

        assertEquals(InferredStreamFormat.HLS, PlaybackDiagnostics.inferFormat("https://h/live/1.m3u8?t=x"))
        assertEquals(InferredStreamFormat.DASH, PlaybackDiagnostics.inferFormat("https://h/live/1.mpd"))
        assertEquals(InferredStreamFormat.MP4, PlaybackDiagnostics.inferFormat("https://h/vod/film.mp4?sig=1"))
        assertEquals(InferredStreamFormat.RTSP, PlaybackDiagnostics.inferFormat("rtsp://cam.local/live"))
        assertEquals(InferredStreamFormat.TS, PlaybackDiagnostics.inferFormat("https://h/live/1.ts"))
        assertEquals(InferredStreamFormat.UNKNOWN, PlaybackDiagnostics.inferFormat("https://h/live/12345"))

        // Permanent HTTP codes must NOT retry blindly
        val err401 = PlaybackDiagnostics.analyzeHttpError(401)
        assertFalse(err401.shouldRetry)
        assertTrue(err401.message.contains("401"))

        val err403 = PlaybackDiagnostics.analyzeHttpError(403)
        assertFalse(err403.shouldRetry)
        assertTrue(err403.message.contains("403"))

        val err404 = PlaybackDiagnostics.analyzeHttpError(404)
        assertFalse(err404.shouldRetry)
        assertTrue(err404.message.contains("404"))

        // Transient HTTP codes SHOULD retry
        assertTrue(PlaybackDiagnostics.analyzeHttpError(429).shouldRetry)
        assertTrue(PlaybackDiagnostics.analyzeHttpError(500).shouldRetry)
        assertTrue(PlaybackDiagnostics.analyzeHttpError(503).shouldRetry)

        // Extensionless unrecognized live stream tries HLS MIME first
        val extLive = PlaybackDiagnostics.analyzePlaybackFailure(
            httpCode = null,
            errorCodeName = "ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED",
            causeMessage = "None of the available extractors",
            isUnrecognizedOrMalformed = true,
            isExtensionlessLive = true,
            alreadyForcedHls = false,
            isNetworkIoError = false
        )
        assertTrue(extLive.shouldTryHlsMime)
        assertFalse(extLive.shouldRetry)
    }

    @Test
    fun sectionDefaultBackdropIndex_coversAll19NavTabs() {
        assertEquals(19, LiliNavTab.entries.size)
        assertNull(LiliBackdrops.sectionDefaultBackdropIndex(LiliNavTab.ACCUEIL.name))
        for (tab in LiliNavTab.entries) {
            if (tab == LiliNavTab.ACCUEIL) continue
            val idx = LiliBackdrops.sectionDefaultBackdropIndex(tab.name)
            assertNotNull("Missing default backdrop for ${tab.name}", idx)
            assertTrue("Backdrop index out of bounds for ${tab.name}: $idx", idx!! in 0 until LiliBackdrops.gallery.size)
        }
    }

    @Test
    fun stalkerClient_mergesSessionCookiesAndRefreshesExpiredTokenOnce() = runBlocking {
        val handshakes = AtomicInteger(0)
        val createLinkCalls = AtomicInteger(0)
        val observedCookies = CopyOnWriteArrayList<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/portal.php") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            val auth = ex.requestHeaders.getFirst("Authorization").orEmpty()
            val cookie = ex.requestHeaders.getFirst("Cookie").orEmpty()
            observedCookies.add(cookie)
            when {
                q.contains("action=handshake") -> {
                    val n = handshakes.incrementAndGet()
                    ex.responseHeaders.add("Set-Cookie", "PHPSESSID=sess_$n; Path=/")
                    val body = """{"js":{"token":"tok_$n"}}""".toByteArray(Charsets.UTF_8)
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                q.contains("action=get_profile") -> {
                    val body = """{"js":{"id":1}}""".toByteArray(Charsets.UTF_8)
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                q.contains("action=create_link") -> {
                    createLinkCalls.incrementAndGet()
                    if (auth.contains("tok_1")) {
                        val body = "Authorization failed".toByteArray(Charsets.UTF_8)
                        ex.sendResponseHeaders(401, body.size.toLong())
                        ex.responseBody.use { it.write(body) }
                    } else if (cookie.contains("PHPSESSID=sess_2") && cookie.contains("mac=")) {
                        val body = """{"js":{"cmd":"ffmpeg http://stream.local/live/ch1.ts"}}""".toByteArray(Charsets.UTF_8)
                        ex.sendResponseHeaders(200, body.size.toLong())
                        ex.responseBody.use { it.write(body) }
                    } else {
                        val body = """{"js":{"cmd":""}}""".toByteArray(Charsets.UTF_8)
                        ex.sendResponseHeaders(403, body.size.toLong())
                        ex.responseBody.use { it.write(body) }
                    }
                }
                else -> {
                    ex.sendResponseHeaders(404, 0)
                    ex.responseBody.close()
                }
            }
        }
        server.start()
        try {
            val port = server.address.port
            val httpClient = OkHttpClient.Builder().cookieJar(SessionCookieJar()).build()
            val stalker = StalkerClient(httpClient)
            val resolved = stalker.createPlayableLink(
                portalUrl = "http://127.0.0.1:$port/portal.php",
                macAddress = "00:1A:79:00:00:01",
                cmd = "cmd://ch/101",
                isVod = false
            )
            assertEquals("http://stream.local/live/ch1.ts", resolved)
            assertEquals("Expected initial handshake + 1 refresh handshake", 2, handshakes.get())
            assertEquals("Expected initial create_link + 1 retry after refresh", 2, createLinkCalls.get())
            assertTrue(
                "Expected merged mac and PHPSESSID cookie headers: $observedCookies",
                observedCookies.any { it.contains("mac=") && it.contains("PHPSESSID=sess_2") }
            )
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun stalkerClient_terminatesAfterSingleRefreshOnPersistent401() = runBlocking {
        val handshakes = AtomicInteger(0)
        val createLinkCalls = AtomicInteger(0)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/portal.php") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            when {
                q.contains("action=handshake") -> {
                    val n = handshakes.incrementAndGet()
                    val body = """{"js":{"token":"tok_$n"}}""".toByteArray(Charsets.UTF_8)
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                q.contains("action=get_profile") -> {
                    val body = """{"js":{"id":1}}""".toByteArray(Charsets.UTF_8)
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                q.contains("action=create_link") -> {
                    createLinkCalls.incrementAndGet()
                    val body = "Authorization failed".toByteArray(Charsets.UTF_8)
                    ex.sendResponseHeaders(401, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                else -> {
                    ex.sendResponseHeaders(404, 0)
                    ex.responseBody.close()
                }
            }
        }
        server.start()
        try {
            val port = server.address.port
            val stalker = StalkerClient(OkHttpClient.Builder().cookieJar(SessionCookieJar()).build())
            try {
                stalker.createPlayableLink(
                    portalUrl = "http://127.0.0.1:$port/portal.php",
                    macAddress = "00:1A:79:00:00:02",
                    cmd = "cmd://ch/202",
                    isVod = false
                )
                fail("Expected HTTP 401 exception after single refresh retry")
            } catch (e: IllegalStateException) {
                assertTrue(e.message.orEmpty().contains("401"))
            }
            assertEquals("Expected exactly 2 handshakes (initial + 1 refresh)", 2, handshakes.get())
            assertEquals("Expected exactly 2 create_link attempts", 2, createLinkCalls.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun stalkerClient_concurrent401RefreshesShareSingleHandshake() = runBlocking {
        val handshakes = AtomicInteger(0)
        val profileBarrier = java.util.concurrent.CyclicBarrier(2)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = java.util.concurrent.Executors.newFixedThreadPool(8)
        server.createContext("/portal.php") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            val auth = ex.requestHeaders.getFirst("Authorization").orEmpty()
            when {
                q.contains("action=handshake") -> {
                    val n = handshakes.incrementAndGet()
                    val body = """{"js":{"token":"tok_$n"}}""".toByteArray(Charsets.UTF_8)
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                q.contains("action=get_profile") -> {
                    runCatching { profileBarrier.await(3, java.util.concurrent.TimeUnit.SECONDS) }
                    val body = """{"js":{"id":1}}""".toByteArray(Charsets.UTF_8)
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                q.contains("action=get_genres") -> {
                    // Both initial tokens are expired so the two coroutines must refresh concurrently
                    if (auth.contains("tok_1") || auth.contains("tok_2")) {
                        val body = "Authorization failed".toByteArray(Charsets.UTF_8)
                        ex.sendResponseHeaders(401, body.size.toLong())
                        ex.responseBody.use { it.write(body) }
                    } else {
                        val body = """{"js":[{"id":"1","title":"General"}]}""".toByteArray(Charsets.UTF_8)
                        ex.sendResponseHeaders(200, body.size.toLong())
                        ex.responseBody.use { it.write(body) }
                    }
                }
                q.contains("action=get_all_channels") || (q.contains("type=itv") && q.contains("action=get_ordered_list")) -> {
                    val body = """{"js":{"total_items":1,"max_page_items":14,"data":[{"id":"1","name":"Channel 1","cmd":"http://stream.local/1.ts","tv_genre_id":"1"}]}}"""
                        .toByteArray(Charsets.UTF_8)
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
                else -> {
                    val body = """{"js":{"total_items":0,"data":[]}}""".toByteArray(Charsets.UTF_8)
                    ex.sendResponseHeaders(200, body.size.toLong())
                    ex.responseBody.use { it.write(body) }
                }
            }
        }
        server.start()
        try {
            val port = server.address.port
            val stalker = StalkerClient(OkHttpClient.Builder().cookieJar(SessionCookieJar()).build())
            val results = listOf(
                async { stalker.syncPortal(1L, "http://127.0.0.1:$port/portal.php", "00:1A:79:00:00:03") },
                async { stalker.syncPortal(1L, "http://127.0.0.1:$port/portal.php", "00:1A:79:00:00:03") }
            ).awaitAll()
            assertTrue(results.all { it.channels.size == 1 })
            // 2 initial handshakes (one per syncPortal entry) + only 1 shared refresh (not 2!)
            assertTrue("Expected mutex-guarded single refresh (<=3 handshakes total), got ${handshakes.get()}", handshakes.get() <= 3)
        } finally {
            server.stop(0)
        }
    }
}
