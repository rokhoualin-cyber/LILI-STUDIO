package com.example.data.iptv

import com.example.data.local.ChannelEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.VodItemEntity
import com.example.data.model.ChannelSection
import com.example.data.model.VodType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class XtreamAccountSummary(
    val status: String,
    val expirationDate: String,
    val maxConnections: Int
)

data class XtreamAuthResult(
    val resolvedBaseUrl: String,
    val account: XtreamAccountSummary,
    val preferredLiveExtension: String = "m3u8"
)

data class XtreamSyncResult(
    val account: XtreamAccountSummary,
    val channels: List<ChannelEntity>,
    val vodItems: List<VodItemEntity>
)

data class XtreamAccountDecision(
    val accepted: Boolean,
    val statusLabel: String,
    val expirationLabel: String,
    val maxConnections: Int,
    val rejectionReason: String? = null
)

data class XtreamUrlCredentials(
    val baseUrl: String,
    val username: String,
    val password: String
)

class XtreamClient(
    private val httpClient: OkHttpClient,
    private val userAgentProvider: () -> String = { "LILI8K-Player/1.0 (Android)" }
) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val sportKeywords = listOf("sport", "foot", "bein", "rmc sport", "eurosport", "dazn", "formula")
    private val sportWordRegex = Regex("""(?i)\b(f1|nba|ufc)\b""")
    private val adultKeywords = listOf("adult", "xxx", "18+", "+18", "erotic", "érotique")

    companion object {
        private const val MAX_TRANSIENT_ATTEMPTS = 3
        private const val MAX_RETRY_AFTER_MS = 15_000L
        private val RETRYABLE_HTTP_CODES = setOf(408, 429, 502, 503, 504)
        private val INVALID_STATUS_VALUES = setOf("banned", "disabled", "suspended", "blocked", "invalid", "unauthorized")
        private val MISSING_EXPIRY_TOKENS = setOf("", "null", "0", "-1", "unlimited", "never", "none", "n/a", "na", "false")
        private val WAF_MARKERS = listOf(
            "cf-browser-verification",
            "cf-challenge",
            "cloudflare",
            "just a moment...",
            "attention required",
            "ddos-guard",
            "captcha"
        )

        fun detectWafOrHtmlDiagnostic(body: String, httpCode: Int = 200): String? {
            val sample = body.take(2048).lowercase(Locale.ROOT)
            val isHtml = sample.contains("<!doctype") || sample.contains("<html")
            if (WAF_MARKERS.any { sample.contains(it) }) {
                return "Protection WAF/Cloudflare détectée (HTTP $httpCode). Vérifiez votre réseau, VPN ou User-Agent."
            }
            if (isHtml) {
                return "Le serveur a renvoyé une page HTML au lieu de données JSON IPTV (HTTP $httpCode)."
            }
            return null
        }

        /**
         * Extracts Xtream Codes credentials (baseUrl, username, password) from a direct
         * get.php, player_api.php, or xmltv.php playlist URL.
         */
        fun extractCredentialsFromUrl(rawUrl: String): XtreamUrlCredentials? {
            val trimmed = rawUrl.trim()
            if (!trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) return null
            val httpUrl = trimmed.toHttpUrlOrNull() ?: return null
            val path = httpUrl.encodedPath.trimEnd('/')
            val matchedSuffix = listOf("/get.php", "/player_api.php", "/xmltv.php")
                .firstOrNull { path.endsWith(it, ignoreCase = true) }
                ?: return null
            val username = httpUrl.queryParameter("username")?.trim().orEmpty()
            val password = httpUrl.queryParameter("password")?.trim().orEmpty()
            if (username.isEmpty() || password.isEmpty()) return null
            val basePath = path.substring(0, path.length - matchedSuffix.length).trimEnd('/')
            val portPart = if ((httpUrl.scheme == "http" && httpUrl.port == 80) ||
                (httpUrl.scheme == "https" && httpUrl.port == 443)
            ) {
                ""
            } else {
                ":${httpUrl.port}"
            }
            val baseUrl = "${httpUrl.scheme}://${httpUrl.host}$portPart$basePath".trimEnd('/')
            return XtreamUrlCredentials(baseUrl = baseUrl, username = username, password = password)
        }

        /**
         * Subscription acceptance rule:
         * - Accept even if expiration date is absent, null, 0, or unparseable.
         * - Missing/unverifiable expiration date is NEVER treated as expired.
         * - Reject for expiration ONLY when a concrete expiration timestamp is parsed AND confirmed < nowEpochSeconds.
         */
        fun evaluateAccount(
            authFlag: String?,
            rawStatus: String?,
            rawExpDate: String?,
            rawMaxConnections: String?,
            nowEpochSeconds: Long = System.currentTimeMillis() / 1000L
        ): XtreamAccountDecision {
            val maxConn = rawMaxConnections?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val parsedExpEpochSec = parseExpirationEpochSeconds(rawExpDate)

            if (parsedExpEpochSec != null && parsedExpEpochSec < nowEpochSeconds) {
                val formatted = formatEpochSeconds(parsedExpEpochSec)
                return XtreamAccountDecision(
                    accepted = false,
                    statusLabel = "Expiré",
                    expirationLabel = formatted,
                    maxConnections = maxConn,
                    rejectionReason = "Abonnement expiré le $formatted."
                )
            }

            val normalizedStatus = rawStatus?.trim().orEmpty()
            val lowerStatus = normalizedStatus.lowercase(Locale.ROOT)
            // An explicit auth=0 response is a server-side rejection, even when
            // the provider also sends a future expiry date or a misleading status label.
            val isExplicitAuthReject = authFlag?.trim() == "0" ||
                lowerStatus in INVALID_STATUS_VALUES
            if (isExplicitAuthReject) {
                return XtreamAccountDecision(
                    accepted = false,
                    statusLabel = if (normalizedStatus.isNotBlank()) normalizedStatus.replaceFirstChar { it.uppercase() } else "Refusé",
                    expirationLabel = parsedExpEpochSec?.let { formatEpochSeconds(it) } ?: "Non vérifiée",
                    maxConnections = maxConn,
                    rejectionReason = "Compte Xtream désactivé ou identifiants refusés par le serveur."
                )
            }

            val expLabel = if (parsedExpEpochSec != null) {
                formatEpochSeconds(parsedExpEpochSec)
            } else {
                "Sans expiration"
            }

            val finalStatus = when {
                normalizedStatus.isBlank() || (lowerStatus == "expired" && parsedExpEpochSec == null) -> "Actif"
                else -> normalizedStatus.replaceFirstChar { it.uppercase() }
            }

            return XtreamAccountDecision(
                accepted = true,
                statusLabel = finalStatus,
                expirationLabel = expLabel,
                maxConnections = maxConn
            )
        }

        fun parseExpirationEpochSeconds(raw: String?): Long? {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.lowercase(Locale.ROOT) in MISSING_EXPIRY_TOKENS) {
                return null
            }
            val numericDouble = cleaned.toDoubleOrNull()
            if (numericDouble != null) {
                val numeric = numericDouble.toLong()
                if (numeric <= 0L) return null
                return if (numeric > 10_000_000_000L) numeric / 1000L else numeric
            }
            val formats = listOf(
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd'T'HH:mm:ss",
                "yyyy-MM-dd",
                "dd/MM/yyyy HH:mm:ss",
                "dd/MM/yyyy"
            )
            for (pattern in formats) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(cleaned)
                }.getOrNull()
                if (parsed != null) {
                    return parsed.time / 1000L
                }
            }
            return null
        }

        private fun formatEpochSeconds(epochSeconds: Long): String =
            SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date(epochSeconds * 1000L))
    }

    suspend fun authenticate(
        serverUrl: String,
        username: String,
        password: String
    ): XtreamAuthResult = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(serverUrl)
        val authUrl = buildApiUrl(baseUrl, username, password, action = null)
        val response = executeGetStrict(authUrl, contextLabel = "d'authentification Xtream")

        val resolvedBase = deriveBaseUrlFromFinalUrl(response.finalUrl, fallback = baseUrl)
        val rootObj = runCatching { json.parseToJsonElement(response.body).jsonObject }
            .getOrElse {
                error("Réponse d'authentification Xtream invalide (JSON attendu).")
            }

        val userInfo = rootObj["user_info"] as? JsonObject
            ?: error("Réponse Xtream invalide : champ user_info manquant.")

        val decision = evaluateAccount(
            authFlag = userInfo.str("auth"),
            rawStatus = userInfo.str("status"),
            rawExpDate = userInfo.str("exp_date"),
            rawMaxConnections = userInfo.str("max_connections")
        )
        if (!decision.accepted) {
            error(decision.rejectionReason ?: "Abonnement Xtream refusé.")
        }

        val formats = (userInfo["allowed_output_formats"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.lowercase(Locale.ROOT) }
            .orEmpty()
        val preferredExt = when {
            formats.isEmpty() || "m3u8" in formats -> "m3u8"
            "ts" in formats -> "ts"
            else -> formats.first()
        }

        XtreamAuthResult(
            resolvedBaseUrl = resolvedBase,
            account = XtreamAccountSummary(
                status = decision.statusLabel,
                expirationDate = decision.expirationLabel,
                maxConnections = decision.maxConnections
            ),
            preferredLiveExtension = preferredExt
        )
    }

    suspend fun syncAll(
        subscriptionId: Long,
        serverUrl: String,
        username: String,
        password: String
    ): XtreamSyncResult = withContext(Dispatchers.IO) {
        val auth = authenticate(serverUrl, username, password)
        val baseUrl = auth.resolvedBaseUrl
        val liveExt = auth.preferredLiveExtension

        // Category endpoints are optional, but cancellation must still stop the sync.
        val liveCatMap = fetchCategoryMapOptional(baseUrl, username, password, "get_live_categories")
        val vodCatMap = fetchCategoryMapOptional(baseUrl, username, password, "get_vod_categories")
        val seriesCatMap = fetchCategoryMapOptional(baseUrl, username, password, "get_series_categories")

        // Stream endpoints MUST propagate real HTTP/network/parse errors instead of returning silent empty lists.
        val liveArray = fetchJsonArrayOptional(
            url = buildApiUrl(baseUrl, username, password, "get_live_streams"),
            contextLabel = "de chargement des chaînes Live Xtream"
        )

        val channels = liveArray.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val streamId = obj.str("stream_id") ?: return@mapIndexedNotNull null
            val name = obj.str("name").orEmpty().ifBlank { "Chaîne $streamId" }
            val catId = obj.categoryId()
            val catName = liveCatMap[catId] ?: "Live TV"
            val logo = obj.str("stream_icon").orEmpty()
            val epgId = obj.str("epg_channel_id").orEmpty()
            val tvArchive = (obj.str("tv_archive")?.toIntOrNull() ?: 0) > 0
            val tvArchiveDays = obj.str("tv_archive_duration")?.toIntOrNull() ?: if (tvArchive) 3 else 0
            val lowerAll = "$name $catName".lowercase(Locale.ROOT)
            val isAdult = (obj.str("is_adult") == "1") || adultKeywords.any { lowerAll.contains(it) }

            val section = when {
                sportKeywords.any { lowerAll.contains(it) } || sportWordRegex.containsMatchIn(lowerAll) -> ChannelSection.SPORT
                tvArchive -> ChannelSection.REPLAY
                else -> ChannelSection.LIVE
            }

            val directSource = obj.str("direct_source")?.takeIf {
                it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
            }

            ChannelEntity(
                subscriptionId = subscriptionId,
                externalId = streamId,
                name = name,
                category = catName,
                section = section,
                streamUrl = directSource ?: buildStreamUrl(baseUrl, "live", username, password, "$streamId.$liveExt"),
                logoUrl = logo,
                epgChannelId = epgId,
                catchupDays = tvArchiveDays,
                isAdult = isAdult,
                qualityBadge = M3uParser.detectQuality(name, ""),
                channelNumber = obj.str("num")?.toIntOrNull() ?: (idx + 1)
            )
        }

        val vodArray = fetchJsonArrayOptional(
            url = buildApiUrl(baseUrl, username, password, "get_vod_streams"),
            contextLabel = "de chargement des films VOD Xtream"
        )

        val movies = vodArray.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val streamId = obj.str("stream_id") ?: return@mapIndexedNotNull null
            val title = obj.str("name").orEmpty().ifBlank { "Film $streamId" }
            val ext = obj.str("container_extension").orEmpty().ifBlank { "mp4" }
            val catId = obj.categoryId()
            val catName = vodCatMap[catId] ?: "Cinéma"
            val poster = obj.str("stream_icon").orEmpty()
            val rating = obj.str("rating").orEmpty()
            val lowerAll = "$title $catName".lowercase(Locale.ROOT)
            val isAdult = (obj.str("is_adult") == "1") || adultKeywords.any { lowerAll.contains(it) }
            val directSource = obj.str("direct_source")?.takeIf {
                it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
            }

            VodItemEntity(
                subscriptionId = subscriptionId,
                externalId = streamId,
                mediaType = VodType.MOVIE,
                title = title,
                category = catName,
                posterUrl = poster,
                backdropUrl = poster,
                streamUrl = directSource ?: buildStreamUrl(baseUrl, "movie", username, password, "$streamId.$ext"),
                rating = rating,
                genre = catName,
                isFeatured = idx < 5,
                isAdult = isAdult,
                qualityBadge = M3uParser.detectQuality(title, "")
            )
        }

        val seriesArray = fetchJsonArrayOptional(
            url = buildApiUrl(baseUrl, username, password, "get_series"),
            contextLabel = "de chargement des séries Xtream"
        )

        val series = seriesArray.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val seriesId = obj.str("series_id") ?: return@mapIndexedNotNull null
            val title = obj.str("name").orEmpty().ifBlank { "Série $seriesId" }
            val catId = obj.categoryId()
            val catName = seriesCatMap[catId] ?: "Séries"
            val cover = obj.str("cover").orEmpty()
            val backdrop = obj["backdrop_path"]?.let { elemPath ->
                when (elemPath) {
                    is JsonArray -> elemPath.firstOrNull()?.jsonPrimitive?.contentOrNull.orEmpty()
                    is JsonPrimitive -> elemPath.contentOrNull.orEmpty()
                    else -> ""
                }
            }.orEmpty().ifBlank { cover }
            val lowerAll = "$title $catName".lowercase(Locale.ROOT)
            val isAdult = adultKeywords.any { lowerAll.contains(it) }

            VodItemEntity(
                subscriptionId = subscriptionId,
                externalId = seriesId,
                mediaType = VodType.SERIES,
                title = title,
                category = catName,
                posterUrl = cover,
                backdropUrl = backdrop,
                streamUrl = "",
                year = obj.str("releaseDate").orEmpty().take(4),
                rating = obj.str("rating").orEmpty(),
                genre = obj.str("genre").orEmpty().ifBlank { catName },
                director = obj.str("director").orEmpty(),
                cast = obj.str("cast").orEmpty(),
                synopsis = obj.str("plot").orEmpty(),
                isFeatured = idx < 3,
                isAdult = isAdult,
                qualityBadge = "4K"
            )
        }

        val allVod = movies + series
        if (channels.isEmpty() && allVod.isEmpty()) {
            error("Le compte Xtream est authentifié, mais le serveur n'a renvoyé aucune chaîne ni aucun contenu VOD. Synchronisation non validée.")
        }

        XtreamSyncResult(
            account = auth.account,
            channels = channels,
            vodItems = allVod
        )
    }

    suspend fun fetchSeriesEpisodes(
        subscriptionId: Long,
        serverUrl: String,
        username: String,
        password: String,
        seriesExternalId: String
    ): List<EpisodeEntity> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeBaseUrl(serverUrl)
        val url = buildApiUrl(baseUrl, username, password, "get_series_info")
            .toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("series_id", seriesExternalId)
            ?.build()
            ?.toString()
            ?: error("URL de chargement des épisodes Xtream invalide.")
        val response = executeGetStrict(url, contextLabel = "de chargement des épisodes Xtream")
        val resolvedBase = deriveBaseUrlFromFinalUrl(response.finalUrl, fallback = baseUrl)
        val obj = runCatching { json.parseToJsonElement(response.body).jsonObject }
            .getOrElse { error("Réponse épisodes Xtream invalide (JSON attendu).") }
        val episodesElem = obj["episodes"] ?: return@withContext emptyList()

        val result = mutableListOf<EpisodeEntity>()
        val seasonEntries: List<Pair<Int, JsonArray>> = when (episodesElem) {
            is JsonObject -> episodesElem.entries.mapNotNull { (k, v) ->
                val seasonNum = k.toIntOrNull() ?: 1
                val arr = v as? JsonArray ?: return@mapNotNull null
                seasonNum to arr
            }
            is JsonArray -> listOf(1 to episodesElem)
            else -> emptyList()
        }

        for ((defaultSeasonNum, epArray) in seasonEntries) {
            epArray.forEachIndexed { idx, epElem ->
                val epObj = epElem as? JsonObject ?: return@forEachIndexed
                val epId = epObj.str("id") ?: return@forEachIndexed
                val ext = epObj.str("container_extension").orEmpty().ifBlank { "mp4" }
                val seasonNum = epObj.str("season")?.toIntOrNull() ?: defaultSeasonNum
                val epNum = epObj.str("episode_num")?.toIntOrNull() ?: (idx + 1)
                val info = epObj["info"] as? JsonObject
                val title = epObj.str("title").orEmpty()
                    .ifBlank { info?.str("name").orEmpty() }
                    .ifBlank { "Épisode $epNum" }
                val duration = info?.str("duration").orEmpty()
                val plot = info?.str("plot").orEmpty()
                val still = info?.str("movie_image").orEmpty()
                val directSource = epObj.str("direct_source")?.takeIf {
                    it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
                }

                result.add(
                    EpisodeEntity(
                        subscriptionId = subscriptionId,
                        seriesExternalId = seriesExternalId,
                        seasonNumber = seasonNum,
                        episodeNumber = epNum,
                        title = title,
                        duration = duration,
                        synopsis = plot,
                        streamUrl = directSource ?: buildStreamUrl(resolvedBase, "series", username, password, "$epId.$ext"),
                        stillUrl = still
                    )
                )
            }
        }
        result.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
    }

    private suspend fun fetchCategoryMapOptional(
        baseUrl: String,
        username: String,
        password: String,
        action: String
    ): Map<String, String> = try {
        fetchCategoryMap(baseUrl, username, password, action)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: IllegalStateException) {
        val message = error.message.orEmpty()
        if (message.contains("HTTP 404", ignoreCase = true) ||
            Regex("""\bHTTP 5\d{2}\b""").containsMatchIn(message)
        ) {
            // Category metadata is optional. A provider may fail these endpoints
            // while its actual live/VOD catalogue endpoints remain available.
            emptyMap()
        } else {
            // Authentication failures and other non-optional errors must remain visible.
            throw error
        }
    } catch (error: IllegalArgumentException) {
        // Some portals return an account/status JSON object instead of a category
        // array. Treat that malformed optional metadata as unavailable, not as a
        // reason to discard otherwise valid live/VOD catalogues.
        emptyMap()
    }

    private suspend fun fetchCategoryMap(
        baseUrl: String,
        username: String,
        password: String,
        action: String
    ): Map<String, String> {
        val response = executeGetStrict(
            url = buildApiUrl(baseUrl, username, password, action),
            contextLabel = "catégories $action"
        )
        val arr = json.parseToJsonElement(response.body).jsonArray
        return arr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj.str("category_id") ?: return@mapNotNull null
            val name = obj.str("category_name") ?: return@mapNotNull null
            id to name
        }.toMap()
    }

    /**
     * Credentials are path segments in Xtream playback URLs. Encode each segment
     * independently so reserved characters (/, ?, #, spaces, etc.) cannot corrupt
     * the generated URL or redirect the player to a different path.
     */
    private fun buildStreamUrl(
        baseUrl: String,
        mediaType: String,
        username: String,
        password: String,
        streamFile: String
    ): String {
        val builder = baseUrl.toHttpUrlOrNull()?.newBuilder()
            ?: error("URL serveur Xtream invalide : $baseUrl")
        builder.addPathSegment(mediaType)
            .addPathSegment(username)
            .addPathSegment(password)
            .addPathSegment(streamFile)
        return builder.build().toString()
    }

    private fun buildApiUrl(
        baseUrl: String,
        username: String,
        password: String,
        action: String?
    ): String {
        val builder = "$baseUrl/player_api.php".toHttpUrlOrNull()?.newBuilder()
            ?: error("URL serveur Xtream invalide : $baseUrl")
        builder.addQueryParameter("username", username)
        builder.addQueryParameter("password", password)
        if (!action.isNullOrBlank()) {
            builder.addQueryParameter("action", action)
        }
        return builder.build().toString()
    }

    /**
     * Xtream providers often expose only the content types included in a package.
     * A genuine HTTP 404 means this API action is not implemented; other HTTP,
     * authentication, network and malformed-response errors must remain visible.
     */
    private suspend fun fetchJsonArrayOptional(url: String, contextLabel: String): JsonArray {
        return try {
            fetchJsonArrayStrict(url, contextLabel)
        } catch (e: IllegalStateException) {
            if (e.message.orEmpty().contains("HTTP 404")) JsonArray(emptyList()) else throw e
        }
    }

    private suspend fun fetchJsonArrayStrict(url: String, contextLabel: String): JsonArray {
        val response = executeGetStrict(url, contextLabel = contextLabel)
        val trimmed = response.body.trim()
        if (trimmed.isEmpty()) {
            error("Réponse vide lors $contextLabel.")
        }
        return runCatching { json.parseToJsonElement(trimmed).jsonArray }
            .getOrElse {
                error("Réponse invalide lors $contextLabel (liste JSON attendue).")
            }
    }

    private data class HttpResponsePayload(
        val body: String,
        val finalUrl: HttpUrl
    )

    private suspend fun executeGetStrict(
        url: String,
        contextLabel: String
    ): HttpResponsePayload {
        val uaCandidates = PlaybackDiagnostics.buildUserAgentCandidates(userAgentProvider())
        var lastIo: IOException? = null
        var lastHttpCode: Int? = null
        var uaIndex = 0
        var transientAttempts = 0

        while (true) {
            kotlinx.coroutines.currentCoroutineContext().let { ctx ->
                if (ctx[kotlinx.coroutines.Job]?.isCancelled == true) {
                    throw CancellationException("Xtream request cancelled")
                }
            }
            var retryAfterMillis: Long? = null
            var switchingUserAgent = false
            val currentUa = uaCandidates[uaIndex]
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", currentUa)
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Accept-Language", "fr-FR,fr;q=0.9,en;q=0.7,ar;q=0.5")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val code = response.code
                    if (response.isSuccessful) {
                        val bodyStr = response.body?.string().orEmpty()
                        return HttpResponsePayload(body = bodyStr, finalUrl = response.request.url)
                    }
                    lastHttpCode = code
                    retryAfterMillis = responseRetryDelayMillis(response.header("Retry-After"))
                    val errBody = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
                    when {
                        code in PlaybackDiagnostics.USER_AGENT_FALLBACK_HTTP_CODES && uaIndex < uaCandidates.lastIndex -> {
                            uaIndex++
                            switchingUserAgent = true
                        }
                        code in RETRYABLE_HTTP_CODES && transientAttempts < MAX_TRANSIENT_ATTEMPTS - 1 -> {
                            transientAttempts++
                        }
                        else -> {
                            detectWafOrHtmlDiagnostic(errBody, code)?.let {
                                if (code == 403 || code == 503 || code == PlaybackDiagnostics.HTTP_PROVIDER_BLOCKED_884) {
                                    error(it)
                                }
                            }
                            val detail = when (code) {
                                401 -> "Identifiants Xtream invalides (HTTP 401). Vérifiez l'utilisateur et le mot de passe."
                                403 -> "Accès Xtream interdit par le serveur ou un pare-feu WAF (HTTP 403)."
                                404 -> "Endpoint Xtream introuvable lors $contextLabel (HTTP 404)."
                                429 -> "Trop de requêtes Xtream simultanées (HTTP 429). Patientez quelques instants."
                                500 -> "Erreur interne du serveur Xtream lors $contextLabel (HTTP 500)."
                                503 -> "Serveur Xtream temporairement saturé ou indisponible (HTTP 503)."
                                PlaybackDiagnostics.HTTP_PROVIDER_BLOCKED_884 ->
                                    "Blocage fournisseur lors $contextLabel (HTTP 884). Essayez un autre User-Agent (ex: IPTVSmartersPlayer) ou vérifiez votre VPN/réseau."
                                else -> "Erreur serveur Xtream lors $contextLabel (HTTP $code)."
                            }
                            error(detail)
                        }
                    }
                }
            } catch (io: IOException) {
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
            error("Erreur serveur Xtream lors $contextLabel (HTTP $lastHttpCode).")
        }
        throw IllegalStateException(
            "Connexion Xtream impossible lors $contextLabel : ${lastIo?.message ?: "délai d'attente dépassé"}",
            lastIo
        )
    }

    private fun responseRetryDelayMillis(header: String?): Long? =
        header?.trim()?.toLongOrNull()?.let { seconds -> (seconds * 1_000L).coerceIn(1_000L, MAX_RETRY_AFTER_MS) }

    private fun deriveBaseUrlFromFinalUrl(finalUrl: HttpUrl, fallback: String): String {
        val raw = finalUrl.newBuilder().query(null).fragment(null).build().toString().trimEnd('/')
        return when {
            raw.endsWith("/player_api.php", ignoreCase = true) ->
                raw.substring(0, raw.length - "/player_api.php".length)
            raw.endsWith("/get.php", ignoreCase = true) ->
                raw.substring(0, raw.length - "/get.php".length)
            else -> fallback
        }
    }

    private fun normalizeBaseUrl(raw: String): String {
        var cleaned = raw.trim()
        if (!cleaned.startsWith("http://", ignoreCase = true) && !cleaned.startsWith("https://", ignoreCase = true)) {
            cleaned = "http://$cleaned"
        }
        val parsed = cleaned.toHttpUrlOrNull()
        if (parsed != null) {
            var path = parsed.encodedPath.trimEnd('/')
            if (path.endsWith("/player_api.php", ignoreCase = true)) {
                path = path.removeSuffix("/player_api.php")
            } else if (path.endsWith("/get.php", ignoreCase = true)) {
                path = path.removeSuffix("/get.php")
            }
            val portPart = if ((parsed.scheme == "http" && parsed.port == 80) || (parsed.scheme == "https" && parsed.port == 443)) {
                ""
            } else {
                ":${parsed.port}"
            }
            return "${parsed.scheme}://${parsed.host}$portPart$path".trimEnd('/')
        }
        return cleaned.trimEnd('/')
    }

    private fun JsonObject.str(key: String): String? {
        val elem: JsonElement = this[key] ?: return null
        val prim = elem as? JsonPrimitive ?: return null
        return prim.contentOrNull ?: prim.intOrNull?.toString()
    }

    private fun JsonObject.categoryId(): String {
        str("category_id")?.takeIf { it.isNotBlank() }?.let { return it }
        val arr = this["category_ids"] as? JsonArray ?: return ""
        return arr.firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
    }
}
