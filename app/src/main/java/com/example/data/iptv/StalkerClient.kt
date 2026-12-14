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
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder

data class StalkerSyncResult(
    val channels: List<ChannelEntity>,
    val vodItems: List<VodItemEntity>
)

class StalkerClient(private val httpClient: OkHttpClient) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    companion object {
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
        val endpoint = resolvePortalEndpoint(portalUrl)
        val mac = normalizeMac(macAddress)
        val token = handshake(endpoint, mac)

        // Some Ministra/Stalker portals require get_profile to activate the STB session token;
        // treat unsupported empty responses as non-fatal, but surface explicit account blocks.
        verifyProfileNonFatal(endpoint, mac, token)

        val genreMap = runCatching { fetchGenres(endpoint, mac, token) }.getOrDefault(emptyMap())
        val channels = fetchAllChannels(subscriptionId, endpoint, mac, token, genreMap)
        val vod = fetchVodList(subscriptionId, endpoint, mac, token)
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

        val directHttp = trimmedCmd.startsWith("http://", ignoreCase = true) ||
            trimmedCmd.startsWith("https://", ignoreCase = true) ||
            trimmedCmd.startsWith("rtsp://", ignoreCase = true)
        if (directHttp) {
            return@withContext trimmedCmd
        }

        val endpoint = resolvePortalEndpoint(portalUrl)
        val mac = normalizeMac(macAddress)
        val token = handshake(endpoint, mac)
        verifyProfileNonFatal(endpoint, mac, token)

        val type = if (isVod) "vod" else "itv"
        val encodedCmd = URLEncoder.encode(trimmedCmd, "UTF-8")
        val url = "$endpoint?type=$type&action=create_link&cmd=$encodedCmd&series=&forced_storage=0&disable_ad=0&JsHttpRequest=1-xml"
        val responseObj = callStalkerStrict(url, mac, token, contextLabel = "de création du lien Stalker")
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
        val endpoint = resolvePortalEndpoint(portalUrl)
        val mac = normalizeMac(macAddress)
        val token = handshake(endpoint, mac)
        verifyProfileNonFatal(endpoint, mac, token)

        val url = "$endpoint?type=vod&action=get_ordered_list&movie_id=${URLEncoder.encode(seriesExternalId, "UTF-8")}&p=1&JsHttpRequest=1-xml"
        val obj = callStalkerStrict(url, mac, token, contextLabel = "de chargement des épisodes Stalker")
        val js = obj["js"] as? JsonObject
        val data = js?.get("data") as? JsonArray

        if (data != null && data.isNotEmpty()) {
            val directEpisodes = data.mapIndexedNotNull { idx, elem ->
                val ep = elem as? JsonObject ?: return@mapIndexedNotNull null
                val epCmd = ep.str("cmd").orEmpty()
                if (epCmd.isBlank()) return@mapIndexedNotNull null
                val epNum = ep.str("series_number")?.toIntOrNull()
                    ?: ep.str("episode_num")?.toIntOrNull()
                    ?: (idx + 1)
                val seasonNum = ep.str("season_number")?.toIntOrNull() ?: 1
                val title = ep.str("name").orEmpty().ifBlank { "Épisode $epNum" }
                val stripped = stripCommandPrefix(epCmd)
                val storedStream = if (stripped.startsWith("http://", ignoreCase = true) || stripped.startsWith("https://", ignoreCase = true)) {
                    stripped
                } else {
                    encodeEpisodeCommandUrl(epCmd)
                }
                EpisodeEntity(
                    subscriptionId = subscriptionId,
                    seriesExternalId = seriesExternalId,
                    seasonNumber = seasonNum,
                    episodeNumber = epNum,
                    title = title,
                    duration = ep.str("time").orEmpty(),
                    synopsis = ep.str("description").orEmpty(),
                    streamUrl = storedStream,
                    stillUrl = ep.str("screenshot_uri").orEmpty()
                )
            }
            if (directEpisodes.isNotEmpty()) {
                return@withContext directEpisodes.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
            }

            // Handle portals that return seasons first (is_season == "1" or cmd blank with id)
            val seasonResults = mutableListOf<EpisodeEntity>()
            data.forEachIndexed { sIdx, sElem ->
                val seasonObj = sElem as? JsonObject ?: return@forEachIndexed
                val seasonId = seasonObj.str("id") ?: return@forEachIndexed
                val seasonNum = seasonObj.str("season_number")?.toIntOrNull() ?: (sIdx + 1)
                val seasonUrl = "$endpoint?type=vod&action=get_ordered_list&movie_id=${URLEncoder.encode(seriesExternalId, "UTF-8")}&season_id=${URLEncoder.encode(seasonId, "UTF-8")}&p=1&JsHttpRequest=1-xml"
                val seasonResp = runCatching {
                    callStalkerStrict(seasonUrl, mac, token, contextLabel = "de saison Stalker", maxAttempts = 2)
                }.getOrNull() ?: return@forEachIndexed
                val epArr = (seasonResp["js"] as? JsonObject)?.get("data") as? JsonArray ?: return@forEachIndexed
                epArr.forEachIndexed { eIdx, eElem ->
                    val epObj = eElem as? JsonObject ?: return@forEachIndexed
                    val epCmd = epObj.str("cmd").orEmpty()
                    if (epCmd.isBlank()) return@forEachIndexed
                    val epNum = epObj.str("series_number")?.toIntOrNull()
                        ?: epObj.str("episode_num")?.toIntOrNull()
                        ?: (eIdx + 1)
                    val title = epObj.str("name").orEmpty().ifBlank { "Épisode $epNum" }
                    val stripped = stripCommandPrefix(epCmd)
                    val storedStream = if (stripped.startsWith("http://", ignoreCase = true) || stripped.startsWith("https://", ignoreCase = true)) {
                        stripped
                    } else {
                        encodeEpisodeCommandUrl(epCmd)
                    }
                    seasonResults.add(
                        EpisodeEntity(
                            subscriptionId = subscriptionId,
                            seriesExternalId = seriesExternalId,
                            seasonNumber = seasonNum,
                            episodeNumber = epNum,
                            title = title,
                            duration = epObj.str("time").orEmpty(),
                            synopsis = epObj.str("description").orEmpty(),
                            streamUrl = storedStream,
                            stillUrl = epObj.str("screenshot_uri").orEmpty()
                        )
                    )
                }
            }
            if (seasonResults.isNotEmpty()) {
                return@withContext seasonResults.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
            }
        }

