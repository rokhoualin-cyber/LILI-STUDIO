package com.example

import com.example.data.iptv.M3uClient
import com.example.data.iptv.M3uParser
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.XtreamClient
import com.example.data.model.ChannelSection
import com.example.data.model.SubscriptionDraft
import com.example.data.model.SubscriptionType
import com.example.data.model.VodType
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

class IptvSubscriptionRepairTest {

    private fun startMockHttpServer(
        handler: (method: String, path: String, headers: Map<String, String>) -> MockHttpResponse
    ): Pair<ServerSocket, () -> Unit> {
        val serverSocket = ServerSocket(0)
        val running = AtomicBoolean(true)
        val serverThread = thread(isDaemon = true) {
            while (running.get() && !serverSocket.isClosed) {
                val client = runCatching { serverSocket.accept() }.getOrNull() ?: break
                client.use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    val reqLine = reader.readLine().orEmpty()
                    val headers = mutableMapOf<String, String>()
                    while (true) {
                        val h = reader.readLine() ?: break
                        if (h.isEmpty()) break
                        val colon = h.indexOf(':')
                        if (colon > 0) {
                            headers[h.substring(0, colon).trim().lowercase()] = h.substring(colon + 1).trim()
                        }
                    }
                    val parts = reqLine.split(" ")
                    val method = parts.getOrNull(0).orEmpty()
                    val path = parts.getOrNull(1).orEmpty()
                    val resp = handler(method, path, headers)
                    val writer = OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)
                    val bytes = resp.body.toByteArray(Charsets.UTF_8)
                    writer.write("HTTP/1.1 ${resp.statusCode} ${resp.statusText}\r\n")
                    writer.write("Content-Type: ${resp.contentType}\r\n")
                    resp.extraHeaders.forEach { (k, v) ->
                        writer.write("$k: $v\r\n")
                    }
                    writer.write("Content-Length: ${bytes.size}\r\n")
                    writer.write("Connection: close\r\n\r\n")
                    writer.write(resp.body)
                    writer.flush()
                }
            }
        }
        return serverSocket to {
            running.set(false)
            runCatching { serverSocket.close() }
            serverThread.join(1000)
        }
    }

    data class MockHttpResponse(
        val statusCode: Int = 200,
        val statusText: String = "OK",
        val contentType: String = "application/json",
        val body: String = "",
        val extraHeaders: Map<String, String> = emptyMap()
    )

    // -------------------------------------------------------------------------
    // 1. M3U & M3U8 PARSING EDGE CASES
    // -------------------------------------------------------------------------

    @Test
    fun `m3u parser accepts large playlists without an artificial item ceiling`() {
        val playlist = buildString {
            append("#EXTM3U\n")
            repeat(12_000) { index ->
                append("#EXTINF:-1 tvg-id=\"channel-$index\" group-title=\"General\",Channel $index\n")
                append("https://cdn.example.com/live/$index.m3u8\n")
            }
        }
        val parsed = M3uParser.parse(
            content = playlist,
            subscriptionId = 900L,
            directStreamUrl = "https://panel.example.com/playlist.m3u"
        )
        assertEquals(12_000, parsed.channels.size)
        assertTrue(parsed.vodItems.isEmpty())
        assertEquals("Channel 0", parsed.channels.first().name)
        assertEquals("Channel 11999", parsed.channels.last().name)
    }

    @Test
    fun `m3u parser consumes generated line sequence without requiring a playlist String`() {
        val lines = sequence {
            yield("#EXTM3U")
            repeat(12_000) { index ->
                yield("#EXTINF:-1 tvg-id=\"channel-$index\" group-title=\"General\",Channel $index")
                yield("https://cdn.example.com/live/$index.m3u8")
            }
        }
        val parsed = M3uParser.parseLines(
            lines = lines,
            subscriptionId = 901L,
            directStreamUrl = "https://panel.example.com/playlist.m3u"
        )
        assertEquals(12_000, parsed.channels.size)
        assertEquals("Channel 0", parsed.channels.first().name)
        assertEquals("Channel 11999", parsed.channels.last().name)
    }

    @Test
    fun `m3u parser handles BOM, commas in titles, single quotes, VLC opts, EXTGRP isolation and relative URLs`() {
        val m3u = "\uFEFF" + """
            #EXTM3U
            #EXTINF:-1 tvg-id='ch1' tvg-chno='12' group-title="France, HD" tvg-logo='https://cdn.test/tf1.png',TF1, Édition Spéciale 4K
            #EXTVLCOPT:http-user-agent=CustomTV/2.0
            #EXTVLCOPT:http-referer=https://portal.test/
            /live/tf1/master.m3u8
            #EXTGRP:Sport
            #EXTINF:-1,beIN Sports 1
            streams/bein1.m3u8
            #EXTINF:-1,Chaîne Sans Groupe
            https://cdn.test/live/no_group.m3u8
        """.trimIndent()

        val result = M3uParser.parse(
            content = m3u,
            subscriptionId = 77L,
            directStreamUrl = "https://panel.example.com/playlist/user/pass.m3u"
        )

        assertEquals(3, result.channels.size)
        assertTrue(result.channels.all { it.subscriptionId == 77L })

        val ch1 = result.channels[0]
        assertEquals("TF1, Édition Spéciale 4K", ch1.name)
        assertEquals("France, HD", ch1.category)
        assertEquals(12, ch1.channelNumber)
        assertEquals(ChannelSection.LIVE, ch1.section)
        assertTrue(ch1.streamUrl.startsWith("https://panel.example.com/live/tf1/master.m3u8|"))
        assertTrue(ch1.streamUrl.contains("User-Agent=CustomTV/2.0"))
        assertTrue(ch1.streamUrl.contains("Referer=https://portal.test/"))

        val ch2 = result.channels[1]
        assertEquals("beIN Sports 1", ch2.name)
        assertEquals("Sport", ch2.category)
        assertEquals(ChannelSection.SPORT, ch2.section)
        assertEquals("https://panel.example.com/playlist/user/streams/bein1.m3u8", ch2.streamUrl)

        val ch3 = result.channels[2]
        assertEquals("Chaîne Sans Groupe", ch3.name)
        assertEquals("Général", ch3.category)
    }

    @Test
    fun `m3u classifies signed mp4 and mkv urls as vod`() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1,Film avec jeton
            https://cdn.example/film.mp4?token=secret&expires=123
            #EXTINF:-1,Autre film
            https://cdn.example/other.mkv#signed
        """.trimIndent()
        val result = M3uParser.parse(
            content = playlist,
            subscriptionId = 78L,
            directStreamUrl = "https://panel.example/playlist.m3u"
        )
        assertEquals(0, result.channels.size)
        assertEquals(2, result.vodItems.size)
        assertTrue(result.vodItems.all { it.mediaType == VodType.MOVIE })
    }

    @Test
    fun `m3u8 direct media playlist parses cleanly while empty or html error does not produce fake channels`() {
        val m3u8Master = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-STREAM-INF:BANDWIDTH=4500000,RESOLUTION=1920x1080
            1080p/index.m3u8
        """.trimIndent()
        val parsedDirect = M3uParser.parse(
            content = m3u8Master,
            subscriptionId = 8L,
            directStreamName = "Canal Prestige",
            directStreamUrl = "https://stream.example.com/live/master.m3u8"
        )
        assertEquals(1, parsedDirect.channels.size)
        assertEquals(8L, parsedDirect.channels.first().subscriptionId)
        assertEquals("https://stream.example.com/live/master.m3u8", parsedDirect.channels.first().streamUrl)

        val htmlError = "<!DOCTYPE html><html><body>502 Bad Gateway</body></html>"
        val parsedHtml = M3uParser.parse(
            content = htmlError,
            subscriptionId = 8L,
            directStreamName = "Broken",
            directStreamUrl = "https://stream.example.com/broken.m3u"
        )
        assertTrue(parsedHtml.channels.isEmpty())
        assertTrue(parsedHtml.vodItems.isEmpty())
    }

    @Test
    fun `m3u classifies explicit series groups and common episode names plus extended movie formats`() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 group-title="Series",Show Name 1x02
            https://cdn.example/episode-one.mkv
            #EXTINF:-1 group-title="Séries",Autre émission - Saison 2 Episode 3
            https://cdn.example/episode-two.mp4
            #EXTINF:-1 group-title="Films",Film Web
            https://cdn.example/movie.webm?token=abc
            #EXTINF:-1 group-title="Films",Film Mobile
            https://cdn.example/movie.m4v
        """.trimIndent()

        val result = M3uParser.parse(
            content = playlist,
            subscriptionId = 79L,
            directStreamUrl = "https://panel.example/playlist.m3u"
        )

        assertEquals(0, result.channels.size)
        assertEquals(4, result.vodItems.size)
        assertEquals(2, result.vodItems.count { it.mediaType == VodType.SERIES })
        assertEquals(2, result.vodItems.count { it.mediaType == VodType.MOVIE })
    }

    @Test
    fun `subscription type aliases resolve to their matching IPTV protocol`() {
        fun draft(type: String) = SubscriptionDraft(
            name = "Test",
            type = type,
            serverUrl = "http://provider.example"
        )

        assertEquals(SubscriptionType.XTREAM, draft("Xtream Codes").resolvedType())
        assertEquals(SubscriptionType.XTREAM, draft("XC API").resolvedType())
        assertEquals(SubscriptionType.M3U8, draft("HLS").resolvedType())
        assertEquals(SubscriptionType.M3U, draft("M3U Playlist").resolvedType())
        assertEquals(SubscriptionType.STALKER, draft("MAG Portal").resolvedType())
        assertEquals(SubscriptionType.STALKER, draft("Ministra").resolvedType())
        assertEquals(SubscriptionType.OTHER, draft("OTT").resolvedType())
        assertEquals(SubscriptionType.OTHER, draft("STB").resolvedType())
        assertEquals(SubscriptionType.OTHER, draft("Unknown provider format").resolvedType())

        // OTT/STB are labels only: supported protocols must be inferred from
        // the actual connection details so they can be synchronized and played.
        assertEquals(
            SubscriptionType.XTREAM,
            SubscriptionDraft("OTT login", "OTT", "http://panel.example", username = "u", password = "p").resolvedType()
        )
        assertEquals(
            SubscriptionType.STALKER,
            SubscriptionDraft("STB portal", "STB", "http://portal.example/c/", macAddress = "00:1A:79:12:34:56").resolvedType()
        )
        assertEquals(
            SubscriptionType.M3U8,
            SubscriptionDraft("OTT HLS", "OTT", "https://cdn.example/live.m3u8").resolvedType()
        )

        assertEquals(
            SubscriptionType.M3U8,
            SubscriptionDraft("Auto", "Unknown", "https://cdn.example/live.m3u8").resolvedType()
        )
        assertEquals(
            SubscriptionType.M3U,
            SubscriptionDraft("Auto", "Unknown", "https://panel.example/get.php?username=u").resolvedType()
        )
        assertEquals(
            SubscriptionType.STALKER,
            SubscriptionDraft("Auto", "Unknown", "http://portal.example/c/", macAddress = "00:1A:79:12:34:56").resolvedType()
        )
        assertEquals(
            SubscriptionType.XTREAM,
            SubscriptionDraft("Auto", "Unknown", "http://panel.example", username = "u", password = "p").resolvedType()
        )
    }

    // -------------------------------------------------------------------------
    // 2. XTREAM CODES AUTH, EXPIRY EDGE CASES, OPTIONAL CATEGORIES, RETRIES & ERRORS
    // -------------------------------------------------------------------------

    @Test
    fun `xtream expiry validation accepts missing zero negative malformed and expired-without-date, rejects only confirmed past`() {
        val now = 1_760_000_000L

        listOf(null, "", "0", "-1", "null", "unlimited", "never", "N/A", "not-a-date").forEach { rawExp ->
            val decision = XtreamClient.evaluateAccount("1", "Active", rawExp, "2", now)
            assertTrue("Expected $rawExp to be accepted", decision.accepted)
            assertEquals("Sans expiration", decision.expirationLabel)
        }

        // Explicit auth=0 is a server rejection even when expiry is missing.
        assertFalse(XtreamClient.evaluateAccount("0", "Expired", null, "1", now).accepted)
        assertTrue(XtreamClient.evaluateAccount("1", "Expired", "0", "1", now).accepted)
        assertTrue(XtreamClient.evaluateAccount("1", "Expired", "bad-date", "1", now).accepted)

        // Confirmed past date -> MUST reject
        assertFalse(XtreamClient.evaluateAccount("1", "Active", (now - 60L).toString(), "1", now).accepted)
        assertFalse(XtreamClient.evaluateAccount("1", "Active", "2020-01-15", "1", now).accepted)
        assertNull(XtreamClient.parseExpirationEpochSeconds("0"))

        // Confirmed future date -> MUST accept
        val futureEpoch = XtreamClient.evaluateAccount("1", "Active", (now + 86400L * 30).toString(), "4", now)
        assertTrue(futureEpoch.accepted)
        assertEquals(4, futureEpoch.maxConnections)

        val futureIso = XtreamClient.evaluateAccount("1", "Active", "2099-12-31 23:59:59", "2", now)
        assertTrue(futureIso.accepted)
    }

    @Test
    fun `xtream succeeds even when all optional category endpoints fail with 500`() = runBlocking {
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("action=get_live_categories") ||
                    path.contains("action=get_vod_categories") ||
                    path.contains("action=get_series_categories") ->
                    MockHttpResponse(statusCode = 500, statusText = "Internal Server Error", body = "DB Error")
                path.contains("action=get_live_streams") ->
                    MockHttpResponse(body = """[{"stream_id":11,"name":"France 2 4K","tv_archive":0,"num":1}]""")
                path.contains("action=get_vod_streams") ->
                    MockHttpResponse(body = """[{"stream_id":22,"name":"Le Mans 4K","container_extension":"mkv"}]""")
                path.contains("action=get_series") ->
                    MockHttpResponse(body = """[{"series_id":33,"name":"Lupin"}]""")
                else ->
                    MockHttpResponse(body = """{"user_info":{"auth":1,"status":"Active","exp_date":null,"max_connections":"2","allowed_output_formats":["m3u8","ts"]}}""")
            }
        }
        try {
            val port = socket.localPort
            val client = XtreamClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            // Also verify URL ending in /player_api.php does not double-append /player_api.php
            val res = client.syncAll(15L, "http://127.0.0.1:$port/player_api.php", "u1", "p1")

            assertEquals("Active", res.account.status)
            assertEquals("Sans expiration", res.account.expirationDate)
            assertEquals(1, res.channels.size)
            assertEquals(15L, res.channels.first().subscriptionId)
            assertEquals("Live TV", res.channels.first().category)
            assertEquals("http://127.0.0.1:$port/live/u1/p1/11.m3u8", res.channels.first().streamUrl)
            assertEquals(2, res.vodItems.size)
            assertTrue(res.vodItems.all { it.subscriptionId == 15L })
        } finally {
            stop()
        }
    }

    @Test
    fun `xtream follows redirects retries transient 503 and fails loudly on stream server error`() = runBlocking {
        val attemptCounter = AtomicInteger(0)
        val (targetSocket, stopTarget) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("action=get_live_streams") -> {
                    val count = attemptCounter.incrementAndGet()
                    if (count == 1) {
                        MockHttpResponse(statusCode = 503, statusText = "Service Unavailable", body = "retry")
                    } else {
                        MockHttpResponse(body = """[{"stream_id":55,"name":"Arte HD","num":1}]""")
                    }
                }
                path.contains("action=get_vod_streams") -> MockHttpResponse(body = "[]")
                path.contains("action=get_series_info") ->
                    MockHttpResponse(body = """{"episodes":{"2":[{"id":"901","episode_num":3,"title":"Chapitre 3","container_extension":"mkv","info":{"duration":"52m"}}]}}""")
                path.contains("action=get_series") ->
                    MockHttpResponse(body = """[{"series_id":88,"name":"Série Redirect"}]""")
                path.contains("action=get_live_categories") ||
                    path.contains("action=get_vod_categories") ||
                    path.contains("action=get_series_categories") ->
                    MockHttpResponse(body = "[]")
                else ->
                    MockHttpResponse(body = """{"user_info":{"auth":1,"status":"Active","exp_date":"0","allowed_output_formats":["ts"]}}""")
            }
        }
        val targetPort = targetSocket.localPort
        val (redirectSocket, stopRedirect) = startMockHttpServer { _, path, _ ->
            MockHttpResponse(
                statusCode = 302,
                statusText = "Found",
                body = "",
                extraHeaders = mapOf("Location" to "http://127.0.0.1:$targetPort$path")
            )
        }
        try {
            val client = XtreamClient(OkHttpClient.Builder().followRedirects(true).readTimeout(5, TimeUnit.SECONDS).build())
            val res = client.syncAll(99L, "http://127.0.0.1:${redirectSocket.localPort}", "alice", "pass")

            assertEquals(2, attemptCounter.get())
            assertEquals(1, res.channels.size)
            assertEquals(99L, res.channels.first().subscriptionId)
            assertEquals("http://127.0.0.1:$targetPort/live/alice/pass/55.ts", res.channels.first().streamUrl)

            val eps = client.fetchSeriesEpisodes(99L, "http://127.0.0.1:${redirectSocket.localPort}", "alice", "pass", "88")
            assertEquals(1, eps.size)
            assertEquals(2, eps.first().seasonNumber)
            assertEquals(3, eps.first().episodeNumber)
            assertEquals("http://127.0.0.1:$targetPort/series/alice/pass/901.mkv", eps.first().streamUrl)
        } finally {
            stopRedirect()
            stopTarget()
        }

        // Now verify HTTP 500 on get_live_streams throws error and NEVER returns silent empty channel list
        val (failingSocket, stopFailing) = startMockHttpServer { _, path, _ ->
            if (path.contains("action=get_live_streams")) {
                MockHttpResponse(statusCode = 500, statusText = "Error", body = "Server Crash")
            } else {
                MockHttpResponse(body = """{"user_info":{"auth":1,"status":"Active","exp_date":"0"}}""")
            }
        }
        try {
            val client = XtreamClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            var threw = false
            try {
                client.syncAll(1L, "http://127.0.0.1:${failingSocket.localPort}", "u", "p")
            } catch (e: IllegalStateException) {
                threw = true
                assertTrue(e.message.orEmpty().contains("500"))
            }
            assertTrue("Expected syncAll to throw on HTTP 500 get_live_streams", threw)
        } finally {
            stopFailing()
        }
    }

    // -------------------------------------------------------------------------
    // 3. STALKER PORTAL HANDSHAKE, PROFILE, CHANNELS, SERIES EPISODES & CREATE_LINK
    // -------------------------------------------------------------------------

    @Test
    fun `stalker fails loudly when handshake fails and resolves channels, seasons, episodes and create_link when valid`() = runBlocking {
        // Test handshake rejection first
        val (denySocket, stopDeny) = startMockHttpServer { _, _, _ ->
            MockHttpResponse(statusCode = 403, statusText = "Forbidden", body = "MAC blocked")
        }
        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            var threw = false
            try {
                client.syncPortal(1L, "http://127.0.0.1:${denySocket.localPort}/c/", "00:1A:79:AA:BB:CC")
            } catch (e: IllegalStateException) {
                threw = true
                assertTrue(e.message.orEmpty().contains("403") || e.message.orEmpty().contains("MAC"))
            }
            assertTrue("Expected Stalker handshake 403 to throw", threw)
        } finally {
            stopDeny()
        }

        // Test full portal sync + season/episode resolution + ffrt/ffmpeg create_link
        val (okSocket, stopOk) = startMockHttpServer { _, path, _ ->
            val portPlaceholder = "__PORT__"
            val body = when {
                path.contains("action=handshake") ->
                    """{"js":{"token":"tok_xyz_987"}}"""
                path.contains("action=get_profile") ->
                    """{"js":{"id":"1","blocked":"0"}}"""
                path.contains("action=get_genres") ->
                    """{"js":[{"id":"3","title":"Cinéma"}]}"""
                path.contains("action=get_all_channels") ->
                    """{"js":{"data":[{"id":"10","name":"Canal+ UHD","cmd":"ffrt http://127.0.0.1:$portPlaceholder/ch/10","tv_genre_id":"3","number":"1"}]}}"""
                path.contains("action=get_ordered_list") && path.contains("season_id=s1") ->
                    """{"js":{"data":[{"id":"e1","series_number":"1","name":"Épisode Pilote","cmd":"/vod/ep1.mkv"}]}}"""
                path.contains("action=get_ordered_list") && path.contains("movie_id=500") ->
                    """{"js":{"data":[{"id":"s1","season_number":"1","is_season":"1","cmd":""}]}}"""
                path.contains("action=get_ordered_list") ->
                    """{"js":{"data":[{"id":"500","name":"Dune Série","cmd":"","is_series":"true","year":"2024"}]}}"""
                path.contains("action=create_link") ->
                    """{"js":{"cmd":"ffmpeg http://127.0.0.1:$portPlaceholder/tokenized/stream.m3u8"}}"""
                else -> "{}"
            }
            MockHttpResponse(body = body.replace(portPlaceholder, "0"))
        }
        try {
            val port = okSocket.localPort
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val portal = "http://127.0.0.1:$port/c/"
            val mac = "00:1a:79:11:22:33"

            val sync = client.syncPortal(44L, portal, mac)
            assertEquals(1, sync.channels.size)
            assertEquals(44L, sync.channels.first().subscriptionId)
            assertEquals("ffrt http://127.0.0.1:0/ch/10", sync.channels.first().stalkerCmd)
            assertEquals(1, sync.vodItems.size)
            assertEquals(VodType.SERIES, sync.vodItems.first().mediaType)
            assertEquals(44L, sync.vodItems.first().subscriptionId)

            val eps = client.fetchSeriesEpisodes(44L, portal, mac, "500")
            assertEquals(1, eps.size)
            assertEquals(44L, eps.first().subscriptionId)
            assertEquals(1, eps.first().seasonNumber)
            assertEquals(1, eps.first().episodeNumber)
            val decodedCmd = StalkerClient.decodeEpisodeCommandUrl(eps.first().streamUrl)
            assertEquals("/vod/ep1.mkv", decodedCmd)

            val playable = client.createPlayableLink(portal, mac, decodedCmd!!, isVod = true)
            assertEquals("http://127.0.0.1:0/tokenized/stream.m3u8", playable)
        } finally {
            stopOk()
        }
    }

    @Test
    fun `m3u client follows redirects retries 503 parses channels and vod and rejects html or http errors`() = runBlocking {
        val attempts = AtomicInteger(0)
        val (targetSocket, stopTarget) = startMockHttpServer { _, _, _ ->
            if (attempts.incrementAndGet() == 1) {
                MockHttpResponse(statusCode = 503, statusText = "Unavailable", body = "busy")
            } else {
                MockHttpResponse(
                    contentType = "audio/x-mpegurl",
                    body = """
                        #EXTM3U
                        #EXTINF:-1 group-title="Direct FR",France 24 HD
                        /live/f24.m3u8
                        #EXTINF:-1 group-title="Films 4K",Dune (2021)
                        https://vod.example.com/movie/dune.mp4
                    """.trimIndent()
                )
            }
        }
        val (redirectSocket, stopRedirect) = startMockHttpServer { _, _, _ ->
            MockHttpResponse(
                statusCode = 302,
                statusText = "Found",
                extraHeaders = mapOf("Location" to "http://127.0.0.1:${targetSocket.localPort}/list.m3u")
            )
        }
        val m3uClient = com.example.data.iptv.M3uClient(
            OkHttpClient.Builder().followRedirects(true).readTimeout(5, TimeUnit.SECONDS).build()
        )
        try {
            val res = m3uClient.fetchAndParse(55L, "http://127.0.0.1:${redirectSocket.localPort}/get.php", "Ma Liste M3U")
            assertEquals(2, attempts.get())
            assertEquals(1, res.channels.size)
            assertEquals(55L, res.channels.first().subscriptionId)
            assertEquals("http://127.0.0.1:${targetSocket.localPort}/live/f24.m3u8", res.channels.first().streamUrl)
            assertEquals(1, res.vodItems.size)
            assertEquals(55L, res.vodItems.first().subscriptionId)
            assertEquals(VodType.MOVIE, res.vodItems.first().mediaType)
        } finally {
            stopRedirect()
            stopTarget()
        }

        // HTML error page must fail loudly instead of creating a fake direct stream channel
        val (htmlSocket, stopHtml) = startMockHttpServer { _, _, _ ->
            MockHttpResponse(statusCode = 200, contentType = "text/html", body = "<html><body>Invalid playlist</body></html>")
        }
        try {
            var threw = false
            try {
                m3uClient.fetchAndParse(1L, "http://127.0.0.1:${htmlSocket.localPort}/playlist.m3u8", "Bad HTML")
            } catch (e: IllegalStateException) {
                threw = true
                assertTrue(e.message.orEmpty().contains("HTML"))
            }
            assertTrue("Expected HTML response to fail validation", threw)
        } finally {
            stopHtml()
        }
    }


    @Test
    fun `stalker profile authorization denial is not swallowed as optional profile failure`() = runBlocking {
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("action=handshake") ->
                    MockHttpResponse(body = """{"js":{"token":"token"}}""")
                path.contains("action=get_profile") ->
                    MockHttpResponse(statusCode = 403, statusText = "Forbidden", body = "MAC blocked")
                else ->
                    MockHttpResponse(body = """{"js":{"data":[{"id":"1","name":"Channel","cmd":"http://stream.test/live"}]}}""")
            }
        }
        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            var thrown = false
            try {
                client.syncPortal(5L, "http://127.0.0.1:${socket.localPort}/c/", "00:1A:79:AA:BB:CC")
            } catch (e: IllegalStateException) {
                thrown = true
                assertTrue(e.message.orEmpty().contains("403"))
            }
            assertTrue("Explicit Stalker profile HTTP 403 must reject the subscription", thrown)
        } finally {
            stop()
        }
    }

    @Test
    fun `stalker retries rate limited genre lookup and keeps returned categories`() = runBlocking {
        val genreAttempts = AtomicInteger(0)
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("action=handshake") ->
                    MockHttpResponse(body = """{"js":{"token":"token"}}""")
                path.contains("action=get_profile") ->
                    MockHttpResponse(body = """{"js":{"blocked":"0"}}""")
                path.contains("action=get_genres") -> {
                    if (genreAttempts.incrementAndGet() == 1) {
                        MockHttpResponse(
                            statusCode = 429,
                            statusText = "Too Many Requests",
                            body = "slow down",
                            extraHeaders = mapOf("Retry-After" to "1")
                        )
                    } else {
                        MockHttpResponse(body = """{"js":[{"id":"9","title":"Sport"}]}""")
                    }
                }
                path.contains("action=get_all_channels") ->
                    MockHttpResponse(body = """{"js":{"data":[{"id":"1","name":"Canal Sport","cmd":"http://stream.test/live","tv_genre_id":"9"}]}}""")
                path.contains("action=get_ordered_list") ->
                    MockHttpResponse(body = """{"js":{"data":[],"total_items":0}}""")
                path.contains("type=series") ->
                    MockHttpResponse(body = """{"js":{"data":[],"total_items":0}}""")
                else -> MockHttpResponse(body = """{"js":[]}""")
            }
        }
        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val result = client.syncPortal(71L, "http://127.0.0.1:${socket.localPort}/c/", "00:1A:79:AA:BB:CC")
            assertEquals(2, genreAttempts.get())
            assertEquals("Sport", result.channels.single().category)
        } finally {
            stop()
        }
    }

    @Test
    fun `stalker malformed vod catalog is not silently accepted as an empty catalog`() = runBlocking {
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("action=handshake") ->
                    MockHttpResponse(body = """{"js":{"token":"token"}}""")
                path.contains("action=get_profile") ->
                    MockHttpResponse(body = """{"js":{"blocked":"0"}}""")
                path.contains("action=get_all_channels") ->
                    MockHttpResponse(body = """{"js":{"data":[{"id":"1","name":"Channel","cmd":"http://stream.test/live"}]}}""")
                path.contains("action=get_ordered_list") ->
                    MockHttpResponse(body = """{"js":{"total_items":12}}""")
                else -> MockHttpResponse(body = """{"js":[]}""")
            }
        }
        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            var thrown = false
            try {
                client.syncPortal(6L, "http://127.0.0.1:${socket.localPort}/c/", "00:1A:79:AA:BB:CC")
            } catch (e: IllegalStateException) {
                thrown = true
                assertTrue(e.message.orEmpty().contains("VOD"))
            }
            assertTrue("Malformed Stalker VOD response must not be reported as a successful sync", thrown)
        } finally {
            stop()
        }
    }


    @Test
    fun `xtream accepts live only package when vod and series actions are unsupported`() = runBlocking {
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("player_api.php") && !path.contains("action=") ->
                    MockHttpResponse(body = """{"user_info":{"auth":1,"status":"Active","exp_date":"0"}}""")
                path.contains("action=get_live_streams") ->
                    MockHttpResponse(body = """[{"stream_id":7,"name":"Live channel"}]""")
                path.contains("action=get_vod_streams") || path.contains("action=get_series") ->
                    MockHttpResponse(statusCode = 404, statusText = "Not Found", body = "Unsupported action")
                else -> MockHttpResponse(body = "[]")
            }
        }
        try {
            val client = XtreamClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val result = client.syncAll(71L, "http://127.0.0.1:${socket.localPort}", "user", "pass")
            assertEquals(1, result.channels.size)
            assertEquals(0, result.vodItems.size)
            assertEquals(71L, result.channels.first().subscriptionId)
        } finally {
            stop()
        }
    }

    @Test
    fun `xtream encodes special characters in playback credential path segments`() = runBlocking {
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("player_api.php") && !path.contains("action=") ->
                    MockHttpResponse(body = """{"user_info":{"auth":1,"status":"Active","exp_date":"0"}}""")
                path.contains("action=get_live_streams") ->
                    MockHttpResponse(body = """[{"stream_id":7,"name":"Live channel"}]""")
                path.contains("action=get_vod_streams") || path.contains("action=get_series") ->
                    MockHttpResponse(statusCode = 404, statusText = "Not Found", body = "Unsupported action")
                else -> MockHttpResponse(body = "[]")
            }
        }
        try {
            val client = XtreamClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val result = client.syncAll(
                73L,
                "http://127.0.0.1:${socket.localPort}",
                "user/name",
                "p#ass"
            )
            val stream = result.channels.single().streamUrl
            assertTrue(stream.contains("/user%2Fname/p%23ass/7.m3u8"))
        } finally {
            stop()
        }
    }

    @Test
    fun `xtream still rejects authorization errors on optional content endpoints`() = runBlocking {
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("player_api.php") && !path.contains("action=") ->
                    MockHttpResponse(body = """{"user_info":{"auth":1,"status":"Active","exp_date":"0"}}""")
                path.contains("action=get_live_streams") ->
                    MockHttpResponse(body = """[{"stream_id":7,"name":"Live channel"}]""")
                path.contains("action=get_vod_streams") ->
                    MockHttpResponse(statusCode = 403, statusText = "Forbidden", body = "Denied")
                else -> MockHttpResponse(body = "[]")
            }
        }
        try {
            val client = XtreamClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            var thrown = false
            try {
                client.syncAll(72L, "http://127.0.0.1:${socket.localPort}", "user", "pass")
            } catch (e: IllegalStateException) {
                thrown = true
                assertTrue(e.message.orEmpty().contains("403"))
            }
            assertTrue("HTTP 403 must not be treated as an unsupported optional action", thrown)
        } finally {
            stop()
        }
    }


    @Test
    fun `stalker loads every paginated vod page and keeps unique items`() = runBlocking {
        val requestedPages = mutableListOf<Int>()
        val requestedPaths = mutableListOf<String>()
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("action=handshake") ->
                    MockHttpResponse(body = """{"js":{"token":"page-token"}}""")
                path.contains("action=get_profile") ->
                    MockHttpResponse(body = """{"js":{"blocked":"0"}}""")
                path.contains("action=get_genres") ->
                    MockHttpResponse(body = """{"js":[]}""")
                path.contains("action=get_all_channels") ->
                    MockHttpResponse(body = """{"js":{"data":[{"id":"live-1","name":"Live test","cmd":"http://stream.test/live"}]}}""")
                path.contains("type=series") ->
                    MockHttpResponse(body = """{"js":{"data":[]}}""")
                path.contains("action=get_ordered_list") -> {
                    requestedPaths += path
                    val page = Regex("[?&]p=(\\d+)").find(path)?.groupValues?.get(1)?.toInt() ?: 1
                    requestedPages += page
                    when (page) {
                        1 -> MockHttpResponse(body = """{"js":{"total_items":"3","max_page_items":"2","data":[{"id":"movie-1","name":"Film 1","cmd":"ffmpeg http://stream.test/1"},{"id":"movie-2","name":"Film 2","cmd":"ffmpeg http://stream.test/2"}]}}""")
                        2 -> MockHttpResponse(body = """{"js":{"total_items":"3","max_page_items":"2","data":[{"id":"movie-3","name":"Film 3","cmd":"ffmpeg http://stream.test/3"}]}}""")
                        else -> MockHttpResponse(body = """{"js":{"data":[]}}""")
                    }
                }
                else -> MockHttpResponse(body = """{}""")
            }
        }
        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val result = client.syncPortal(91L, "http://127.0.0.1:${socket.localPort}/c/", "00:1A:79:AA:BB:CC")
            assertEquals(listOf(1, 2, 3), requestedPages)
            assertTrue("Stalker /c/ portal prefix must be preserved", requestedPaths.all { it.startsWith("/c/portal.php?") })
            assertEquals(3, result.vodItems.size)
            assertEquals(listOf("movie-1", "movie-2", "movie-3"), result.vodItems.map { it.externalId })
            assertTrue(result.vodItems.all { it.subscriptionId == 91L })
        } finally {
            stop()
        }
    }


    @Test
    fun `stalker loads all pages of every series season`() = runBlocking {
        val requestedEpisodePages = mutableListOf<Int>()
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("action=handshake") ->
                    MockHttpResponse(body = """{"js":{"token":"series-token"}}""")
                path.contains("action=get_profile") ->
                    MockHttpResponse(body = """{"js":{"blocked":"0"}}""")
                path.contains("action=get_ordered_list") && path.contains("movie_id=series-2") && !path.contains("season_id=") ->
                    MockHttpResponse(body = """{"js":{"data":[{"id":"season-2","season_number":"2","is_season":"1","cmd":""}]}}""")
                path.contains("action=get_ordered_list") && path.contains("season_id=season-2") -> {
                    val page = Regex("[?&]p=(\\d+)").find(path)?.groupValues?.get(1)?.toInt() ?: 1
                    requestedEpisodePages += page
                    when (page) {
                        1 -> MockHttpResponse(body = """{"js":{"total_items":"3","max_page_items":"2","data":[{"id":"ep-1","series_number":"1","name":"Episode 1","cmd":"/vod/1.mkv"},{"id":"ep-2","series_number":"2","name":"Episode 2","cmd":"/vod/2.mkv"}]}}""")
                        2 -> MockHttpResponse(body = """{"js":{"total_items":"3","max_page_items":"2","data":[{"id":"ep-3","series_number":"3","name":"Episode 3","cmd":"/vod/3.mkv"}]}}""")
                        else -> MockHttpResponse(body = """{"js":{"data":[]}}""")
                    }
                }
                else -> MockHttpResponse(body = """{}""")
            }
        }
        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val episodes = client.fetchSeriesEpisodes(
                92L,
                "http://127.0.0.1:${socket.localPort}/c/",
                "00:1A:79:AA:BB:CC",
                "series-2"
            )
            assertEquals(listOf(1, 2, 3), requestedEpisodePages)
            assertEquals(3, episodes.size)
            assertEquals(listOf(1, 2, 3), episodes.map { it.episodeNumber })
            assertTrue(episodes.all { it.seasonNumber == 2 && it.subscriptionId == 92L })
            assertEquals("/vod/3.mkv", StalkerClient.decodeEpisodeCommandUrl(episodes.last().streamUrl))
        } finally {
            stop()
        }
    }


    @Test
    fun `xtream safely encodes series identifiers in episode requests`() = runBlocking {
        var capturedPath = ""
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            capturedPath = path
            MockHttpResponse(
                body = """{"episodes":{"1":[{"id":"episode-1","title":"Episode 1","container_extension":"mp4"}]}}"""
            )
        }
        try {
            val client = XtreamClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val episodes = client.fetchSeriesEpisodes(
                93L,
                "http://127.0.0.1:${socket.localPort}",
                "user",
                "pass",
                "series/42?x"
            )
            assertTrue("Series identifier must be URL encoded: $capturedPath", capturedPath.contains("series_id=series%2F42%3Fx", ignoreCase = true))
            assertEquals(1, episodes.size)
            assertEquals(93L, episodes.single().subscriptionId)
        } finally {
            stop()
        }
    }




    @Test
    fun `stalker loads every paginated live channel page`() = runBlocking {
        val requestedPages = mutableListOf<Int>()
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("action=handshake") ->
                    MockHttpResponse(body = """{"js":{"token":"live-page-token"}}""")
                path.contains("action=get_profile") ->
                    MockHttpResponse(body = """{"js":{"blocked":"0"}}""")
                path.contains("action=get_genres") ->
                    MockHttpResponse(body = """{"js":[]}""")
                path.contains("action=get_all_channels") -> {
                    val page = Regex("[?&]p=(\\d+)").find(path)?.groupValues?.get(1)?.toInt() ?: 1
                    requestedPages += page
                    when (page) {
                        1 -> MockHttpResponse(body = """{"js":{"total_items":"3","max_page_items":"2","data":[{"id":"live-1","name":"Channel 1","cmd":"http://stream.test/1"},{"id":"live-2","name":"Channel 2","cmd":"http://stream.test/2"}]}}""")
                        2 -> MockHttpResponse(body = """{"js":{"total_items":"3","max_page_items":"2","data":[{"id":"live-3","name":"Channel 3","cmd":"http://stream.test/3"}]}}""")
                        else -> MockHttpResponse(body = """{"js":{"data":[]}}""")
                    }
                }
                path.contains("action=get_ordered_list") ->
                    MockHttpResponse(body = """{"js":{"data":[]}}""")
                else -> MockHttpResponse(body = """{}""")
            }
        }
        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val result = client.syncPortal(94L, "http://127.0.0.1:${socket.localPort}/c/", "00:1A:79:AA:BB:CC")
            assertEquals(listOf(1, 2, 3), requestedPages)
            assertEquals(3, result.channels.size)
            assertEquals(listOf("live-1", "live-2", "live-3"), result.channels.map { it.externalId })
            assertTrue(result.channels.all { it.subscriptionId == 94L })
        } finally {
            stop()
        }
    }



    @Test
    fun `m3u streaming brand group does not turn movie files into series`() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 group-title="Netflix",A Netflix Film
            https://cdn.example/netflix-film.mp4?token=abc
            #EXTINF:-1 group-title="Netflix",A Show S02E03
            https://cdn.example/series/show/episode.mkv
        """.trimIndent()
        val result = M3uParser.parse(
            content = playlist,
            subscriptionId = 79L,
            directStreamUrl = "https://panel.example/playlist.m3u"
        )
        assertEquals(0, result.channels.size)
        assertEquals(2, result.vodItems.size)
        assertEquals(VodType.MOVIE, result.vodItems[0].mediaType)
        assertEquals(VodType.SERIES, result.vodItems[1].mediaType)
    }



    @Test
    fun `m3u direct binary media is accepted without parsing its full body`() = runBlocking {
        val (socket, stop) = startMockHttpServer { _, _, _ ->
            MockHttpResponse(
                contentType = "video/mp4",
                body = "binary-media-placeholder"
            )
        }
        try {
            val url = "http://127.0.0.1:${socket.localPort}/movie.mp4"
            val result = M3uClient(OkHttpClient()).fetchAndParse(95L, url, "Direct video")
            assertEquals(1, result.channels.size)
            assertEquals(url, result.channels.single().streamUrl)
            assertTrue(result.vodItems.isEmpty())
        } finally {
            stop()
        }
    }

    @Test
    fun `stalker resolves ffmpeg prefixed direct stream without portal request`() = runBlocking {
        val client = StalkerClient(OkHttpClient())
        val resolved = client.createPlayableLink(
            portalUrl = "http://127.0.0.1:1/c/",
            macAddress = "00:1A:79:AA:BB:CC",
            cmd = "ffmpeg http://cdn.example/live/channel.m3u8",
            isVod = false
        )
        assertEquals("http://cdn.example/live/channel.m3u8", resolved)
    }


    @Test
    fun `stalker stops when portal repeats final page without pagination metadata`() = runBlocking {
        val livePages = mutableListOf<Int>()
        val vodPages = mutableListOf<Int>()
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("action=handshake") ->
                    MockHttpResponse(body = """{"js":{"token":"no-meta-token"}}""")
                path.contains("action=get_profile") ->
                    MockHttpResponse(body = """{"js":{"blocked":"0"}}""")
                path.contains("action=get_genres") ->
                    MockHttpResponse(body = """{"js":[]}""")
                path.contains("action=get_all_channels") -> {
                    val page = Regex("[?&]p=(\\d+)").find(path)?.groupValues?.get(1)?.toInt() ?: 1
                    livePages += page
                    if (page == 1) MockHttpResponse(body = """{"js":{"data":[{"id":"l1","name":"Live 1","cmd":"http://stream.test/1"},{"id":"l2","name":"Live 2","cmd":"http://stream.test/2"}]}}""")
                    else MockHttpResponse(body = """{"js":{"data":[{"id":"l3","name":"Live 3","cmd":"http://stream.test/3"}]}}""")
                }
                path.contains("type=series") ->
                    MockHttpResponse(body = """{"js":{"data":[]}}""")
                path.contains("action=get_ordered_list") -> {
                    val page = Regex("[?&]p=(\\d+)").find(path)?.groupValues?.get(1)?.toInt() ?: 1
                    vodPages += page
                    if (page == 1) MockHttpResponse(body = """{"js":{"data":[{"id":"v1","name":"Film 1","cmd":"http://stream.test/v1"},{"id":"v2","name":"Film 2","cmd":"http://stream.test/v2"}]}}""")
                    else MockHttpResponse(body = """{"js":{"data":[{"id":"v3","name":"Film 3","cmd":"http://stream.test/v3"}]}}""")
                }
                else -> MockHttpResponse(body = """{}""")
            }
        }
        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val result = client.syncPortal(96L, "http://127.0.0.1:${socket.localPort}/c/", "00:1A:79:AA:BB:CC")
            assertEquals(listOf(1, 2, 3), livePages)
            assertEquals(listOf(1, 2, 3), vodPages)
            assertEquals(3, result.channels.size)
            assertEquals(3, result.vodItems.size)
        } finally {
            stop()
        }
    }


    @Test
    fun `stalker imports catalogs beyond one hundred pages without a fixed ceiling`() = runBlocking {
        val livePages = AtomicInteger(0)
        val vodPages = AtomicInteger(0)
        val (socket, stop) = startMockHttpServer { _, requestPath, _ ->
            when {
                requestPath.contains("action=handshake") ->
                    MockHttpResponse(body = """{"js":{"token":"large-catalog-token"}}""")
                requestPath.contains("action=get_profile") ->
                    MockHttpResponse(body = """{"js":{"blocked":"0"}}""")
                requestPath.contains("action=get_genres") ->
                    MockHttpResponse(body = """{"js":[]}""")
                requestPath.contains("action=get_all_channels") -> {
                    val page = Regex("[?&]p=(\\d+)").find(requestPath)?.groupValues?.get(1)?.toInt() ?: 1
                    livePages.incrementAndGet()
                    val data = if (page <= 101) """[{"id":"live-$page","name":"Live $page","cmd":"http://stream.test/$page"}]""" else "[]"
                    MockHttpResponse(body = """{"js":{"total_items":101,"max_page_items":1,"data":$data}}""")
                }
                requestPath.contains("type=series") ->
                    MockHttpResponse(body = """{"js":{"data":[]}}""")
                requestPath.contains("action=get_ordered_list") -> {
                    val page = Regex("[?&]p=(\\d+)").find(requestPath)?.groupValues?.get(1)?.toInt() ?: 1
                    vodPages.incrementAndGet()
                    val data = if (page <= 101) """[{"id":"vod-$page","name":"Film $page","cmd":"http://stream.test/vod-$page"}]""" else "[]"
                    MockHttpResponse(body = """{"js":{"total_items":101,"max_page_items":1,"data":$data}}""")
                }
                else -> MockHttpResponse(body = """{}""")
            }
        }
        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val result = client.syncPortal(97L, "http://127.0.0.1:${socket.localPort}/c/", "00:1A:79:AA:BB:CC")
            assertEquals(101, result.channels.size)
            assertEquals(101, result.vodItems.size)
            // 101 non-empty pages plus one empty page to confirm the real end.
            assertEquals(102, livePages.get())
            assertEquals(102, vodPages.get())
        } finally {
            stop()
        }
    }


    @Test
    fun `m3u parser handles large vod playlists without quadratic featured scans or fixed caps`() {
        val itemCount = 12_000
        val playlist = buildString {
            appendLine("#EXTM3U")
            repeat(itemCount) { index ->
                appendLine("#EXTINF:-1 group-title=\"Films\",Film $index")
                appendLine("https://cdn.example/movie/$index.mp4?token=$index")
            }
        }

        val result = M3uParser.parse(
            content = playlist,
            subscriptionId = 120L,
            directStreamUrl = "https://panel.example/playlist.m3u"
        )

        assertEquals(itemCount, result.vodItems.size)
        assertTrue(result.channels.isEmpty())
        assertEquals(6, result.vodItems.count { it.isFeatured })
        assertTrue(result.vodItems.all { it.mediaType == VodType.MOVIE })
    }


    @Test
    fun `stalker stops when a page has only previously seen ids with changed metadata`() = runBlocking {
        val requestedPages = mutableListOf<Int>()
        val (socket, stop) = startMockHttpServer { _, path, _ ->
            when {
                path.contains("action=handshake") ->
                    MockHttpResponse(body = """{"js":{"token":"changed-page-token"}}""")
                path.contains("action=get_profile") ->
                    MockHttpResponse(body = """{"js":{"blocked":"0"}}""")
                path.contains("action=get_genres") ->
                    MockHttpResponse(body = """{"js":[]}""")
                path.contains("action=get_all_channels") ->
                    MockHttpResponse(body = """{"js":{"data":[]}}""")
                path.contains("type=series") ->
                    MockHttpResponse(body = """{"js":{"data":[]}}""")
                path.contains("action=get_ordered_list") -> {
                    val page = Regex("[?&]p=(\\d+)").find(path)?.groupValues?.get(1)?.toInt() ?: 1
                    requestedPages += page
                    when (page) {
                        1 -> MockHttpResponse(body = """{"js":{"data":[{"id":"same-id","name":"Film original","cmd":"http://stream.test/1"}]}}""")
                        else -> MockHttpResponse(body = """{"js":{"data":[{"id":"same-id","name":"Film metadata changed","cmd":"http://stream.test/1"}]}}""")
                    }
                }
                else -> MockHttpResponse(body = """{}""")
            }
        }
        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val result = client.syncPortal(98L, "http://127.0.0.1:${socket.localPort}/c/", "00:1A:79:AA:BB:CC")
            assertEquals(listOf(1, 2), requestedPages)
            assertEquals(1, result.vodItems.size)
            assertEquals("Film original", result.vodItems.single().title)
        } finally {
            stop()
        }
    }

}
