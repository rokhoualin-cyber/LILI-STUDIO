package com.example.qr

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.local.SubscriptionEntity
import com.example.data.model.SubscriptionDraft
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object QrCodeUtils {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** LILI STUDIO brand scheme used by encrypted share QRs. */
    const val SHARE_QR_SCHEME = "lilistudio://"
    const val MIN_SHARE_PASSPHRASE_LENGTH = 4
    private const val SHARE_QR_PREFIX = "lilistudio://subscribe?enc="
    private const val SHARE_FORMAT_VERSION = "v1"
    private const val SHARE_CIPHER = "AES/GCM/NoPadding"
    private const val SHARE_PBKDF2_ITERATIONS = 50_000
    private const val SHARE_SALT_BYTES = 16
    private const val SHARE_IV_BYTES = 12
    private const val SHARE_TAG_BITS = 128

    fun generateQrBitmap(content: String, sizePx: Int = 600): ImageBitmap? {
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (bitMatrix[x, y]) {
                        AndroidColor.parseColor("#040914")
                    } else {
                        AndroidColor.parseColor("#F8FAFC")
                    }
                }
            }
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
            bitmap.asImageBitmap()
        }.getOrNull()
    }

    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        return runCatching {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val hints = mapOf(DecodeHintType.TRY_HARDER to true)
            MultiFormatReader().decode(binaryBitmap, hints).text
        }.getOrNull()
    }

    fun decodeQrFromYuv(data: ByteArray, width: Int, height: Int): String? {
        return runCatching {
            val source = PlanarYUVLuminanceSource(
                data,
                width,
                height,
                0,
                0,
                width,
                height,
                false
            )
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val hints = mapOf(DecodeHintType.TRY_HARDER to true)
            MultiFormatReader().decode(binaryBitmap, hints).text
        }.getOrNull()
    }

    fun encodeSubscriptionPayload(sub: SubscriptionEntity): String {
        val draft = SubscriptionDraft(
            name = sub.name,
            type = sub.type.name,
            serverUrl = sub.serverUrl,
            username = sub.username,
            password = sub.password,
            macAddress = sub.macAddress,
            epgUrl = sub.epgUrl
        )
        val encodedJson = URLEncoder.encode(json.encodeToString(draft), "UTF-8")
        return "lili8k://subscribe?payload=$encodedJson"
    }

    /**
     * LILI STUDIO secure share format: `lilistudio://subscribe?enc=v1.<salt>.<iv>.<ciphertext>`.
     * The subscription (including credentials) is encrypted with AES-256-GCM using a key derived
     * from the user's transfer passphrase; the exposed QR never contains clear-text secrets.
     */
    fun encodeEncryptedSubscriptionPayload(
        sub: SubscriptionEntity,
        passphrase: String
    ): Result<String> = runCatching {
        require(passphrase.length >= MIN_SHARE_PASSPHRASE_LENGTH) {
            "Le mot de passe du QR doit contenir au moins $MIN_SHARE_PASSPHRASE_LENGTH caractères."
        }
        val draft = SubscriptionDraft(
            name = sub.name,
            type = sub.type.name,
            serverUrl = sub.serverUrl,
            username = sub.username,
            password = sub.password,
            macAddress = sub.macAddress,
            epgUrl = sub.epgUrl
        )
        val plain = json.encodeToString(draft).toByteArray(Charsets.UTF_8)
        val random = SecureRandom()
        val salt = ByteArray(SHARE_SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(SHARE_IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance(SHARE_CIPHER)
        cipher.init(Cipher.ENCRYPT_MODE, deriveShareKey(passphrase, salt), GCMParameterSpec(SHARE_TAG_BITS, iv))
        val cipherText = cipher.doFinal(plain)
        "$SHARE_QR_PREFIX${SHARE_FORMAT_VERSION}.${toHex(salt)}.${toHex(iv)}.${toHex(cipherText)}"
    }

    /** True when [raw] is an encrypted LILI STUDIO share payload that needs a passphrase. */
    fun isEncryptedSharePayload(raw: String): Boolean {
        val text = raw.trim()
        return text.startsWith(SHARE_QR_SCHEME, ignoreCase = true) &&
            text.contains("enc=", ignoreCase = true)
    }

    /**
     * Decrypts a LILI STUDIO secure share QR. Returns null when the QR is damaged, uses another
     * format, or the passphrase is wrong (GCM authentication failure) — never throws.
     */
    fun decodeEncryptedSubscriptionPayload(raw: String, passphrase: String): SubscriptionDraft? {
        val text = raw.trim()
        if (!text.startsWith(SHARE_QR_SCHEME, ignoreCase = true)) return null
        if (passphrase.isBlank()) return null
        return runCatching {
            val uri = URI(text)
            val enc = parseQueryParams(uri.rawQuery.orEmpty())["enc"] ?: return null
            val parts = enc.split(".")
            require(parts.size == 4 && parts[0] == SHARE_FORMAT_VERSION)
            val salt = fromHex(parts[1])
            val iv = fromHex(parts[2])
            val cipherText = fromHex(parts[3])
            require(salt.size == SHARE_SALT_BYTES && iv.size == SHARE_IV_BYTES && cipherText.isNotEmpty())
            val cipher = Cipher.getInstance(SHARE_CIPHER)
            cipher.init(Cipher.DECRYPT_MODE, deriveShareKey(passphrase, salt), GCMParameterSpec(SHARE_TAG_BITS, iv))
            val plain = cipher.doFinal(cipherText)
            json.decodeFromString<SubscriptionDraft>(String(plain, Charsets.UTF_8))
        }.getOrNull()
    }

    private fun deriveShareKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, SHARE_PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    private fun toHex(bytes: ByteArray): String {
        val out = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            out.append("0123456789abcdef"[v ushr 4]).append("0123456789abcdef"[v and 0x0F])
        }
        return out.toString()
    }

    private fun fromHex(hex: String): ByteArray {
        require(hex.length % 2 == 0)
        return ByteArray(hex.length / 2) { i ->
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            require(hi >= 0 && lo >= 0)
            ((hi shl 4) or lo).toByte()
        }
    }

    fun parseSubscriptionPayload(raw: String): SubscriptionDraft? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        // 1. JSON format
        if (text.startsWith("{")) {
            runCatching { return json.decodeFromString<SubscriptionDraft>(text) }
        }

        // 2. Deep-link lili8k://subscribe?... (legacy) or lilistudio://subscribe?... (LILI STUDIO)
        if (text.startsWith("lili8k://", ignoreCase = true) || text.startsWith(SHARE_QR_SCHEME, ignoreCase = true)) {
            val uri = runCatching { URI(text) }.getOrNull() ?: return null
            val params = parseQueryParams(uri.rawQuery.orEmpty())
            val payload = params["payload"]
            if (!payload.isNullOrBlank()) {
                runCatching { return json.decodeFromString<SubscriptionDraft>(payload) }
            }
            val server = params["server"] ?: params["url"] ?: ""
            if (server.isNotBlank()) {
                return SubscriptionDraft(
                    name = params["name"] ?: "Abonnement QR",
                    type = params["type"] ?: "XTREAM",
                    serverUrl = server,
                    username = params["user"].orEmpty(),
                    password = params["pass"].orEmpty(),
                    macAddress = params["mac"].orEmpty()
                )
            }
        }

        // 2b. Universal detection: any pasted link or provider message
        // (Xtream get.php/player_api.php/panel_api.php/stream URLs, xtream://, M3U/M3U8,
        // Stalker portal + MAC, scheme-less host, labelled credentials, JSON/deep links).
        UniversalSubscriptionParser.parse(text)?.let { parsed ->
            if (parsed.type != "unknown") {
                val playlist = parsed.type == "m3u" || parsed.type == "m3u8"
                val server = if (playlist) parsed.playlistUrl.ifBlank { parsed.server } else parsed.server
                if (server.isNotBlank()) {
                    val fallbackName = runCatching {
                        URI(if (server.startsWith("http", true)) server else "http://" + server).host
                    }.getOrNull().orEmpty()
                    return SubscriptionDraft(
                        name = parsed.name.ifBlank { fallbackName.ifBlank { "Abonnement QR" } },
                        type = when (parsed.type) {
                            "xtream" -> "XTREAM"
                            "stalker" -> "STALKER"
                            "m3u8" -> "M3U8"
                            else -> "M3U"
                        },
                        serverUrl = server,
                        username = parsed.username,
                        password = parsed.password,
                        macAddress = parsed.mac
                    )
                }
            }
        }

        // 3. Direct HTTP/HTTPS URL (M3U / M3U8 or Xtream get.php / player_api.php / xmltv.php URL)
        if (text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true)) {
            val uri = runCatching { URI(text) }.getOrNull() ?: return null
            val xtreamCreds = com.example.data.iptv.XtreamClient.extractCredentialsFromUrl(text)
            if (xtreamCreds != null) {
                return SubscriptionDraft(
                    name = uri.host ?: "Xtream QR",
                    type = "XTREAM",
                    serverUrl = xtreamCreds.baseUrl,
                    username = xtreamCreds.username,
                    password = xtreamCreds.password
                )
            }
            val type = if (text.contains(".m3u8", ignoreCase = true)) "M3U8" else "M3U"
            return SubscriptionDraft(
                name = uri.host ?: "Playlist QR",
                type = type,
                serverUrl = text
            )
        }

        return null
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        return rawQuery.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null else {
                val key = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                key to value
            }
        }.toMap()
    }
}
