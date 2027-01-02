package com.example

import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionType
import com.example.qr.QrCodeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * LILI STUDIO QR security contract:
 *  - exposed share QRs never contain credentials or server URLs in clear text;
 *  - payloads are protected with a passphrase-derived AES-GCM key;
 *  - damaged QRs / wrong passphrases fail closed (null) without throwing.
 */
class LiliStudioQrSecurityTest {

    private fun sampleSub(id: Long = 1L) = SubscriptionEntity(
        id = id,
        name = "Salon Étoile +8K 100%",
        type = SubscriptionType.XTREAM,
        serverUrl = "http://vip.studio.example:8080/get.php?username=alice&password=s3cr3t%2B",
        username = "alice+é",
        password = "p@ss w0rd & = % + مرحبا",
        macAddress = "00:1A:79:AA:BB:CC"
    )

    @Test
    fun encryptedQrRoundtripPreservesUnicodeAndSpecialCharacters() {
        val sub = sampleSub()
        val encoded = QrCodeUtils.encodeEncryptedSubscriptionPayload(sub, "motdepasse-123").getOrThrow()
        assertTrue(encoded.startsWith("lilistudio://subscribe?enc=v1."))
        assertTrue(QrCodeUtils.isEncryptedSharePayload(encoded))

        val decoded = QrCodeUtils.decodeEncryptedSubscriptionPayload(encoded, "motdepasse-123")
        assertNotNull(decoded)
        assertEquals(sub.name, decoded?.name)
        assertEquals(SubscriptionType.XTREAM, decoded?.resolvedType())
        assertEquals(sub.serverUrl, decoded?.serverUrl)
        assertEquals(sub.username, decoded?.username)
        assertEquals(sub.password, decoded?.password)
        assertEquals(sub.macAddress, decoded?.macAddress)
    }

    @Test
    fun encryptedQrNeverExposesSecretsInClearText() {
        val sub = sampleSub()
        val encoded = QrCodeUtils.encodeEncryptedSubscriptionPayload(sub, "motdepasse-123").getOrThrow()
        val opaque = encoded.substringAfter("enc=")
        assertFalse(opaque.contains("alice"))
        assertFalse(opaque.contains("p@ss"))
        assertFalse(opaque.contains("s3cr3t"))
        assertFalse(opaque.contains("studio.example"))
        assertFalse(opaque.contains("get.php"))
    }

    @Test
    fun eachEncryptionUsesFreshSaltAndIv() {
        val sub = sampleSub()
        val first = QrCodeUtils.encodeEncryptedSubscriptionPayload(sub, "motdepasse-123").getOrThrow()
        val second = QrCodeUtils.encodeEncryptedSubscriptionPayload(sub, "motdepasse-123").getOrThrow()
        assertNotEquals(first, second)
        assertNotNull(QrCodeUtils.decodeEncryptedSubscriptionPayload(first, "motdepasse-123"))
        assertNotNull(QrCodeUtils.decodeEncryptedSubscriptionPayload(second, "motdepasse-123"))
    }

    @Test
    fun wrongPassphraseFailsClosed() {
        val encoded = QrCodeUtils.encodeEncryptedSubscriptionPayload(sampleSub(), "bon-mot-de-passe").getOrThrow()
        assertNull(QrCodeUtils.decodeEncryptedSubscriptionPayload(encoded, "mauvais-mot"))
        assertNull(QrCodeUtils.decodeEncryptedSubscriptionPayload(encoded, ""))
    }

    @Test
    fun tamperedOrTruncatedQrIsRejected() {
        val encoded = QrCodeUtils.encodeEncryptedSubscriptionPayload(sampleSub(), "motdepasse-123").getOrThrow()
        val tampered = encoded.dropLast(2) + if (encoded.last() == 'a') "b" else "a"
        assertNull(QrCodeUtils.decodeEncryptedSubscriptionPayload(tampered, "motdepasse-123"))
        assertNull(QrCodeUtils.decodeEncryptedSubscriptionPayload("lilistudio://subscribe?enc=v1.zz", "motdepasse-123"))
        assertNull(QrCodeUtils.decodeEncryptedSubscriptionPayload("lilistudio://subscribe?enc=v1.zz.zz.zz", "motdepasse-123"))
        assertNull(QrCodeUtils.decodeEncryptedSubscriptionPayload("pas-un-qr", "motdepasse-123"))
    }

    @Test
    fun shortPassphraseIsRefused() {
        assertTrue(QrCodeUtils.encodeEncryptedSubscriptionPayload(sampleSub(), "abc").isFailure)
        assertTrue(QrCodeUtils.encodeEncryptedSubscriptionPayload(sampleSub(), "abcd").isSuccess)
    }

    @Test
    fun legacyLili8kShareLinkStillParsesForBackwardCompatibility() {
        val legacy = QrCodeUtils.encodeSubscriptionPayload(sampleSub())
        assertTrue(legacy.startsWith("lili8k://subscribe?payload="))
        assertFalse(QrCodeUtils.isEncryptedSharePayload(legacy))
        val decoded = QrCodeUtils.parseSubscriptionPayload(legacy)
        assertNotNull(decoded)
        assertEquals("alice+é", decoded?.username)
        assertEquals("p@ss w0rd & = % + مرحبا", decoded?.password)
    }
}
