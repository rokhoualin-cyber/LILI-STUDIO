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
        val fetchResult = fetchPlaylistStrict(normalizedUrl)
        validatePlaylistBody(fetchResult.body, fetchResult.contentType, fetchResult.finalUrl)

        val parsed = M3uParser.parse(
            content = fetchResult.body,
            subscriptionId = subscriptionId,
            directStreamName = subscriptionName,
            directStreamUrl = fetchResult.finalUrl
        )

        if (parsed.channels.isEmpty() && parsed.vodItems.isEmpty()) {
            val trimmed = fetchResult.body.removePrefix("\uFEFF").trim()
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

        val taggedChannels = parsed.channels.map {
            if (it.subscriptionId == subscriptionId) it else it.copy(subscriptionId = subscriptionId)
        }
        val taggedVod = parsed.vodItems.map {
            if (it.subscriptionId == subscriptionId) it else it.copy(subscriptionId = subscriptionId)
        }
        M3uSyncResult(
            channels = taggedChannels,
            vodItems = taggedVod,
            finalUrl = fetchResult.finalUrl
        )
    }

    private data class PlaylistFetchResult(
        val body: String,
        val contentType: String,
        val finalUrl: String
    )

    private suspend fun fetchPlaylistStrict(url: String, maxAttempts: Int = 3): PlaylistFetchResult {
        var lastIo: IOException? = null
        var lastHttpCode: Int? = null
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
                        // Some providers label M3U playlists as audio/x-mpegurl.
                        // Treat MPEGURL MIME types as playlist text before applying
                        // the broad audio/* direct-media rule.
                        val isMpegUrlPlaylist = contentType.contains("mpegurl")
                        val binaryMedia = !isMpegUrlPlaylist && (
                            contentType.startsWith("video/") ||
                                contentType.startsWith("audio/") ||
                                listOf(".ts", ".mp4", ".mkv", ".avi", ".aac", ".mp3").any { path.endsWith(it) }
                            )
                        // Never read an entire movie/live segment into memory while
                        // validating a direct media URL; the player will fetch it later.
                        val bodyStr = if (binaryMedia) "" else resp.body?.string().orEmpty()
                        return PlaylistFetchResult(
                            body = bodyStr,
                            contentType = contentType,
                            finalUrl = finalUrl
                        )
                    }
                    lastHttpCode = code
                    if (code in RETRYABLE_HTTP_CODES && attempt < maxAttempts) {
                        // Retry transient server response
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
                // A slow provider may time out while sending a large playlist.
                // Retry socket read timeouts with the existing bounded attempts;
                // never retry a coroutine/OkHttp cancellation.
                if (io is InterruptedIOException && io !is SocketTimeoutException) throw io
                lastIo = io
            }
            if (attempt < maxAttempts) {
                delay(400L * attempt)
            }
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
