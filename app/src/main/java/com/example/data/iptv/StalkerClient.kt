package com.example.data.iptv

import com.example.data.local.ChannelEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.VodItemEntity
import com.example.data.model.ChannelSection
import com.example.data.model.VodType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.UnknownHostException
import javax.net.ssl.SSLException

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

data class StalkerSyncResult(
    val channels: List<ChannelEntity>,
    val vodItems: List<VodItemEntity>
)

private data class StalkerCookieTag(val sessionKey: String, val mac: String)

private class StalkerAuthExpiredException(message: String) : IllegalStateException(message)

class StalkerClient(private val httpClient: OkHttpClient) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val sessionMutexes = ConcurrentHashMap<String, Mutex>()
    private val activeTokens = ConcurrentHashMap<String, String>()
    private val sessionCookies = ConcurrentHashMap<String, ConcurrentHashMap<String, String>>()
    private val resolvedEndpoints = ConcurrentHashMap<String, String>()

    /**
     * Strict per-session (endpoint + MAC) cookie store using CookieJar.NO_COOKIES so two
     * Stalker subscriptions sharing the same portal host never contaminate each other's
     * PHPSESSID or STB session cookies.
     */
    private val wireClient: OkHttpClient = httpClient.newBuilder()
        .cookieJar(CookieJar.NO_COOKIES)
        .addNetworkInterceptor { chain ->
            val req = chain.request()
            val tag = req.tag(StalkerCookieTag::class.java)
            if (tag == null) {
                chain.proceed(req)
            } else {
                val jar = sessionCookies.getOrPut(tag.sessionKey) { ConcurrentHashMap() }
                val mergedParts = linkedMapOf<String, String>()
                jar.forEach { (k, v) -> mergedParts[k] = v }
                // Allow caller-supplied Cookie headers (if any) without overriding mandatory STB params
                req.header("Cookie").orEmpty().split(';').forEach { pair ->
                    val eq = pair.indexOf('=')
                    if (eq > 0) {
                        val k = pair.substring(0, eq).trim()
                        val v = pair.substring(eq + 1).trim()
                        if (k.isNotEmpty()) mergedParts[k] = v
                    }
                }
                mergedParts["mac"] = tag.mac
                mergedParts["stb_lang"] = "fr"
                mergedParts["timezone"] = "Europe/Paris"
                val mergedHeader = mergedParts.entries.joinToString("; ") { "${it.key}=${it.value}" }
                val response = chain.proceed(req.newBuilder().header("Cookie", mergedHeader).build())
                val now = System.currentTimeMillis()
                response.headers("Set-Cookie").forEach { rawCookie ->
                    val parsed = Cookie.parse(req.url, rawCookie)
                    if (parsed != null) {
                        if (parsed.expiresAt <= now || parsed.value.isEmpty()) {
                            jar.remove(parsed.name)
                        } else {
                            jar[parsed.name] = parsed.value
                        }
                    }
                }
                response
            }
        }
        .build()

    fun clearSession(portalUrl: String, macAddress: String) {
        val mac = normalizeMac(macAddress)
        val baseKey = "${normalizeBaseKey(portalUrl)}|$mac"
        val resolved = resolvedEndpoints.remove(baseKey)
        val endpoints = buildSet {
            addAll(resolvePortalEndpointCandidates(portalUrl))
            if (resolved != null) add(resolved)
        }
        endpoints.forEach { ep ->
            val key = "$ep|$mac"
            activeTokens.remove(key)
            sessionCookies.remove(key)
            sessionMutexes.remove(key)
        }
    }

    companion object {
        private const val MAX_TRANSIENT_ATTEMPTS = 3
        private const val MAX_RETRY_AFTER_MS = 15_000L
        private val RETRYABLE_HTTP_CODES = setOf(408, 429, 502, 503, 504)
        private val STREAM_CMD_PREFIXES = listOf("ffmpeg ", "ffrt ", "auto ")
        const val STALKER_CMD_SCHEME = "stalker-cmd://"

        fun stripCommandPrefix(rawCmd: String): String {
            var cleaned = rawCmd.trim()
            for (prefix in STREAM_CMD_PREFIXES) {
                if (cleaned.startsWith(prefix, ignoreCase = true)) {
                    cleaned = cleaned.substring(prefix.length).trim()
                    break
                }
            }
            return cleaned
        }

        fun encodeEpisodeCommandUrl(cmd: String): String =
            "$STALKER_CMD_SCHEME${URLEncoder.encode(cmd, "UTF-8")}"

        fun decodeEpisodeCommandUrl(url: String): String? =
            if (url.startsWith(STALKER_CMD_SCHEME)) {
                URLDecoder.decode(url.removePrefix(STALKER_CMD_SCHEME), "UTF-8")
            } else null
    }

    suspend fun syncPortal(
        subscriptionId: Long,
        portalUrl: String,
        macAddress: String
    ): StalkerSyncResult = withContext(Dispatchers.IO) {
        val mac = normalizeMac(macAddress)
        val (endpoint, token) = resolveAndHandshake(portalUrl, mac)

        // Some Ministra/Stalker portals require get_profile to activate the STB session token;
        // treat unsupported empty responses as non-fatal, but surface explicit account blocks.
        verifyProfileNonFatal(endpoint, mac, token)

        val genreMap = try {
            fetchGenres(endpoint, mac, token)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: IllegalStateException) {
            // Some portals genuinely do not implement get_genres. Only that
            // explicit 404 is optional; never hide rate limits or server failures.
            val message = error.message.orEmpty()
            if (message.contains("HTTP 404", ignoreCase = true) ||
                Regex("""\bHTTP 5\d{2}\b""").containsMatchIn(message)
            ) {
                // Category metadata is optional when a portal endpoint is absent
                // or its server is failing; rate limits are retried in callStalkerStrict.
                emptyMap()
            } else {
                throw error
            }
        }
        val channels = fetchAllChannels(subscriptionId, endpoint, mac, token, genreMap)
        val movies = fetchVodList(subscriptionId, endpoint, mac, token)
        // Ministra exposes TV series through a separate "type=series" API.
        // Do not rely on optional is_series markers in the movie/VOD response.
        val series = fetchSeriesList(subscriptionId, endpoint, mac, token)
        val vod = (movies + series).distinctBy { "${it.externalId}:${it.mediaType}" }
        if (channels.isEmpty() && vod.isEmpty()) {
            error("Le portail Stalker est authentifié, mais n'a renvoyé aucune chaîne ni aucun contenu VOD. Synchronisation non validée.")
        }

        StalkerSyncResult(channels = channels, vodItems = vod)
    }

    suspend fun createPlayableLink(
        portalUrl: String,
        macAddress: String,
        cmd: String,
        isVod: Boolean
    ): String? = withContext(Dispatchers.IO) {
        val trimmedCmd = cmd.trim()
        if (trimmedCmd.isEmpty()) return@withContext null
        val normalizedCmd = stripCommandPrefix(trimmedCmd)

        // MAG portals commonly prefix direct URLs with ffmpeg/ffrt/auto.
        // Resolve those locally instead of needlessly calling create_link.
        val directHttp = normalizedCmd.startsWith("http://", ignoreCase = true) ||
            normalizedCmd.startsWith("https://", ignoreCase = true) ||
            normalizedCmd.startsWith("rtsp://", ignoreCase = true)
        if (directHttp) {
            return@withContext normalizedCmd
        }

        val mac = normalizeMac(macAddress)
        val (endpoint, token) = resolveAndHandshake(portalUrl, mac)
        verifyProfileNonFatal(endpoint, mac, token)

        val type = if (isVod) "vod" else "itv"
        val encodedCmd = URLEncoder.encode(trimmedCmd, "UTF-8")
        val url = "$endpoint?type=$type&action=create_link&cmd=$encodedCmd&series=&forced_storage=0&disable_ad=0&JsHttpRequest=1-xml"
        val responseObj = callStalkerWithRefresh(
            url = url,
            endpoint = endpoint,
            mac = mac,
            initialToken = token,
            contextLabel = "de création du lien Stalker"
        )
        val js = responseObj["js"] as? JsonObject
        val resolvedRaw = js?.str("cmd").orEmpty()
        val resolvedCleaned = stripCommandPrefix(resolvedRaw)
        if (resolvedCleaned.startsWith("http://", ignoreCase = true) ||
            resolvedCleaned.startsWith("https://", ignoreCase = true) ||
            resolvedCleaned.startsWith("rtsp://", ignoreCase = true)
        ) {
            return@withContext resolvedCleaned
        }

        val fallbackStripped = stripCommandPrefix(trimmedCmd)
        if (fallbackStripped.startsWith("http://", ignoreCase = true) ||
            fallbackStripped.startsWith("https://", ignoreCase = true) ||
            fallbackStripped.startsWith("rtsp://", ignoreCase = true)
        ) {
            return@withContext fallbackStripped
        }

        error("Le portail Stalker n'a renvoyé aucune URL de lecture valide.")
    }

    suspend fun fetchSeriesEpisodes(
        subscriptionId: Long,
        portalUrl: String,
        macAddress: String,
        seriesExternalId: String,
        fallbackCmd: String = ""
    ): List<EpisodeEntity> = withContext(Dispatchers.IO) {
        val mac = normalizeMac(macAddress)
        val (endpoint, token) = resolveAndHandshake(portalUrl, mac)
        verifyProfileNonFatal(endpoint, mac, token)

        fun toEpisode(item: JsonObject, index: Int, seasonNumber: Int): EpisodeEntity? {
            val cmd = item.str("cmd").orEmpty()
            if (cmd.isBlank()) return null
            val episodeNumber = item.str("series_number")?.toIntOrNull()
                ?: item.str("episode_num")?.toIntOrNull()
                ?: (index + 1)
            val cleaned = stripCommandPrefix(cmd)
            val stream = if (cleaned.startsWith("http://", true) ||
                cleaned.startsWith("https://", true) || cleaned.startsWith("rtsp://", true)
            ) cleaned else encodeEpisodeCommandUrl(cmd)
            return EpisodeEntity(
                subscriptionId = subscriptionId,
                seriesExternalId = seriesExternalId,
                seasonNumber = item.str("season_number")?.toIntOrNull() ?: seasonNumber,
                episodeNumber = episodeNumber,
                title = item.str("name").orEmpty().ifBlank { "Épisode $episodeNumber" },
                duration = item.str("time").orEmpty(),
                synopsis = item.str("description").orEmpty(),
                streamUrl = stream,
                stillUrl = item.str("screenshot_uri").orEmpty()
            )
        }

        val seriesBaseQuery = "$endpoint?type=series&action=get_ordered_list&movie_id=${URLEncoder.encode(seriesExternalId, "UTF-8")}"
        // First request returns the season list. Episode requests below add
        // the selected season_id; do not send season_id twice or force season 0.
        val seriesItems = fetchPagedStalkerData(
            baseUrl = seriesBaseQuery,
            mac = mac,
            token = token,
            contextLabel = "de chargement des épisodes Stalker"
        )

        val directEpisodes = seriesItems.mapIndexedNotNull { index, elem ->
            val item = elem as? JsonObject ?: return@mapIndexedNotNull null
            toEpisode(item, index, 1)
        }
        if (directEpisodes.isNotEmpty()) {
            return@withContext directEpisodes
                .distinctBy { "${it.seasonNumber}:${it.episodeNumber}:${it.streamUrl}" }
                .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
        }

        // Some portals return a list of seasons first. Fetch every page of every season;
        // a failed season request must not be silently reported as a complete series.
        val seasonResults = mutableListOf<EpisodeEntity>()
        for ((seasonIndex, element) in seriesItems.withIndex()) {
            val season = element as? JsonObject ?: continue
            val seasonId = season.str("id")?.takeIf { it.isNotBlank() } ?: continue
            val seasonNumber = season.str("season_number")?.toIntOrNull() ?: (seasonIndex + 1)
            val seasonQuery = "$seriesBaseQuery&season_id=${URLEncoder.encode(seasonId, "UTF-8")}&episode_id=0"
            val episodeItems = fetchPagedStalkerData(
                baseUrl = seasonQuery,
                mac = mac,
                token = token,
                contextLabel = "des épisodes de la saison $seasonNumber Stalker"
            )
            episodeItems.forEachIndexed { index, episodeElement ->
                val episode = episodeElement as? JsonObject ?: return@forEachIndexed
                toEpisode(episode, index, seasonNumber)?.let(seasonResults::add)
            }
        }

        if (seasonResults.isNotEmpty()) {
            return@withContext seasonResults
                .distinctBy { "${it.seasonNumber}:${it.episodeNumber}:${it.streamUrl}" }
                .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
        }

        if (fallbackCmd.isNotBlank()) {
            val cleaned = stripCommandPrefix(fallbackCmd)
            val stream = if (cleaned.startsWith("http://", true) ||
                cleaned.startsWith("https://", true) || cleaned.startsWith("rtsp://", true)
            ) cleaned else encodeEpisodeCommandUrl(fallbackCmd)
            return@withContext listOf(
                EpisodeEntity(
                    subscriptionId = subscriptionId,
                    seriesExternalId = seriesExternalId,
                    seasonNumber = 1,
                    episodeNumber = 1,
                    title = "Épisode 1",
                    streamUrl = stream
                )
            )
        }
        emptyList()
    }

    private suspend fun fetchPagedStalkerData(
        baseUrl: String,
        mac: String,
        token: String,
        contextLabel: String
    ): List<kotlinx.serialization.json.JsonElement> {
        val collected = mutableListOf<kotlinx.serialization.json.JsonElement>()
        val seenItemKeys = mutableSetOf<String>()
        val seenPageSignatures = mutableSetOf<String>()
        var page = 1

        // No fixed page ceiling or reliance on possibly inaccurate totals/page sizes.
        // Portals sometimes omit IDs: use the serialized item as a stable fallback key.
        // Stop only on an empty page or a page whose complete contents were already seen.
        while (true) {
            val response = callStalkerWithRefresh(
                url = "$baseUrl&p=$page&JsHttpRequest=1-xml",
                endpoint = baseUrl.substringBefore('?'),
                mac = mac,
                initialToken = token,
                contextLabel = "$contextLabel (page $page)"
            )
            val js = response["js"]
            val data = when (js) {
                is JsonObject -> js["data"] as? JsonArray
                is JsonArray -> js
                else -> null
            } ?: error("Réponse Stalker invalide lors $contextLabel : liste absente (page $page).")

            if (data.isEmpty()) break

            val pageSignature = data.joinToString(separator = "|") { it.toString() }
            if (!seenPageSignatures.add(pageSignature)) break

            var addedOnPage = 0
            for (item in data) {
                val obj = item as? JsonObject
                val id = obj?.str("id")?.takeIf { it.isNotBlank() }
                val identity = id?.let { "id:$it" } ?: "raw:" + item.toString()
                if (seenItemKeys.add(identity)) {
                    collected.add(item)
                    addedOnPage++
                }
            }

            // Some portals ignore the page parameter but slightly change metadata
            // or ordering, so the serialized page signature alone is not enough.
            // Stop when a non-empty page contributes no new items; this prevents
            // endless pagination without imposing an arbitrary page limit.
            if (addedOnPage == 0) break
            page++
        }

        return collected
    }

    private suspend fun resolveAndHandshake(portalUrl: String, mac: String): Pair<String, String> {
        val baseKey = "${normalizeBaseKey(portalUrl)}|$mac"
        val cachedEndpoint = resolvedEndpoints[baseKey]
        val candidates = buildList {
            if (cachedEndpoint != null) add(cachedEndpoint)
            resolvePortalEndpointCandidates(portalUrl).forEach { if (it !in this) add(it) }
        }
        var lastError: Throwable? = null
        for (idx in candidates.indices) {
            val candidate = candidates[idx]
            try {
                val token = handshake(candidate, mac)
                resolvedEndpoints[baseKey] = candidate
                return candidate to token
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (err: Throwable) {
                lastError = err
                val msg = err.message.orEmpty()
                val shouldProbeNext = idx + 1 < candidates.size && (
                    msg.contains("HTTP 404", ignoreCase = true) ||
                        msg.contains("JSON attendu", ignoreCase = true) ||
                        msg.contains("HTML", ignoreCase = true)
                    )
                if (!shouldProbeNext) throw err
            }
        }
        throw lastError ?: IllegalStateException("Échec de connexion au portail Stalker.")
    }

    private suspend fun handshake(endpoint: String, mac: String): String {
        val url = "$endpoint?type=stb&action=handshake&token=&JsHttpRequest=1-xml"
        val obj = callStalkerStrict(url, mac, null, contextLabel = "d'authentification Stalker")
        val js = obj["js"] as? JsonObject
            ?: error("Échec du handshake Stalker : réponse portail invalide ou adresse MAC refusée.")
        val token = js.str("token")?.takeIf { it.isNotBlank() }
            ?: error("Échec du handshake Stalker : jeton d'accès manquant.")
        activeTokens["$endpoint|$mac"] = token
        return token
    }

    private suspend fun refreshTokenShared(endpoint: String, mac: String, expiredToken: String?): String {
        val key = "$endpoint|$mac"
        val mutex = sessionMutexes.getOrPut(key) { Mutex() }
        return mutex.withLock {
            val current = activeTokens[key]
            if (!current.isNullOrBlank() && current != expiredToken) {
                return@withLock current
            }
            handshake(endpoint, mac)
        }
    }

    private suspend fun callStalkerWithRefresh(
        url: String,
        endpoint: String,
        mac: String,
        initialToken: String,
        contextLabel: String
    ): JsonObject {
        val sessionKey = "$endpoint|$mac"
        val firstToken = activeTokens[sessionKey]?.takeIf { it.isNotBlank() } ?: initialToken
        return try {
            callStalkerStrict(url, mac, firstToken, contextLabel)
        } catch (expired: StalkerAuthExpiredException) {
            val freshToken = refreshTokenShared(endpoint, mac, firstToken)
            callStalkerStrict(url, mac, freshToken, contextLabel)
        }
    }

    private suspend fun verifyProfileNonFatal(endpoint: String, mac: String, token: String) {
        val url = "$endpoint?type=stb&action=get_profile&hd=1&ver=ImageDescription%3A%200.2.18-r14-pub-250&num_banks=2&sn=0000000000000&stb_type=MAG250&client_type=STB&JsHttpRequest=1-xml"
        val profile = try {
            callStalkerStrict(url, mac, token, contextLabel = "profil Stalker")
        } catch (e: Exception) {
            // Some portals do not implement get_profile. Do not hide an explicit
            // authentication denial, a blocked account, or cancellation.
            if (e is kotlinx.coroutines.CancellationException) throw e
            val message = e.message.orEmpty()
            if (message.contains("HTTP 401") ||
                message.contains("HTTP 403") ||
                message.contains("Authentification Stalker refusée", ignoreCase = true) ||
                message.contains("bloqué", ignoreCase = true)
            ) throw e
            return
        }
        val js = profile["js"] as? JsonObject ?: return
        if (js.str("blocked") == "1") {
            val msg = js.str("msg").orEmpty().ifBlank { "Compte Stalker bloqué par le fournisseur." }
            error(msg)
        }
    }

    private suspend fun fetchGenres(endpoint: String, mac: String, token: String): Map<String, String> {
        val url = "$endpoint?type=itv&action=get_genres&JsHttpRequest=1-xml"
        val obj = callStalkerWithRefresh(
            url = url,
            endpoint = endpoint,
            mac = mac,
            initialToken = token,
            contextLabel = "des catégories Stalker"
        )
        val arr = obj["js"] as? JsonArray ?: return emptyMap()
        return arr.mapNotNull { elem ->
            val g = elem as? JsonObject ?: return@mapNotNull null
            val id = g.str("id") ?: return@mapNotNull null
            val title = g.str("title") ?: return@mapNotNull null
            id to title
        }.toMap()
    }

    private suspend fun fetchAllChannels(
        subscriptionId: Long,
        endpoint: String,
        mac: String,
        token: String,
        genreMap: Map<String, String>
    ): List<ChannelEntity> {
        // Stalker portals paginate get_all_channels too. Fetching only the first
        // response silently omitted most live channels on large subscriptions.
        val data = fetchPagedStalkerData(
            baseUrl = "$endpoint?type=itv&action=get_all_channels",
            mac = mac,
            token = token,
            contextLabel = "de chargement des chaînes Stalker"
        )

        return data.mapIndexedNotNull { idx, elem ->
            val ch = elem as? JsonObject ?: return@mapIndexedNotNull null
            val id = ch.str("id") ?: return@mapIndexedNotNull null
            val name = ch.str("name").orEmpty().ifBlank { "Chaîne $id" }
            val cmd = ch.str("cmd").orEmpty()
            val logo = ch.str("logo").orEmpty()
            val genreId = ch.str("tv_genre_id").orEmpty()
            val category = genreMap[genreId] ?: "Stalker Live"
            val lower = "$name $category".lowercase()
            val section = if (lower.contains("sport") || lower.contains("foot") || lower.contains("bein")) {
                ChannelSection.SPORT
            } else {
                ChannelSection.LIVE
            }
            val cleanedCmd = stripCommandPrefix(cmd)
            val directUrl = cleanedCmd.takeIf {
                it.startsWith("http://", ignoreCase = true) ||
                    it.startsWith("https://", ignoreCase = true) ||
                    it.startsWith("rtsp://", ignoreCase = true)
            }.orEmpty()

            ChannelEntity(
                subscriptionId = subscriptionId,
                externalId = id,
                name = name,
                category = category,
                section = section,
                streamUrl = directUrl,
                logoUrl = logo,
                isAdult = lower.contains("adult") || lower.contains("18+") || lower.contains("xxx"),
                qualityBadge = M3uParser.detectQuality(name, ""),
                channelNumber = ch.str("number")?.toIntOrNull() ?: (idx + 1),
                stalkerCmd = cmd
            )
        }
    }

    private suspend fun fetchSeriesList(
        subscriptionId: Long,
        endpoint: String,
        mac: String,
        token: String
    ): List<VodItemEntity> {
        // Most Ministra/Stalker portals publish series categories separately.
        // If category discovery is unsupported, try the unfiltered series list.
        val categories = try {
            val response = callStalkerStrict(
                "$endpoint?type=series&action=get_categories&JsHttpRequest=1-xml",
                mac,
                token,
                contextLabel = "des catégories de séries Stalker"
            )
            val js = response["js"]
            val rows = when (js) {
                is JsonArray -> js
                is JsonObject -> js["data"] as? JsonArray
                else -> null
            }.orEmpty()
            rows.mapNotNull { element ->
                val category = element as? JsonObject ?: return@mapNotNull null
                val id = category.str("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val title = category.str("title").orEmpty().ifBlank { "Stalker Séries" }
                id to title
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            if (t is StalkerAuthExpiredException || t.message.orEmpty().contains("HTTP 401") || t.message.orEmpty().contains("HTTP 403")) throw t
            emptyList()
        }

        val rowsById = linkedMapOf<String, JsonObject>()
        if (categories.isNotEmpty()) {
            for ((categoryId, _) in categories) {
                val rows = try {
                    fetchPagedStalkerData(
                        baseUrl = "$endpoint?type=series&action=get_ordered_list&category=${URLEncoder.encode(categoryId, "UTF-8")}",
                        mac = mac,
                        token = token,
                        contextLabel = "des séries Stalker (catégorie $categoryId)"
                    )
                } catch (t: Throwable) {
                    if (t is kotlinx.coroutines.CancellationException) throw t
                    emptyList()
                }
                rows.forEach { element ->
                    val item = element as? JsonObject ?: return@forEach
                    val id = item.str("id")?.takeIf { it.isNotBlank() } ?: return@forEach
                    rowsById.putIfAbsent(id, item)
                }
            }
        }

        if (rowsById.isEmpty()) {
            val rows = try {
                fetchPagedStalkerData(
                    baseUrl = "$endpoint?type=series&action=get_ordered_list",
                    mac = mac,
                    token = token,
                    contextLabel = "de la liste des séries Stalker"
                )
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                emptyList()
            }
            rows.forEach { element ->
                val item = element as? JsonObject ?: return@forEach
                val id = item.str("id")?.takeIf { it.isNotBlank() } ?: return@forEach
                rowsById.putIfAbsent(id, item)
            }
        }

        val categoryNames = categories.toMap()
        return rowsById.values.mapIndexed { index, item ->
            val id = item.str("id").orEmpty()
            val title = item.str("name").orEmpty().ifBlank { "Série $id" }
            val poster = item.str("screenshot_uri").orEmpty()
            val categoryId = item.str("category_id").orEmpty()
            VodItemEntity(
                subscriptionId = subscriptionId,
                externalId = id,
                mediaType = VodType.SERIES,
                title = title,
                category = categoryNames[categoryId] ?: "Stalker Séries",
                posterUrl = poster,
                backdropUrl = poster,
                streamUrl = "",
                year = item.str("year").orEmpty(),
                duration = item.str("time").orEmpty(),
                rating = item.str("rating_imdb").orEmpty(),
                synopsis = item.str("description").orEmpty(),
                director = item.str("director").orEmpty(),
                cast = item.str("actors").orEmpty(),
                isFeatured = index < 3,
                qualityBadge = "Série",
                stalkerCmd = item.str("cmd").orEmpty()
            )
        }
    }

    private suspend fun fetchVodList(
        subscriptionId: Long,
        endpoint: String,
        mac: String,
        token: String
    ): List<VodItemEntity> {
        // Use the shared paginator: do not stop merely because a page contains
        // IDs already seen (some portals repeat IDs or omit them altogether).
        val items = fetchPagedStalkerData(
            baseUrl = "$endpoint?type=vod&action=get_ordered_list",
            mac = mac,
            token = token,
            contextLabel = "de chargement VOD Stalker"
        )

        return items.mapIndexedNotNull { idx, element ->
            val item = element as? JsonObject ?: return@mapIndexedNotNull null
            // A few portals omit the ID field but still provide a playable cmd.
            // Derive a stable local key from the serialized record so those rows
            // can be retained and de-duplicated across repeated pages.
            val rawRecord = item.toString()
            val id = item.str("id")?.takeIf { it.isNotBlank() }
                ?: "missing_${rawRecord.hashCode().toUInt().toString(16)}"
            val title = item.str("name").orEmpty().ifBlank { "Film $id" }
            val cmd = item.str("cmd").orEmpty()
            val poster = item.str("screenshot_uri").orEmpty()
            val seriesMarkers = listOf(
                item.str("is_series"),
                item.str("is_series_item"),
                item.str("media_type"),
                item.str("item_type"),
                item.str("type")
            ).mapNotNull { it?.trim()?.lowercase() }
            val isSeries = seriesMarkers.any {
                it in setOf("1", "true", "yes", "series", "tvshow", "tv_show", "show")
            } || item["series_id"] != null
            if (isSeries) return@mapIndexedNotNull null

            VodItemEntity(
                subscriptionId = subscriptionId,
                externalId = id,
                mediaType = VodType.MOVIE,
                title = title,
                category = "Stalker VOD",
                posterUrl = poster,
                backdropUrl = poster,
                streamUrl = "",
                year = item.str("year").orEmpty(),
                duration = item.str("time").orEmpty(),
                rating = item.str("rating_imdb").orEmpty(),
                synopsis = item.str("description").orEmpty(),
                director = item.str("director").orEmpty(),
                cast = item.str("actors").orEmpty(),
                isFeatured = idx < 3,
                qualityBadge = "4K",
                stalkerCmd = cmd
            )
        }.distinctBy { it.externalId }
    }

    private suspend fun callStalkerStrict(
        url: String,
        mac: String,
        token: String?,
        contextLabel: String
    ): JsonObject {
        var lastIo: IOException? = null
        var lastHttpCode: Int? = null
        var transientAttempts = 0

        while (true) {
            kotlinx.coroutines.currentCoroutineContext().let { ctx ->
                if (ctx[kotlinx.coroutines.Job]?.isCancelled == true) {
                    throw CancellationException("Stalker request cancelled")
                }
            }
            var retryAfterMillis: Long? = null
            try {
                val endpointKey = "${url.substringBefore('?')}|$mac"
                val builder = Request.Builder()
                    .url(url)
                    .tag(StalkerCookieTag::class.java, StalkerCookieTag(sessionKey = endpointKey, mac = mac))
                    .header("User-Agent", "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3")
                    .header("X-User-Agent", "Model: MAG250; Link: WiFi")
                    .header("Accept", "application/json, text/plain, */*")
                if (!token.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $token")
                }

                wireClient.newCall(builder.build()).execute().use { resp ->
                    val code = resp.code
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty().trim()
                        if (body.isEmpty()) {
                            error("Réponse vide du portail Stalker lors $contextLabel.")
                        }
                        XtreamClient.detectWafOrHtmlDiagnostic(body, code)?.let { error(it) }
                        val parsed = runCatching { json.parseToJsonElement(body).jsonObject }
                            .getOrElse { error("Réponse Stalker invalide lors $contextLabel (JSON attendu).") }
                        val textError = parsed.str("text")
                        if (!textError.isNullOrBlank() && textError.contains("Authorization failed", ignoreCase = true)) {
                            if (!token.isNullOrBlank()) {
                                throw StalkerAuthExpiredException("Authentification Stalker expirée ($textError).")
                            }
                            error("Authentification Stalker refusée ($textError).")
                        }
                        return parsed
                    }
                    lastHttpCode = code
                    retryAfterMillis = responseRetryDelayMillis(resp.header("Retry-After"))
                    if (code == 401 && !token.isNullOrBlank()) {
                        throw StalkerAuthExpiredException("Adresse MAC Stalker refusée ou jeton expiré (HTTP 401).")
                    }
                    if (code in RETRYABLE_HTTP_CODES && transientAttempts < MAX_TRANSIENT_ATTEMPTS - 1) {
                        transientAttempts++
                    } else {
                        val detail = when (code) {
                            401 -> "Adresse MAC Stalker refusée ou jeton expiré (HTTP 401)."
                            403 -> "Accès Stalker interdit ou bloqué par WAF (HTTP 403)."
                            404 -> "Portail Stalker introuvable (HTTP 404). Vérifiez l'URL."
                            429 -> "Trop de requêtes vers le portail Stalker (HTTP 429)."
                            500 -> "Erreur interne du portail Stalker lors $contextLabel (HTTP 500)."
                            503 -> "Portail Stalker temporairement indisponible (HTTP 503)."
                            PlaybackDiagnostics.HTTP_PROVIDER_BLOCKED_884 ->
                                "Accès Stalker bloqué par le fournisseur (HTTP 884). Vérifiez l'adresse MAC, le User-Agent STB ou votre réseau."
                            else -> "Erreur portail Stalker lors $contextLabel (HTTP $code)."
                        }
                        error(detail)
                    }
                }
            } catch (authExpired: StalkerAuthExpiredException) {
                throw authExpired
            } catch (dns: UnknownHostException) {
                throw IllegalStateException(
                    "Domaine du portail Stalker introuvable (erreur DNS) lors $contextLabel. Vérifiez l'URL (${dns.message ?: "hôte inconnu"}) et votre connexion Internet.",
                    dns
                )
            } catch (ssl: SSLException) {
                throw IllegalStateException(
                    "Erreur SSL/TLS avec le portail Stalker lors $contextLabel : ${ssl.message ?: "certificat invalide"}.",
                    ssl
                )
            } catch (io: IOException) {
                lastIo = io
                if (transientAttempts >= MAX_TRANSIENT_ATTEMPTS - 1) break
                transientAttempts++
            }
            delay(retryAfterMillis ?: (400L * transientAttempts).coerceAtMost(MAX_RETRY_AFTER_MS))
        }

        if (lastHttpCode != null) {
            error("Erreur portail Stalker lors $contextLabel (HTTP $lastHttpCode).")
        }
        val ioDetail = when (val io = lastIo) {
            is ConnectException -> "serveur injoignable ou connexion refusée (${io.message ?: "port fermé"})"
            is SocketTimeoutException -> "délai d'attente dépassé (le serveur ne répond pas)"
            else -> io?.message ?: "délai d'attente dépassé"
        }
        throw IllegalStateException(
            "Connexion Stalker impossible lors $contextLabel : $ioDetail",
            lastIo
        )
    }

    private fun responseRetryDelayMillis(header: String?): Long? =
        header?.trim()?.toLongOrNull()?.let { seconds -> (seconds * 1_000L).coerceIn(1_000L, MAX_RETRY_AFTER_MS) }

    private fun normalizeBaseKey(raw: String): String {
        var cleaned = raw.trim().trimEnd('/').lowercase()
        if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) {
            cleaned = "http://$cleaned"
        }
        return cleaned
    }

    private fun resolvePortalEndpointCandidates(raw: String): List<String> {
        var cleaned = raw.trim().trimEnd('/')
        if (!cleaned.startsWith("http://", ignoreCase = true) && !cleaned.startsWith("https://", ignoreCase = true)) {
            cleaned = "http://$cleaned"
        }
        return when {
            cleaned.endsWith("/portal.php", ignoreCase = true) -> listOf(cleaned)
            cleaned.endsWith(".php", ignoreCase = true) -> listOf(cleaned)
            // Keep /c/ segment for classic Ministra/MAG portals.
            cleaned.endsWith("/c", ignoreCase = true) -> listOf("$cleaned/portal.php")
            else -> listOf(
                "$cleaned/portal.php",
                "$cleaned/server/load.php",
                "$cleaned/c/portal.php"
            )
        }
    }

    private fun normalizeMac(mac: String): String {
        return mac.trim().uppercase()
    }

    private fun JsonObject.str(key: String): String? {
        val prim = this[key] as? JsonPrimitive ?: return null
        return prim.contentOrNull
    }
}
