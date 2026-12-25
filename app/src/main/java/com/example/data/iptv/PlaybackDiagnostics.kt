package com.example.data.iptv

import java.net.URLDecoder
import java.util.Locale

data class ParsedStreamUrl(
    val cleanUrl: String,
    val headers: Map<String, String>
)

data class PlaybackErrorAnalysis(
    val message: String,
    val shouldRetry: Boolean,
    val shouldTryFallback: Boolean,
    val shouldTryHlsMime: Boolean = false,
    val shouldTryAlternateUserAgent: Boolean = false
)

enum class InferredStreamFormat {
    HLS,
    DASH,
    MP4,
    RTSP,
    TS,
    UNKNOWN
}

/**
 * Pure Kotlin helpers for IPTV stream URL/header parsing, MIME detection,
 * HTTP-code-aware retry policy, and human-readable French playback diagnostics.
 */
object PlaybackDiagnostics {

    const val HTTP_PROVIDER_BLOCKED_884 = 884

    val RETRYABLE_HTTP_CODES = setOf(408, 429, 500, 502, 503, 504)
    val PERMANENT_HTTP_CODES = setOf(401, 403, 404, 410, 451, HTTP_PROVIDER_BLOCKED_884)
    val USER_AGENT_FALLBACK_HTTP_CODES = setOf(403, HTTP_PROVIDER_BLOCKED_884)

    /**
     * Standard IPTV player User-Agents tried automatically when a provider blocks
     * the default LILI8K User-Agent with HTTP 884 or 403.
     */
    val COMPATIBLE_USER_AGENTS = listOf(
        "IPTVSmartersPlayer",
        "VLC/3.0.20 LibVLC/3.0.20",
        "Lavf/58.76.100"
    )

    fun buildUserAgentCandidates(preferred: String): List<String> {
        val primary = preferred.trim().ifBlank { "LILI8K-Player/1.0 (Android)" }
        return buildList {
            add(primary)
            COMPATIBLE_USER_AGENTS.forEach { ua ->
                if (none { it.equals(ua, ignoreCase = true) }) {
                    add(ua)
                }
            }
        }
    }

    fun parseStreamUrlAndHeaders(rawUrl: String): ParsedStreamUrl {
        val trimmed = rawUrl.trim()
        val pipeIdx = trimmed.indexOf('|')
        if (pipeIdx < 0) return ParsedStreamUrl(trimmed, emptyMap())

        val base = trimmed.substring(0, pipeIdx).trim()
        val headerPart = trimmed.substring(pipeIdx + 1)
        val normalized = linkedMapOf<String, String>()

        headerPart.split('&').forEach { pair ->
            val eq = pair.indexOf('=')
            if (eq > 0) {
                val rawKey = decodeSafe(pair.substring(0, eq).trim())
                val rawVal = decodeSafe(pair.substring(eq + 1).trim())
                if (rawKey.isNotEmpty() && rawVal.isNotEmpty()) {
                    val canonicalKey = canonicalHeaderName(rawKey)
                    normalized[canonicalKey] = rawVal
                }
            }
        }
        return ParsedStreamUrl(base, normalized)
    }

    fun canonicalHeaderName(rawKey: String): String {
        return when (rawKey.trim().lowercase(Locale.ROOT)) {
            "user-agent", "http-user-agent", "ua" -> "User-Agent"
            "referer", "referrer", "http-referer", "http-referrer" -> "Referer"
            "origin", "http-origin" -> "Origin"
            "cookie", "cookies", "http-cookie" -> "Cookie"
            "authorization", "auth" -> "Authorization"
            "accept" -> "Accept"
            else -> rawKey.trim()
        }
    }

    private fun decodeSafe(value: String): String {
        if (!value.contains('%')) return value
        return runCatching {
            URLDecoder.decode(value.replace("+", "%2B"), "UTF-8")
        }.getOrDefault(value)
    }

    fun inferFormat(url: String): InferredStreamFormat {
        val clean = url.trim().lowercase(Locale.ROOT)
        if (clean.startsWith("rtsp://") || clean.startsWith("rtsps://")) {
            return InferredStreamFormat.RTSP
        }
        val path = clean.substringBefore('?').substringBefore('#')
        return when {
            path.endsWith(".m3u8") || path.endsWith(".m3u") || clean.contains("output=hls") || clean.contains("type=m3u8") ->
                InferredStreamFormat.HLS
            path.endsWith(".mpd") ->
                InferredStreamFormat.DASH
            path.endsWith(".mp4") || path.endsWith(".m4v") || path.endsWith(".mov") ->
                InferredStreamFormat.MP4
            path.endsWith(".ts") || clean.contains("output=ts") || clean.contains("type=ts") ->
                InferredStreamFormat.TS
            else ->
                InferredStreamFormat.UNKNOWN
        }
    }

