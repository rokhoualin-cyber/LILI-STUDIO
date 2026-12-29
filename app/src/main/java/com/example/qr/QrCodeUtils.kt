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

object QrCodeUtils {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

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

    fun parseSubscriptionPayload(raw: String): SubscriptionDraft? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        // 1. JSON format
        if (text.startsWith("{")) {
            runCatching { return json.decodeFromString<SubscriptionDraft>(text) }
        }

        // 2. Deep-link lili8k://subscribe?...
        if (text.startsWith("lili8k://", ignoreCase = true)) {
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
