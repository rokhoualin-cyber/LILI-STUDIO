package com.example

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.SessionCookieJar
import com.example.data.iptv.StalkerClient
import com.example.data.local.Lili8kDatabase
import com.example.data.local.SubscriptionEntity
import com.example.data.model.SubscriptionType
import com.example.data.repository.IptvRepository
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.Dns
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.net.UnknownHostException
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SilverVpnStalkerTest {

    private lateinit var db: Lili8kDatabase
    private lateinit var repository: IptvRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(context, Lili8kDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = IptvRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun silverVpnPresetIsIndependentIdempotentAndUsesNoFakeCredentials() = runBlocking {
        // Seed an existing active Xtream subscription first
        val existingId = db.subscriptionDao().insert(
            SubscriptionEntity(
                name = "Existing Xtream",
                type = SubscriptionType.XTREAM,
                serverUrl = "http://existing.example.com",
                username = "user",
                password = "pw",
                isActive = true,
                status = "Actif"
            )
        )

        val silver = repository.ensurePresetSilverVpnSubscription()
        assertEquals("SilverVPN", silver.name)
        assertEquals(SubscriptionType.STALKER, silver.type)
        assertEquals("http://Silvervpn.me:80", silver.serverUrl)
        assertEquals("00:1A:79:E9:7F:28", silver.macAddress)
        assertEquals("", silver.username)
        assertEquals("", silver.password)
        // Must NOT displace the existing active subscription
        assertFalse(silver.isActive)
        assertEquals(existingId, db.subscriptionDao().getActiveOnce()?.id)

        // Calling again must be idempotent (no duplicates)
        val silverAgain = repository.ensurePresetSilverVpnSubscription()
        assertEquals(silver.id, silverAgain.id)
        assertEquals(2, db.subscriptionDao().getAllOnce().size)

        // User can switch active/default to SilverVPN and delete it cleanly
        repository.setActiveSubscription(silver.id)
        assertEquals(silver.id, db.subscriptionDao().getActiveOnce()?.id)

        repository.deleteSubscription(silver.id)
        assertEquals(1, db.subscriptionDao().getAllOnce().size)
        assertEquals(existingId, db.subscriptionDao().getActiveOnce()?.id)
    }

    @Test
    fun silverVpnBecomesActiveWhenNoOtherSubscriptionExists() = runBlocking {
        val silver = repository.ensurePresetSilverVpnSubscription()
        assertTrue(silver.isActive)
        assertEquals("00:1A:79:E9:7F:28", silver.macAddress)
    }

    @Test
    fun stalkerClientIsolatesCookiesBetweenTwoMacsOnSameHost() = runBlocking {
        val observed = CopyOnWriteArrayList<Pair<String, String>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/portal.php") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            val cookie = ex.requestHeaders.getFirst("Cookie").orEmpty()
            val mac = cookie.substringAfter("mac=", "").substringBefore(";").trim()
            if (q.contains("action=handshake")) {
                val sess = if (mac.endsWith("01")) "SESS_MAC_ONE" else "SESS_MAC_TWO"
                ex.responseHeaders.add("Set-Cookie", "PHPSESSID=$sess; Path=/")
                val tok = if (mac.endsWith("01")) "tok_one" else "tok_two"
                val body = """{"js":{"token":"$tok"}}""".toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            } else if (q.contains("action=get_profile")) {
                val body = """{"js":{"id":1}}""".toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            } else if (q.contains("action=create_link")) {
                observed.add(mac to cookie)
                val body = """{"js":{"cmd":"http://stream.local/${mac.takeLast(2)}.ts"}}""".toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            } else {
                ex.sendResponseHeaders(404, 0)
                ex.responseBody.close()
            }
        }
        server.start()
        try {
            val port = server.address.port
            val sharedClient = OkHttpClient.Builder().cookieJar(SessionCookieJar()).build()
            val stalker = StalkerClient(sharedClient)

            val link1 = stalker.createPlayableLink(
                portalUrl = "http://127.0.0.1:$port",
                macAddress = "00:1A:79:00:00:01",
                cmd = "cmd://ch/1",
                isVod = false
            )
            val link2 = stalker.createPlayableLink(
                portalUrl = "http://127.0.0.1:$port",
                macAddress = "00:1A:79:00:00:02",
                cmd = "cmd://ch/2",
                isVod = false
            )
            assertEquals("http://stream.local/01.ts", link1)
            assertEquals("http://stream.local/02.ts", link2)

            val mac1Cookie = observed.first { it.first.endsWith("01") }.second
            val mac2Cookie = observed.first { it.first.endsWith("02") }.second
            assertTrue("MAC1 should receive SESS_MAC_ONE: $mac1Cookie", mac1Cookie.contains("PHPSESSID=SESS_MAC_ONE"))
            assertFalse("MAC1 must NOT leak SESS_MAC_TWO: $mac1Cookie", mac1Cookie.contains("SESS_MAC_TWO"))
            assertTrue("MAC2 should receive SESS_MAC_TWO: $mac2Cookie", mac2Cookie.contains("PHPSESSID=SESS_MAC_TWO"))
            assertFalse("MAC2 must NOT leak SESS_MAC_ONE: $mac2Cookie", mac2Cookie.contains("SESS_MAC_ONE"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun stalkerClientFallsBackFromPortalPhp404ToServerLoadPhp() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/portal.php") { ex ->
            ex.sendResponseHeaders(404, 0)
            ex.responseBody.close()
        }
        server.createContext("/server/load.php") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            val body = when {
                q.contains("action=handshake") -> """{"js":{"token":"tok_load"}}"""
                q.contains("action=get_profile") -> """{"js":{"id":1}}"""
                q.contains("action=get_genres") -> """{"js":[{"id":"1","title":"Live"}]}"""
                q.contains("action=get_all_channels") || (q.contains("type=itv") && q.contains("action=get_ordered_list")) ->
                    """{"js":{"total_items":1,"max_page_items":14,"data":[{"id":"10","name":"Silver TV","cmd":"http://stream.local/silver.ts","tv_genre_id":"1"}]}}"""
                else -> """{"js":{"total_items":0,"data":[]}}"""
            }.toByteArray(Charsets.UTF_8)
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val port = server.address.port
            val stalker = StalkerClient(OkHttpClient())
            val res = stalker.syncPortal(1L, "http://127.0.0.1:$port", "00:1A:79:E9:7F:28")
            assertEquals(1, res.channels.size)
            assertEquals("Silver TV", res.channels.first().name)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun stalkerClientReportsClearDnsErrorWithoutHanging() = runBlocking {
        val failingDns = object : Dns {
            override fun lookup(hostname: String): List<java.net.InetAddress> {
                throw UnknownHostException(hostname)
            }
        }
        val stalker = StalkerClient(OkHttpClient.Builder().dns(failingDns).build())
        try {
            stalker.syncPortal(1L, "http://Silvervpn.me:80", "00:1A:79:E9:7F:28")
            fail("Expected DNS error")
        } catch (e: IllegalStateException) {
            assertTrue("Expected DNS diagnostic, got: ${e.message}", e.message.orEmpty().contains("DNS", ignoreCase = true))
        }
    }
}
