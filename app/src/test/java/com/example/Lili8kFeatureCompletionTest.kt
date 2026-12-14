package com.example

import com.example.data.iptv.XtreamClient
import com.example.data.local.ChannelEntity
import com.example.data.local.VodItemEntity
import com.example.data.model.ChannelSection
import com.example.data.model.VodType
import com.example.data.remote.IslamicAndRamadanService
import com.example.data.update.AppUpdateManager
import com.example.ui.navigation.LiliNavTab
import com.example.ui.screens.StreamingPlatformsCatalog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Lili8kFeatureCompletionTest {

    @Test
    fun xtreamAccountAcceptsMissingNullZeroAndUnparseableExpiration() {
        val now = 1_750_000_000L

        val nullExp = XtreamClient.evaluateAccount("1", "Active", null, "2", now)
        assertTrue(nullExp.accepted)
        assertEquals("Sans expiration", nullExp.expirationLabel)

        val zeroExp = XtreamClient.evaluateAccount("1", "Active", "0", "1", now)
        assertTrue(zeroExp.accepted)
        assertEquals("Sans expiration", zeroExp.expirationLabel)

        val unknownExp = XtreamClient.evaluateAccount("1", "Active", "unlimited", "1", now)
        assertTrue(unknownExp.accepted)
        assertNull(XtreamClient.parseExpirationEpochSeconds("unlimited"))

        val fakeExpiredWithoutDate = XtreamClient.evaluateAccount("1", "Expired", null, "1", now)
        assertTrue(fakeExpiredWithoutDate.accepted)
        assertEquals("Actif", fakeExpiredWithoutDate.statusLabel)

        val futureExp = XtreamClient.evaluateAccount("1", "Active", (now + 86_400L).toString(), "3", now)
        assertTrue(futureExp.accepted)
        assertEquals(3, futureExp.maxConnections)
    }

    @Test
    fun xtreamAccountRejectsOnlyConfirmedPastExpirationOrBannedAccount() {
        val now = 1_750_000_000L

        val expired = XtreamClient.evaluateAccount("1", "Active", (now - 3600L).toString(), "1", now)
        assertFalse(expired.accepted)
        assertEquals("Expiré", expired.statusLabel)
        assertNotNull(expired.rejectionReason)

        val banned = XtreamClient.evaluateAccount("0", "Banned", null, "1", now)
        assertFalse(banned.accepted)
    }

    @Test
    fun navigationExposesAllRequiredSections() {
        val names = LiliNavTab.entries.map { it.name }.toSet()
        val expected = setOf(
            "ACCUEIL", "LIVE_TV", "FILMS", "SERIES", "KIDS", "SPORT", "REPLAY",
            "DOCUMENTAIRES", "CINEMA", "CULTURE", "LIVRES", "MUSIQUE",
            "ACTUALITES", "JEUX", "FAMILLE", "ISLAM", "RAMADAN", "FAVORIS", "PARAMETRES"
        )
        assertTrue(names.containsAll(expected))
        assertEquals(19, LiliNavTab.entries.size)
    }

    @Test
    fun streamingPlatformsCatalogMatchesUserSourcesWithoutMocking() {
        val ids = StreamingPlatformsCatalog.platforms.map { it.id }.toSet()
        assertTrue(
            ids.containsAll(
                listOf("netflix", "prime", "disney", "shahid", "apple", "youtube", "max", "paramount", "hulu", "peacock", "crunchyroll")
            )
        )
        val netflix = StreamingPlatformsCatalog.platforms.first { it.id == "netflix" }
        val vod = listOf(
            VodItemEntity(
                subscriptionId = 1L,
                externalId = "v1",
                title = "Stranger World (Netflix)",
                mediaType = VodType.SERIES,
                category = "Netflix Originals",
                streamUrl = "https://example.com/v1.mp4"
            ),
            VodItemEntity(
                subscriptionId = 1L,
                externalId = "v2",
                title = "Nature Planet",
                mediaType = VodType.MOVIE,
                category = "Documentaire",
                streamUrl = "https://example.com/v2.mp4"
            )
        )
        val channels = listOf(
            ChannelEntity(
                subscriptionId = 1L,
                externalId = "c1",
                name = "YouTube Kids Live",
                category = "Jeunesse",
                section = ChannelSection.LIVE,
                streamUrl = "https://example.com/c1.m3u8"
            )
        )
        val matchedVod = StreamingPlatformsCatalog.matchVodForPlatform(netflix, vod)
        assertEquals(1, matchedVod.size)
        assertEquals("v1", matchedVod.first().externalId)

        val youtube = StreamingPlatformsCatalog.platforms.first { it.id == "youtube" }
        val matchedCh = StreamingPlatformsCatalog.matchChannelsForPlatform(youtube, channels)
        assertEquals(1, matchedCh.size)
    }

    @Test
    fun islamicServiceHasAll114SurahsQiblaAndSolarTimes() {
        assertEquals(114, IslamicAndRamadanService.all114Surahs.size)
        assertEquals("الفاتحة", IslamicAndRamadanService.all114Surahs.first().arabicName)
        assertEquals("الناس", IslamicAndRamadanService.all114Surahs.last().arabicName)

        val paris = IslamicAndRamadanService.supportedCities.first { it.city == "Paris" }
        val bearing = IslamicAndRamadanService.computeQiblaBearingDegrees(paris.latitude, paris.longitude)
        assertTrue("Expected Qibla from Paris around 119 deg, got $bearing", bearing in 115.0..125.0)

        val fallbackTimes = IslamicAndRamadanService.computeAstronomicalFallback(paris, 0)
        val hhmmRegex = Regex("""^\d{2}:\d{2}$""")
        assertTrue(hhmmRegex.matches(fallbackTimes.fajr))
        assertTrue(hhmmRegex.matches(fallbackTimes.dhuhr))
        assertTrue(hhmmRegex.matches(fallbackTimes.maghrib))
        assertTrue(hhmmRegex.matches(fallbackTimes.isha))

        val countdown = IslamicAndRamadanService.computeRamadanCountdown(fallbackTimes)
        assertTrue(countdown.first.isNotBlank())
        assertTrue(countdown.second.contains(":"))
    }

    @Test
    fun appUpdateManagerComparesVersionsAndParsesGitHubRelease() {
        assertTrue(AppUpdateManager.isNewerVersion("2.0.0", 2, "1.0", 1))
        assertTrue(AppUpdateManager.isNewerVersion("1.1.0", 1, "1.0", 1))
        assertFalse(AppUpdateManager.isNewerVersion("1.0", 1, "1.0", 1))

        val jsonText = """
            {
              "tag_name": "v2.4.0",
              "versionCode": 4,
              "body": "Améliorations Lecteur 8K",
              "assets": [
                { "browser_download_url": "https://github.com/rokhoualin/LILI8K/releases/download/v2.4.0/LILI8K-v2.4.0.apk" }
              ]
            }
        """.trimIndent()
        val parsed = AppUpdateManager.parseReleaseJson(Json.parseToJsonElement(jsonText).jsonObject)
        assertNotNull(parsed)
        assertEquals("2.4.0", parsed?.versionName)
        assertEquals(4, parsed?.versionCode)
        assertTrue(parsed?.downloadUrl?.endsWith(".apk") == true)
    }
}
