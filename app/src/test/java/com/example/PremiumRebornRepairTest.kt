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
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader
import java.net.InetSocketAddress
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
}