    fun analyzeHttpError(
        httpCode: Int,
        errorCodeName: String = "",
        detail: String? = null
    ): PlaybackErrorAnalysis {
        val message = when (httpCode) {
            401 -> "Authentification refusée par le serveur IPTV (HTTP 401). Vérifiez vos identifiants ou l'abonnement."
            403 -> "Accès interdit au flux vidéo (HTTP 403). Le serveur, le jeton ou un pare-feu WAF bloque la lecture."
            404 -> "Flux introuvable sur le serveur (HTTP 404). La chaîne ou le film a peut-être été déplacé."
            410 -> "Flux expiré ou supprimé du serveur (HTTP 410)."
            429 -> "Trop de connexions ou de requêtes simultanées (HTTP 429). Patientez quelques secondes."
            500 -> "Erreur interne du serveur IPTV (HTTP 500). Réessayez ultérieurement."
            502 -> "Passerelle serveur indisponible (HTTP 502)."
            503 -> "Serveur IPTV temporairement saturé ou en maintenance (HTTP 503)."
            504 -> "Délai d'attente de la passerelle serveur dépassé (HTTP 504)."
            HTTP_PROVIDER_BLOCKED_884 -> "Blocage fournisseur (HTTP 884) : le serveur refuse le téléchargement direct M3U/get.php ou ce User-Agent. Utilisez l'API Xtream Codes ou changez de User-Agent."
            else -> {
                val suffix = detail?.takeIf { it.isNotBlank() }?.let { " : $it" }.orEmpty()
                if (errorCodeName.isNotBlank()) {
                    "Erreur de lecture HTTP $httpCode ($errorCodeName)$suffix"
                } else {
                    "Erreur de lecture HTTP $httpCode$suffix"
                }
            }
        }
        val shouldRetry = httpCode in RETRYABLE_HTTP_CODES
        val shouldTryAlternateUa = httpCode in USER_AGENT_FALLBACK_HTTP_CODES
        val shouldTryFallback = httpCode in PERMANENT_HTTP_CODES || httpCode in RETRYABLE_HTTP_CODES || httpCode >= 400
        return PlaybackErrorAnalysis(
            message = message,
            shouldRetry = shouldRetry,
            shouldTryFallback = shouldTryFallback,
            shouldTryAlternateUserAgent = shouldTryAlternateUa
        )
    }

    fun analyzePlaybackFailure(
        httpCode: Int?,
        errorCodeName: String,
        causeMessage: String?,
        isUnrecognizedOrMalformed: Boolean,
        isExtensionlessLive: Boolean,
        alreadyForcedHls: Boolean,
        isNetworkIoError: Boolean
    ): PlaybackErrorAnalysis {
        if (httpCode != null) {
            return analyzeHttpError(httpCode, errorCodeName, causeMessage)
        }
        if (isUnrecognizedOrMalformed) {
            val shouldForceHls = isExtensionlessLive && !alreadyForcedHls
            val msg = if (shouldForceHls) {
                "Format de flux non reconnu — tentative en mode HLS..."
            } else {
                "Format de flux corrompu ou non pris en charge ($errorCodeName). Vérifiez le lien ou le fournisseur."
            }
            return PlaybackErrorAnalysis(
                message = msg,
                shouldRetry = false,
                shouldTryFallback = !shouldForceHls,
                shouldTryHlsMime = shouldForceHls
            )
        }
        if (isNetworkIoError) {
            val suffix = causeMessage?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            return PlaybackErrorAnalysis(
                message = "Connexion au flux interrompue$suffix. Vérifiez votre réseau et réessayez.",
                shouldRetry = true,
                shouldTryFallback = true
            )
        }
        val suffix = causeMessage?.takeIf { it.isNotBlank() }?.let { " : $it" }.orEmpty()
        return PlaybackErrorAnalysis(
            message = "Impossible de lire ce flux ($errorCodeName)$suffix",
            shouldRetry = true,
            shouldTryFallback = true
        )
    }
}