        if (fallbackCmd.isNotBlank()) {
            val stripped = stripCommandPrefix(fallbackCmd)
            val storedStream = if (stripped.startsWith("http://", ignoreCase = true) || stripped.startsWith("https://", ignoreCase = true)) {
                stripped
            } else {
                encodeEpisodeCommandUrl(fallbackCmd)
            }
            return@withContext listOf(
                EpisodeEntity(
                    subscriptionId = subscriptionId,
                    seriesExternalId = seriesExternalId,
                    seasonNumber = 1,
                    episodeNumber = 1,
                    title = "Épisode 1",
                    streamUrl = storedStream
                )
            )
        }
        emptyList()
    }

    private suspend fun handshake(endpoint: String, mac: String): String {
        val url = "$endpoint?type=stb&action=handshake&token=&JsHttpRequest=1-xml"
        val obj = callStalkerStrict(url, mac, null, contextLabel = "d'authentification Stalker")
        val js = obj["js"] as? JsonObject
            ?: error("Échec du handshake Stalker : réponse portail invalide ou adresse MAC refusée.")
        val token = js.str("token")?.takeIf { it.isNotBlank() }
            ?: error("Échec du handshake Stalker : jeton d'accès manquant.")
        return token
    }

    private suspend fun verifyProfileNonFatal(endpoint: String, mac: String, token: String) {
        val url = "$endpoint?type=stb&action=get_profile&hd=1&ver=ImageDescription%3A%200.2.18-r14-pub-250&num_banks=2&sn=0000000000000&stb_type=MAG250&client_type=STB&JsHttpRequest=1-xml"
        val profile = try {
            callStalkerStrict(url, mac, token, contextLabel = "profil Stalker", maxAttempts = 1)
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
        val obj = callStalkerStrict(url, mac, token, contextLabel = "des catégories Stalker", maxAttempts = 1)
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
        val url = "$endpoint?type=itv&action=get_all_channels&JsHttpRequest=1-xml"
        val obj = callStalkerStrict(url, mac, token, contextLabel = "de chargement des chaînes Stalker")
        val data = when (val jsElem = obj["js"]) {
            is JsonObject -> jsElem["data"] as? JsonArray
            is JsonArray -> jsElem
            else -> null
        } ?: error("Réponse Stalker invalide lors du chargement des chaînes Live.")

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

    private suspend fun fetchVodList(
        subscriptionId: Long,
        endpoint: String,
        mac: String,
        token: String
    ): List<VodItemEntity> {
        // Ministra/Stalker portals paginate get_ordered_list. A single p=1 request
        // silently hides the rest of a subscriber's VOD catalogue.
        val allItems = linkedMapOf<String, JsonObject>()
        var page = 1
        var expectedTotal: Int? = null
        var pageSize: Int? = null
        val maxPages = 100

        while (page <= maxPages) {
            val url = "$endpoint?type=vod&action=get_ordered_list&p=$page&JsHttpRequest=1-xml"
            val obj = callStalkerStrict(
                url, mac, token,
                contextLabel = "de chargement VOD Stalker (page $page)"
            )
            val jsElem = obj["js"]
            val jsObject = jsElem as? JsonObject
            val data = when (jsElem) {
                is JsonObject -> jsElem["data"] as? JsonArray
                is JsonArray -> jsElem
                else -> null
            } ?: error("Réponse Stalker invalide lors du chargement VOD : liste de contenus absente (page $page).")

            val reportedTotal = jsObject?.str("total_items")?.toIntOrNull()
            val reportedPageSize = jsObject?.str("max_page_items")?.toIntOrNull()
            if (reportedTotal != null && reportedTotal >= 0) expectedTotal = reportedTotal
            if (reportedPageSize != null && reportedPageSize > 0) pageSize = reportedPageSize

            var added = 0
            data.forEach { elem ->
                val item = elem as? JsonObject ?: return@forEach
                val id = item.str("id")?.takeIf { it.isNotBlank() } ?: return@forEach
                if (!allItems.containsKey(id)) {
                    allItems[id] = item
                    added++
                }
            }

            if (data.isEmpty()) break
            val total = expectedTotal
            if (total != null) {
                if (allItems.size >= total) break
            } else {
                val effectivePageSize = pageSize ?: data.size
                if (data.size < effectivePageSize) break
            }
            if (added == 0) break
            page++
        }

        if (page > maxPages) {
            error("Le catalogue VOD Stalker dépasse la limite de sécurité de $maxPages pages.")
        }

        return allItems.values.mapIndexed { idx, item ->
            val id = item.str("id").orEmpty()
            val title = item.str("name").orEmpty().ifBlank { "Film $id" }
            val cmd = item.str("cmd").orEmpty()
            val poster = item.str("screenshot_uri").orEmpty()
            val isSeries = (item.str("is_series") == "1")

            VodItemEntity(
                subscriptionId = subscriptionId,
                externalId = id,
                mediaType = if (isSeries) VodType.SERIES else VodType.MOVIE,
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
        }
    }

    private suspend fun callStalkerStrict(
        url: String,
        mac: String,
        token: String?,
        contextLabel: String,
        maxAttempts: Int = 3
    ): JsonObject {
        var lastIo: IOException? = null
        var lastHttpCode: Int? = null

        for (attempt in 1..maxAttempts) {
            try {
                val builder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3")
                    .header("X-User-Agent", "Model: MAG250; Link: WiFi")
                    .header("Cookie", "mac=$mac; stb_lang=fr; timezone=Europe/Paris")
                if (!token.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $token")
                }

                httpClient.newCall(builder.build()).execute().use { resp ->
                    val code = resp.code
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty().trim()
                        if (body.isEmpty()) {
                            error("Réponse vide du portail Stalker lors $contextLabel.")
                        }
                        val parsed = runCatching { json.parseToJsonElement(body).jsonObject }
                            .getOrElse { error("Réponse Stalker invalide lors $contextLabel (JSON attendu).") }
                        val textError = parsed.str("text")
                        if (!textError.isNullOrBlank() && textError.contains("Authorization failed", ignoreCase = true)) {
                            error("Authentification Stalker refusée ($textError).")
                        }
                        return parsed
                    }
                    lastHttpCode = code
                    if (code in RETRYABLE_HTTP_CODES && attempt < maxAttempts) {
                        // Retry transient server error
                    } else {
                        val detail = when (code) {
                            401, 403 -> "Adresse MAC Stalker refusée ou accès non autorisé (HTTP $code)."
                            404 -> "Portail Stalker introuvable (HTTP 404). Vérifiez l'URL."
                            else -> "Erreur portail Stalker lors $contextLabel (HTTP $code)."
                        }
                        error(detail)
                    }
                }
            } catch (io: IOException) {
                lastIo = io
            }
            if (attempt < maxAttempts) {
                delay(350L * attempt)
            }
        }

        if (lastHttpCode != null) {
            error("Erreur portail Stalker lors $contextLabel (HTTP $lastHttpCode).")
        }
        throw IllegalStateException(
            "Connexion Stalker impossible lors $contextLabel : ${lastIo?.message ?: "délai d'attente dépassé"}",
            lastIo
        )
    }

    private fun resolvePortalEndpoint(raw: String): String {
        var cleaned = raw.trim().trimEnd('/')
        if (!cleaned.startsWith("http://", ignoreCase = true) && !cleaned.startsWith("https://", ignoreCase = true)) {
            cleaned = "http://$cleaned"
        }
        return when {
            cleaned.endsWith("/portal.php", ignoreCase = true) -> cleaned
            cleaned.endsWith(".php", ignoreCase = true) -> cleaned
            // The common MAG portal base is /c/; keep that path segment.
            // Removing it routes requests to the host root and breaks portals
            // that serve their API from /c/portal.php.
            cleaned.endsWith("/c", ignoreCase = true) -> "$cleaned/portal.php"
            else -> "$cleaned/portal.php"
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
