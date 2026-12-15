package com.example.data.iptv

import com.example.data.local.ChannelEntity
import com.example.data.local.VodItemEntity
import com.example.data.model.ChannelSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.Locale

data class M3uSyncResult(
    val channels: List<ChannelEntity>,
    val vodItems: List<VodItemEntity>,
    val finalUrl: String
)

class M3uClient(private val httpClient: OkHttpClient) {

    companion object {
        private val RETRYABLE_HTTP_CODES = setOf(408, 429, 502, 503, 504)
        private val DIRECT_MEDIA_EXTENSIONS = listOf(".m3u8", ".ts", ".mp4", ".mkv", ".mpd", ".aac", ".mp3")
    }

    suspend fun fetchAndParse(
        subscriptionId: Long,
        rawUrl: String,
        subscriptionName: String
    ): M3uSyncResult = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeUrl(rawUrl)
        val fetchResult = fetchPlaylistStrict(
            url = normalizedUrl,
            subscriptionId = subscriptionId,
            subscriptionName = subscriptionName
        )
        val parsed = fetchResult.parsed

        if (parsed.channels.isEmpty() && parsed.vodItems.isEmpty()) {
            val trimmed = fetchResult.prefix.removePrefix("\uFEFF").trim()
            val hasM3uTags = trimmed.contains("#EXTM3U", ignoreCase = true) ||
                trimmed.contains("#EXTINF", ignoreCase = true)
            if (hasM3uTags) {
                error("La playlist M3U ne contient aucune chaîne ni vidéo valide.")
            }
            if (!looksLikePlayableStreamEndpoint(fetchResult.finalUrl, fetchResult.contentType, trimmed)) {
                error("Le lien fourni n'est ni une playlist M3U/M3U8 valide ni un flux vidéo exploitable.")
            }
            val directChannel = ChannelEntity(
                subscriptionId = subscriptionId,
                externalId = "direct_$subscriptionId",
                name = subscriptionName.ifBlank { "Flux Direct M3U8" },
                category = "Flux Direct",
                section = ChannelSection.LIVE,
                streamUrl = fetchResult.finalUrl,
                qualityBadge = M3uParser.detectQuality(subscriptionName, fetchResult.finalUrl),
                channelNumber = 1
            )
            return@withContext M3uSyncResult(
                channels = listOf(directChannel),
                vodItems = emptyList(),
                finalUrl = fetchResult.finalUrl
            )
        }

