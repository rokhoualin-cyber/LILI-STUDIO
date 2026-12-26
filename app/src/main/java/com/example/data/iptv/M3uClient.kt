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

class M3uHttpException(val httpCode: Int, message: String) : IllegalStateException(message)

class M3uClient(
    private val httpClient: OkHttpClient,
    private val userAgentProvider: () -> String = { "LILI8K-Player/1.0 (Android)" }
) {

    companion object {
        private const val MAX_TRANSIENT_ATTEMPTS = 3
        private const val MAX_RETRY_AFTER_MS = 15_000L
        private val RETRYABLE_HTTP_CODES = setOf(408, 429, 502, 503, 504)
        private val DIRECT_MEDIA_EXTENSIONS = listOf(".m3u8", ".ts", ".mp4", ".mkv", ".mpd", ".aac", ".mp3")
    }

    suspend fun fetchAndParse(
        subscriptionId: Long,
        rawUrl: String,
        subscriptionName: String,
        preferredUserAgent: String? = null
    ): M3uSyncResult = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeUrl(rawUrl)
        val uaCandidates = PlaybackDiagnostics.buildUserAgentCandidates(
            preferredUserAgent?.takeIf { it.isNotBlank() } ?: userAgentProvider()
        )
        val fetchResult = fetchPlaylistStrict(
            url = normalizedUrl,
            subscriptionId = subscriptionId,
            subscriptionName = subscriptionName,
            userAgentCandidates = uaCandidates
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
     * into a single String. Retries are strictly bounded; HTTP 884/403 rotate through
     * compatible IPTV User-Agents before failing with a typed M3uHttpException.
     */
    private suspend fun fetchPlaylistStrict(
        url: String,
        subscriptionId: Long,
        subscriptionName: String,
        userAgentCandidates: List<String>
    ): PlaylistFetchResult {
        var lastIo: IOException? = null
        var lastHttpCode: Int? = null
        var uaIndex = 0
        var transientAttempts = 0

        while (true) {
            kotlinx.coroutines.currentCoroutineContext().let { ctx ->
                if (ctx[kotlinx.coroutines.Job]?.isCancelled == true) {
                    throw kotlinx.coroutines.CancellationException("M3U fetch cancelled")
                }
            }
            var retryAfterMillis: Long? = null
            var switchingUserAgent = false
            val currentUa = userAgentCandidates[uaIndex]
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", currentUa)
                    .header("Accept", "*/*")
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
                    when {
                        code in PlaybackDiagnostics.USER_AGENT_FALLBACK_HTTP_CODES && uaIndex < userAgentCandidates.lastIndex -> {
                            uaIndex++
                            switchingUserAgent = true
                        }
                        code in RETRYABLE_HTTP_CODES && transientAttempts < MAX_TRANSIENT_ATTEMPTS - 1 -> {
                            transientAttempts++
                        }
                        else -> throw M3uHttpException(code, formatHttpErrorMessage(code))
                    }
                }
            } catch (httpEx: M3uHttpException) {
                throw httpEx
            } catch (io: IOException) {
                if (io is InterruptedIOException && io !is SocketTimeoutException) throw io
                lastIo = io
                if (transientAttempts >= MAX_TRANSIENT_ATTEMPTS - 1) break
                transientAttempts++
            }
            val delayMs = if (switchingUserAgent) {
                200L
            } else {
                retryAfterMillis ?: (450L * transientAttempts).coerceAtMost(MAX_RETRY_AFTER_MS)
            }
            delay(delayMs)
        }
        if (lastHttpCode != null) {
            throw M3uHttpException(lastHttpCode, formatHttpErrorMessage(lastHttpCode))
        }
        throw IllegalStateException(
            "Impossible de charger la playlist M3U/M3U8 : ${lastIo?.message ?: "délai d'attente dépassé"}",
            lastIo
        )
    }

    private fun formatHttpErrorMessage(code: Int): String = when (code) {
        401 -> "Authentification refusée pour la playlist M3U/M3U8 (HTTP 401)."
        403 -> "Accès refusé à la playlist M3U/M3U8 ou blocage WAF (HTTP 403)."
        404 -> "Playlist M3U/M3U8 introuvable (HTTP 404)."
        429 -> "Trop de requêtes vers le serveur M3U/M3U8 (HTTP 429)."
        500 -> "Erreur interne du serveur M3U/M3U8 (HTTP 500)."
        503 -> "Serveur M3U/M3U8 temporairement indisponible (HTTP 503)."
        PlaybackDiagnostics.HTTP_PROVIDER_BLOCKED_884 ->
            "Le fournisseur bloque le téléchargement direct M3U/get.php ou le User-Agent (HTTP 884). Connectez-vous via Xtream Codes API."
        else -> "Erreur HTTP $code lors du chargement de la playlist M3U/M3U8."
    }

    private fun validatePlaylistBody(body: String, contentType: String, finalUrl: String) {
        val cleaned = body.removePrefix("\uFEFF").trim()
        val lower = cleaned.lowercase(Locale.ROOT)
        if (cleaned.isEmpty() && !looksLikePlayableStreamEndpoint(finalUrl, contentType, cleaned)) {
            error("Réponse vide reçue du serveur M3U/M3U8.")
        }
        XtreamClient.detectWafOrHtmlDiagnostic(cleaned)?.let { error(it) }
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
