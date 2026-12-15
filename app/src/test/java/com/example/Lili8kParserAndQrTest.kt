package com.example

import com.example.data.iptv.M3uParser
import com.example.data.local.SubscriptionEntity
import com.example.data.model.ChannelSection
import com.example.data.model.SubscriptionType
import com.example.data.model.VodType
import com.example.qr.QrCodeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Lili8kParserAndQrTest {

    @Test
    fun `m3u parser classifies live sport replay movies series and adult`() {
        val sampleM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="tf1" tvg-logo="https://img.test/tf1.png" group-title="France HD",TF1 4K
            http://iptv.example.com/live/tf1.m3u8
            #EXTINF:-1 tvg-id="bein1" group-title="Sport Direct",beIN Sports 1 FHD
            http://iptv.example.com/live/bein1.m3u8
            #EXTINF:-1 catchup="default" catchup-days="7" group-title="Général",Arte Replay
            http://iptv.example.com/live/arte.m3u8
            #EXTINF:-1 group-title="Cinéma VOD",Inception (2010)
            http://iptv.example.com/movie/inception.mp4
            #EXTINF:-1 group-title="Séries FR",Lupin S01E01
            http://iptv.example.com/series/lupin_s01e01.mp4
            #EXTINF:-1 group-title="Adult 18+",Private Night
            http://iptv.example.com/live/adult.m3u8
        """.trimIndent()

        val result = M3uParser.parse(sampleM3u, subscriptionId = 42L)

        assertEquals(4, result.channels.size)
        assertEquals(2, result.vodItems.size)

        val tf1 = result.channels.first { it.name == "TF1 4K" }
        assertEquals(ChannelSection.LIVE, tf1.section)
        assertEquals("4K", tf1.qualityBadge)

        val bein = result.channels.first { it.name.contains("beIN") }
        assertEquals(ChannelSection.SPORT, bein.section)

        val arte = result.channels.first { it.name == "Arte Replay" }
        assertEquals(ChannelSection.REPLAY, arte.section)
        assertEquals(7, arte.catchupDays)

        val adult = result.channels.first { it.name == "Private Night" }
        assertTrue(adult.isAdult)

        val movie = result.vodItems.first { it.mediaType == VodType.MOVIE }
        assertEquals("2010", movie.year)

        val series = result.vodItems.first { it.mediaType == VodType.SERIES }
        assertTrue(series.title.contains("Lupin"))
    }

    @Test
    fun `qr payload roundtrip preserves subscription details`() {
        val sub = SubscriptionEntity(
            id = 1L,
            name = "Salon Paris 8K",
            type = SubscriptionType.XTREAM,
            serverUrl = "http://vip.lili.example:8080",
            username = "alice",
            password = "secret"
        )
        val encoded = QrCodeUtils.encodeSubscriptionPayload(sub)
        val decoded = QrCodeUtils.parseSubscriptionPayload(encoded)

        assertNotNull(decoded)
        assertEquals("Salon Paris 8K", decoded?.name)
        assertEquals(SubscriptionType.XTREAM, decoded?.resolvedType())
        assertEquals("http://vip.lili.example:8080", decoded?.serverUrl)
        assertEquals("alice", decoded?.username)
        assertEquals("secret", decoded?.password)
    }

    @Test
    fun `qr payload parses direct m3u8 url`() {
        val draft = QrCodeUtils.parseSubscriptionPayload("https://stream.example.com/live/master.m3u8")
        assertNotNull(draft)
        assertEquals(SubscriptionType.M3U8, draft?.resolvedType())
    }

    @Test
    fun `qr payload roundtrip preserves stalker portal and mac address`() {
        val sub = SubscriptionEntity(
            id = 2L,
            name = "Stalker Salon",
            type = SubscriptionType.STALKER,
            serverUrl = "http://portal.example/c/",
            macAddress = "00:1A:79:12:34:56"
        )

        val decoded = QrCodeUtils.parseSubscriptionPayload(QrCodeUtils.encodeSubscriptionPayload(sub))

        assertNotNull(decoded)
        assertEquals("Stalker Salon", decoded?.name)
        assertEquals(SubscriptionType.STALKER, decoded?.resolvedType())
        assertEquals("http://portal.example/c/", decoded?.serverUrl)
        assertEquals("00:1A:79:12:34:56", decoded?.macAddress)
    }

    @Test
    fun `qr payload roundtrip preserves m3u playlist url with query credentials`() {
        val sub = SubscriptionEntity(
            id = 3L,
            name = "Playlist Maison",
            type = SubscriptionType.M3U,
            serverUrl = "https://cdn.example/list.m3u?user=alice&token=a%2Bb%3D"
        )

        val decoded = QrCodeUtils.parseSubscriptionPayload(QrCodeUtils.encodeSubscriptionPayload(sub))

        assertNotNull(decoded)
        assertEquals("Playlist Maison", decoded?.name)
        assertEquals(SubscriptionType.M3U, decoded?.resolvedType())
        assertEquals(sub.serverUrl, decoded?.serverUrl)
    }


    @Test
    fun `m3u parser reads a lazy playlist containing 60k channels`() {
        val lines = sequence {
            yield("#EXTM3U")
            repeat(60_000) { index ->
                yield("""#EXTINF:-1 group-title="France",Channel $index""")
                yield("https://stream.example.com/live/$index.m3u8")
            }
        }

        val result = M3uParser.parseLines(
            lines = lines,
            subscriptionId = 99L
        )

        assertEquals(60_000, result.channels.size)
        assertEquals("Channel 0", result.channels.first().name)
        assertEquals("Channel 59999", result.channels.last().name)
    }

}
