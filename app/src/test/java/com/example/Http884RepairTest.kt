package com.example

import com.example.data.iptv.PlaybackDiagnostics
import com.example.data.iptv.XtreamClient
import com.example.qr.QrCodeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
