package com.example

import com.example.data.iptv.M3uParser
import com.example.data.iptv.PublicDemoStreams
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.XtreamClient
import com.example.data.local.SubscriptionEntity
import com.example.data.model.ChannelSection
import com.example.data.model.SubscriptionDraft
import com.example.data.model.SubscriptionType
import com.example.data.model.VodType
import com.example.data.preferences.UserPreferencesRepository
import com.example.qr.LocalQrOnboardingServer
import com.example.qr.QrCodeUtils
import com.example.ui.navigation.LiliNavTab
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class Lili8kEndToEndVerificationTest {

    @Test
    fun `xtream client syncs live sport replay movies series and episodes over http`() = runBlocking {
        val serverSocket = ServerSocket(0)
        val port = serverSocket.localPort
        val running = AtomicBoolean(true)
        val serverThread = thread(isDaemon = true) {
            while (running.get() && !serverSocket.isClosed) {
                val client = runCatching { serverSocket.accept() }.getOrNull() ?: break
                client.use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    val reqLine = reader.readLine().orEmpty()
                    while (true) {
                        val h = reader.readLine() ?: break
                        if (h.isEmpty()) break
                    }
                    val path = reqLine.split(" ").getOrNull(1).orEmpty()
                    val body = when {
                        path.contains("action=get_live_categories") ->
                            """[{"category_id":"1","category_name":"France TV"},{"category_id":"2","category_name":"Sport"}]"""
                        path.contains("action=get_vod_categories") ->
                            """[{"category_id":"10","category_name":"Action 4K"}]"""
                        path.contains("action=get_series_categories") ->
                            """[{"category_id":"20","category_name":"Séries Prestige"}]"""
                        path.contains("action=get_live_streams") ->
                            """[
                                {"stream_id":101,"name":"TF1 4K","category_id":"1","tv_archive":0,"num":1},
                                {"stream_id":102,"name":"beIN Sports 1","category_id":"2","tv_archive":0,"num":2},
                                {"stream_id":103,"name":"Arte Replay","category_id":"1","tv_archive":1,"tv_archive_duration":7,"num":3}
                            ]"""
                        path.contains("action=get_vod_streams") ->
                            """[{"stream_id":201,"name":"Dune 4K","category_id":"10","container_extension":"mp4","rating":"8.4"}]"""
                        path.contains("action=get_series_info") ->
                            """{"episodes":{"1":[{"id":"501","episode_num":1,"title":"Pilote","container_extension":"mp4","info":{"duration":"45m","plot":"Début"}}]}}"""
                        path.contains("action=get_series") ->
                            """[{"series_id":301,"name":"Horizon","category_id":"20","rating":"8.7"}]"""
                        else ->
                            """{"user_info":{"auth":1,"status":"Active","exp_date":"1893456000","max_connections":"2"}}"""
                    }
                    val writer = OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)
                    writer.write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.toByteArray().size}\r\nConnection: close\r\n\r\n")
                    writer.write(body)
                    writer.flush()
                }
            }
        }

        try {
            val client = XtreamClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val base = "http://127.0.0.1:$port"
            val result = client.syncAll(1L, base, "demoUser", "demoPass")

            assertEquals("Active", result.account.status)
            assertEquals(2, result.account.maxConnections)
            assertEquals(3, result.channels.size)
            assertEquals(ChannelSection.LIVE, result.channels.first { it.name == "TF1 4K" }.section)
            assertEquals(ChannelSection.SPORT, result.channels.first { it.name == "beIN Sports 1" }.section)
            assertEquals(ChannelSection.REPLAY, result.channels.first { it.name == "Arte Replay" }.section)
            assertEquals("$base/live/demoUser/demoPass/101.m3u8", result.channels.first { it.name == "TF1 4K" }.streamUrl)

            val movie = result.vodItems.first { it.mediaType == VodType.MOVIE }
            assertEquals("Dune 4K", movie.title)
            assertEquals("$base/movie/demoUser/demoPass/201.mp4", movie.streamUrl)

            val series = result.vodItems.first { it.mediaType == VodType.SERIES }
            assertEquals("Horizon", series.title)

            val episodes = client.fetchSeriesEpisodes(1L, base, "demoUser", "demoPass", series.externalId)
            assertEquals(1, episodes.size)
            assertEquals("$base/series/demoUser/demoPass/501.mp4", episodes.first().streamUrl)
        } finally {
            running.set(false)
            runCatching { serverSocket.close() }
            serverThread.join(1000)
        }
    }

    @Test
    fun `stalker client performs handshake syncs portal and resolves create_link`() = runBlocking {
        val serverSocket = ServerSocket(0)
        val port = serverSocket.localPort
        val running = AtomicBoolean(true)
        val sawMacHeader = AtomicBoolean(false)
        val serverThread = thread(isDaemon = true) {
            while (running.get() && !serverSocket.isClosed) {
                val client = runCatching { serverSocket.accept() }.getOrNull() ?: break
                client.use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    val reqLine = reader.readLine().orEmpty()
                    while (true) {
                        val h = reader.readLine() ?: break
                        if (h.isEmpty()) break
                        if (h.contains("mac=00:1A:79:11:22:33", ignoreCase = true)) {
                            sawMacHeader.set(true)
                        }
                    }
                    val path = reqLine.split(" ").getOrNull(1).orEmpty()
                    val body = when {
                        path.contains("action=handshake") ->
                            """{"js":{"token":"tok_abc123"}}"""
                        path.contains("action=get_genres") ->
                            """{"js":[{"id":"9","title":"Cinéma"}]}"""
                        path.contains("action=get_all_channels") ->
                            """{"js":{"data":[{"id":"11","name":"Canal+ 4K","cmd":"ffmpeg http://127.0.0.1:$port/live/cplus.m3u8","tv_genre_id":"9","number":"1"}]}}"""
                        path.contains("type=series") ->
                            """{"js":{"data":[]}}"""
                        path.contains("action=get_ordered_list") ->
                            """{"js":{"data":[{"id":"77","name":"Interstellar","cmd":"/media/77.mkv","is_series":"0","year":"2014"}]}}"""
                        path.contains("action=create_link") ->
                            """{"js":{"cmd":"ffmpeg http://127.0.0.1:$port/resolved/stream.m3u8"}}"""
                        else -> "{}"
                    }
                    val writer = OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)
                    writer.write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.toByteArray().size}\r\nConnection: close\r\n\r\n")
                    writer.write(body)
                    writer.flush()
                }
            }
        }

        try {
            val client = StalkerClient(OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build())
            val portal = "http://127.0.0.1:$port/c/"
            val mac = "00:1a:79:11:22:33"
            val sync = client.syncPortal(2L, portal, mac)

            assertTrue(sawMacHeader.get())
            assertEquals(1, sync.channels.size)
            assertEquals("Canal+ 4K", sync.channels.first().name)
            assertEquals(1, sync.vodItems.size)
            assertEquals("Interstellar", sync.vodItems.first().title)

            val resolved = client.createPlayableLink(portal, mac, "/media/77.mkv", isVod = true)
            assertEquals("http://127.0.0.1:$port/resolved/stream.m3u8", resolved)
        } finally {
            running.set(false)
            runCatching { serverSocket.close() }
            serverThread.join(1000)
        }
    }

    @Test
    fun `m3u8 fallback and public demo streams remain valid and populated`() {
        val directM3u8 = M3uParser.parse(
            content = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1280000\nsegment.ts",
            subscriptionId = 5L,
            directStreamName = "LILI8K Direct",
            directStreamUrl = "https://cdn.example.com/live/master.m3u8"
        )
        assertEquals(1, directM3u8.channels.size)
        assertEquals("https://cdn.example.com/live/master.m3u8", directM3u8.channels.first().streamUrl)

        val demoChannels = PublicDemoStreams.buildDemoChannels(9L)
        val demoVod = PublicDemoStreams.buildDemoVod(9L)
        val demoEpisodes = PublicDemoStreams.buildDemoEpisodes(9L)
        assertTrue(demoChannels.isNotEmpty())
        assertTrue(demoVod.isNotEmpty())
        assertTrue(demoEpisodes.isNotEmpty())
        assertTrue(demoChannels.all { it.streamUrl.startsWith("http") })
    }

    @Test
    fun `local qr onboarding server accepts phone subscription post`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val received = CompletableDeferred<SubscriptionDraft>()
        val server = LocalQrOnboardingServer(scope) { draft ->
            received.complete(draft)
        }

        try {
            val urlStr = server.start()
            org.junit.Assume.assumeNotNull("Skipping LAN QR server test without non-loopback IPv4 interface", urlStr)
            val parsed = URL(urlStr!!)
            val base = "http://127.0.0.1:${parsed.port}"

            // Verify mobile HTML portal responds 200 on the LILI STUDIO path
            val token = parsed.query.substringAfter("t=")
            assertTrue("LILI STUDIO QR token must be a 128-bit hex secret", Regex("[a-f0-9]{32}").matches(token))
            assertTrue("QR must point to the LILI STUDIO portal", parsed.path.startsWith("/lilistudio"))
            val getConn = (URL("$base${parsed.file}").openConnection() as HttpURLConnection)
            assertEquals(200, getConn.responseCode)
            val html = getConn.inputStream.bufferedReader().readText()
            assertTrue(html.contains("LILI"))
            assertTrue(html.contains("STUDIO"))
            getConn.disconnect()

            // Invalid token must be rejected
            val badGet = (URL("$base/lilistudio?t=deadbeef").openConnection() as HttpURLConnection)
            assertEquals(403, badGet.responseCode)
            badGet.disconnect()

            // Verify POST /api/subscribe delivers SubscriptionDraft
            val postConn = (URL("$base/api/subscribe?t=$token").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val payload = """{"type":"STALKER","name":"Salon TV","serverUrl":"http://portal.test/c/","macAddress":"00:1A:79:AA:BB:CC"}"""
            postConn.outputStream.use { it.write(payload.toByteArray()) }
            assertEquals(200, postConn.responseCode)
            postConn.disconnect()

            val draft = withTimeout(3000L) { received.await() }
            assertEquals("Salon TV", draft.name)
            assertEquals(SubscriptionType.STALKER, draft.resolvedType())
            assertEquals("00:1A:79:AA:BB:CC", draft.macAddress)

            // The same pairing token is single-use: replaying the POST must be refused
            val replayConn = (URL("$base/api/subscribe?t=$token").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            replayConn.outputStream.use { it.write(payload.toByteArray()) }
            assertEquals(409, replayConn.responseCode)
            replayConn.disconnect()
        } finally {
            server.stop()
            scope.cancel()
        }
    }

    @Test
    fun `qr roundtrip supports all 4 protocols and parental pin rejects wrong code`() {
        SubscriptionType.entries.forEach { proto ->
            val sub = SubscriptionEntity(
                id = 10L,
                name = "Test ${proto.name}",
                type = proto,
                serverUrl = "https://iptv.example.com/list",
                username = "u1",
                password = "p1",
                macAddress = "00:1A:79:12:34:56"
            )
            val encoded = QrCodeUtils.encodeSubscriptionPayload(sub)
            val decoded = QrCodeUtils.parseSubscriptionPayload(encoded)
            assertNotNull(decoded)
            assertEquals(proto.name, decoded?.type)
        }

        val pinHash = UserPreferencesRepository.hashPin("4826")
        assertTrue(UserPreferencesRepository.verifyPin("4826", pinHash))
        assertFalse(UserPreferencesRepository.verifyPin("0000", pinHash))
        assertFalse(UserPreferencesRepository.verifyPin("1234", pinHash))
    }

    @Test
    fun `all 8 french navigation tabs remain intact`() {
        val labels = LiliNavTab.entries.map { it.labelFr }
        assertTrue(
            labels.containsAll(
                listOf("Accueil", "Live TV", "Films", "Séries", "Sport", "Replay", "Favoris", "Paramètres")
            )
        )
    }
}