        M3uSyncResult(
            channels = parsed.channels,
            vodItems = parsed.vodItems,
            finalUrl = fetchResult.finalUrl
        )
    }

    private data class PlaylistFetchResult(
        val parsed: M3uParseResult,
        val prefix: String,
        val contentType: String,
        val finalUrl: String
    )

    /**
     * Parse directly from OkHttp's response stream. Only a short prefix is buffered
     * for response validation/HLS detection; the complete playlist is never copied
     * into a single String. Parsed entities remain in memory until Room persistence.
     */
    private suspend fun fetchPlaylistStrict(
        url: String,
        subscriptionId: Long,
        subscriptionName: String,
        maxAttempts: Int = 3
    ): PlaylistFetchResult {
        var lastIo: IOException? = null
        var lastHttpCode: Int? = null
        var retryAfterMillis: Long? = null
        for (attempt in 1..maxAttempts) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "LILI-STUDIO-Player/1.0 (Android)")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val code = resp.code
                    if (resp.isSuccessful) {
                        val contentType = resp.header("Content-Type").orEmpty().lowercase(Locale.ROOT)
                        val finalUrl = resp.request.url.toString()
                        val path = resp.request.url.encodedPath.lowercase(Locale.ROOT)
                        val isMpegUrlPlaylist = contentType.contains("mpegurl")
                        val binaryMedia = !isMpegUrlPlaylist && (
                            contentType.startsWith("video/") ||
                                contentType.startsWith("audio/") ||
                                listOf(".ts", ".mp4", ".mkv", ".avi", ".aac", ".mp3").any { path.endsWith(it) }
                            )
                        val reader = if (binaryMedia) null else resp.body?.charStream()?.buffered()
                        val prefixLines = mutableListOf<String>()
                        if (reader != null) {
                            repeat(32) {
                                val line = reader.readLine() ?: return@repeat
                                prefixLines += line
                            }
                        }
                        val prefix = prefixLines.joinToString("\n")
                        validatePlaylistBody(prefix, contentType, finalUrl)
                        val hls = prefixLines.any {
                            it.contains("#EXT-X-TARGETDURATION") ||
                                it.contains("#EXT-X-STREAM-INF") ||
                                it.contains("#EXT-X-MEDIA-SEQUENCE")
                        }
                        val lines: Sequence<String> = if (reader == null) {
                            emptySequence()
                        } else {
                            prefixLines.asSequence() + reader.lineSequence()
                        }
                        val parsed = M3uParser.parseLines(
                            lines = lines,
                            subscriptionId = subscriptionId,
                            directStreamName = subscriptionName,
                            directStreamUrl = finalUrl,
                            isHlsPlaylist = hls
                        )
                        return PlaylistFetchResult(
                            parsed = parsed,
                            prefix = prefix,
                            contentType = contentType,
                            finalUrl = finalUrl
                        )
                    }
                    lastHttpCode = code
                    retryAfterMillis = responseRetryDelayMillis(resp.header("Retry-After"))
                    if (code in RETRYABLE_HTTP_CODES && attempt < maxAttempts) {
                        // Retry transient server response.
                    } else {
                        val message = when (code) {
                            401, 403 -> "Accès refusé à la playlist M3U/M3U8 (HTTP $code)."
                            404 -> "Playlist M3U/M3U8 introuvable (HTTP 404)."
                            else -> "Erreur HTTP $code lors du chargement de la playlist M3U/M3U8."
                        }
                        error(message)
                    }
                }
            } catch (io: IOException) {
                if (io is InterruptedIOException && io !is SocketTimeoutException) throw io
                lastIo = io
            }
            if (attempt < maxAttempts) delay(retryAfterMillis ?: (400L * attempt))
        }
        if (lastHttpCode != null) {
            error("Erreur HTTP $lastHttpCode lors du chargement de la playlist M3U/M3U8.")
        }
        throw IllegalStateException(
            "Impossible de charger la playlist M3U/M3U8 : ${lastIo?.message ?: "délai d'attente dépassé"}",
            lastIo
        )
    }

    private fun validatePlaylistBody(body: String, contentType: String, finalUrl: String) {
        val cleaned = body.removePrefix("\uFEFF").trim()
        val lower = cleaned.lowercase(Locale.ROOT)
        if (cleaned.isEmpty() && !looksLikePlayableStreamEndpoint(finalUrl, contentType, cleaned)) {
            error("Réponse vide reçue du serveur M3U/M3U8.")
        }
        if (lower.startsWith("<!doctype") || lower.startsWith("<html") || contentType.contains("text/html")) {
            error("Le serveur a renvoyé une page HTML d'erreur au lieu d'une playlist M3U/M3U8.")
        }
        if ((lower.startsWith("{") || lower.startsWith("[")) && contentType.contains("json")) {
            error("Le serveur a renvoyé une erreur JSON au lieu d'une playlist M3U/M3U8.")
        }
    }

    private fun looksLikePlayableStreamEndpoint(finalUrl: String, contentType: String, body: String): Boolean {
        if (contentType.contains("mpegurl") ||
            contentType.contains("video/") ||
            contentType.contains("audio/") ||
            contentType.contains("application/octet-stream")
        ) {
            return true
        }
        val cleanUrl = finalUrl.lowercase(Locale.ROOT).substringBefore('?').substringBefore('#')
        if (DIRECT_MEDIA_EXTENSIONS.any { cleanUrl.endsWith(it) }) {
            return !body.startsWith("{") && !body.startsWith("<")
        }
        return false
    }

    private fun responseRetryDelayMillis(header: String?): Long? =
        header?.trim()?.toLongOrNull()?.let { seconds -> (seconds * 1_000L).coerceIn(1_000L, 120_000L) }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }
}
