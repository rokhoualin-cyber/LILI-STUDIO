package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.iptv.M3uClient
import com.example.data.iptv.PublicDemoStreams
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.XtreamClient
import com.example.data.local.ChannelEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.Lili8kDatabase
import com.example.data.local.SubscriptionEntity
import com.example.data.local.VodItemEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.model.ChannelSection
import com.example.data.model.PlaybackRequest
import com.example.data.model.SubscriptionDraft
import com.example.data.model.SubscriptionType
import com.example.data.model.VodType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import okhttp3.OkHttpClient
import java.util.Locale
import java.util.concurrent.TimeUnit

data class SubscriptionSyncProgress(
    val isActive: Boolean = false,
    val stageLabel: String = "",
    val channelsLoaded: Int = 0,
    val moviesLoaded: Int = 0,
    val seriesLoaded: Int = 0,
    val liveError: String? = null,
    val moviesError: String? = null,
    val seriesError: String? = null
)

class IptvRepository(
    private val db: Lili8kDatabase,
    private val httpClient: OkHttpClient = defaultHttpClient()
) {

    companion object {
        const val PRESET_SILVERVPN_NAME = "SilverVPN"
        const val PRESET_SILVERVPN_URL = "http://Silvervpn.me:80"
        const val PRESET_SILVERVPN_MAC = "00:1A:79:E9:7F:28"

        val sharedCookieJar = com.example.data.iptv.SessionCookieJar()

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .cookieJar(sharedCookieJar)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    @Volatile
    var preferredUserAgent: String = "LILI8K-Player/1.0 (Android)"

    private val m3uClient = M3uClient(httpClient) { preferredUserAgent }
    private val xtreamClient = XtreamClient(httpClient) { preferredUserAgent }
    private val stalkerClient = StalkerClient(httpClient)

    // Preserve structured concurrency: cancellation must propagate, not become Result.failure.
    private suspend fun <T> resultOf(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (t: Throwable) {
        Result.failure(t)
    }

    val subscriptions: Flow<List<SubscriptionEntity>> = db.subscriptionDao().observeAll()
    val activeSubscription: Flow<SubscriptionEntity?> = db.subscriptionDao().observeActive()
    val allChannels: Flow<List<ChannelEntity>> = db.channelDao().observeAll()
    fun observeHomeChannelPreview(limit: Int): Flow<List<ChannelEntity>> = db.channelDao().observeHomePreview(limit)
    val allVod: Flow<List<VodItemEntity>> = db.vodDao().observeAll()
    val favorites: Flow<List<FavoriteEntity>> = db.favoriteDao().observeAll()
    val watchHistory: Flow<List<WatchHistoryEntity>> = db.watchHistoryDao().observeRecent()

    fun observeChannelsBySection(section: ChannelSection): Flow<List<ChannelEntity>> =
        db.channelDao().observeBySection(section)

    fun observeChannelPreviewBySection(section: ChannelSection, limit: Int): Flow<List<ChannelEntity>> =
        db.channelDao().observePreviewBySection(section, limit)

    fun observeChannelCountBySection(section: ChannelSection): Flow<Int> =
        db.channelDao().observeCountBySection(section)

    fun observeVodByType(type: VodType): Flow<List<VodItemEntity>> =
        db.vodDao().observeByType(type)

    fun observeVodPreviewByType(type: VodType, limit: Int): Flow<List<VodItemEntity>> =
        db.vodDao().observePreviewByType(type, limit)

    fun observeIsFavorite(itemKey: String): Flow<Boolean> =
        db.favoriteDao().observeIsFavorite(itemKey)

    fun observeEpisodes(subscriptionId: Long, seriesExternalId: String): Flow<List<EpisodeEntity>> =
        db.episodeDao().observeEpisodes(subscriptionId, seriesExternalId)

    suspend fun addAndSyncSubscription(draft: SubscriptionDraft): Result<SubscriptionEntity> =
        resultOf {
            val type = draft.resolvedType()
            val previousActiveId = db.subscriptionDao().getActiveOnce()?.id
            val entity = SubscriptionEntity(
                name = draft.name.ifBlank { type.labelFr },
                type = type,
                serverUrl = draft.serverUrl.trim(),
                username = draft.username.trim(),
                password = draft.password.trim(),
                macAddress = draft.macAddress.trim(),
                epgUrl = draft.epgUrl.trim(),
                expirationDate = draft.expirationDate.trim().ifBlank { "Non renseignée" },
                isActive = false,
                status = "Synchronisation..."
            )
            val newId = db.subscriptionDao().insert(entity)
            val inserted = db.subscriptionDao().getById(newId) ?: entity.copy(id = newId)
            // The newest saved subscription becomes active immediately. Previous
            // subscriptions remain stored and can be selected again at any time.
            db.subscriptionDao().setActive(newId)
            try {
                val synced = syncSubscriptionInternal(inserted.copy(isActive = true))
                db.subscriptionDao().setActive(synced.id)
                db.subscriptionDao().getById(synced.id) ?: synced.copy(isActive = true)
            } catch (cancelled: CancellationException) {
                // A cancelled first sync must not leave the newly-added empty
                // subscription replacing a previously working active catalogue.
                db.withTransaction {
                    val pending = inserted.copy(
                        isActive = previousActiveId == null,
                        status = "Synchronisation interrompue"
                    )
                    db.subscriptionDao().update(pending)
                    if (previousActiveId != null) {
                        db.subscriptionDao().setActive(previousActiveId)
                    }
                }
                throw cancelled
            } catch (t: Throwable) {
                // A network/provider response failure is not proof that a subscription
                // is expired. Keep the new entry for retry, but restore the previous
                // active subscription so its already-synced catalogue stays visible.
                if (isConfirmedExpired(t)) {
                    db.withTransaction {
                        db.channelDao().deleteBySubscription(newId)
                        db.vodDao().deleteBySubscription(newId)
                        db.episodeDao().deleteBySubscription(newId)
                        db.subscriptionDao().deleteById(newId)
                        if (previousActiveId != null) {
                            db.subscriptionDao().setActive(previousActiveId)
                        }
                    }
                    throw t
                }
                db.withTransaction {
                    val pending = inserted.copy(
                        isActive = previousActiveId == null,
                        status = "Connexion à vérifier"
                    )
                    db.subscriptionDao().update(pending)
                    if (previousActiveId != null) {
                        db.subscriptionDao().setActive(previousActiveId)
                    }
                }
                // Preserve the new subscription for retry and surface the real
                // provider/network error without displacing the previous catalogue.
                throw t
            }
        }

    suspend fun updateAndSyncSubscription(
        subscriptionId: Long,
        draft: SubscriptionDraft
    ): Result<SubscriptionEntity> = resultOf {
        val existing = db.subscriptionDao().getById(subscriptionId)
            ?: error("Abonnement introuvable.")
        val type = draft.resolvedType()
        val candidate = existing.copy(
            name = draft.name.ifBlank { type.labelFr },
            type = type,
            serverUrl = draft.serverUrl.trim(),
            username = draft.username.trim(),
            password = draft.password.trim(),
            macAddress = draft.macAddress.trim(),
            epgUrl = draft.epgUrl.trim(),
            expirationDate = draft.expirationDate.trim().ifBlank { existing.expirationDate },
            isDemo = false,
            isActive = true,
            status = "Synchronisation..."
        )
        val synced = try {
            syncSubscriptionInternal(candidate)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            if (isConfirmedExpired(t)) throw t
            // Keep the edited connection details and existing cached catalogue.
            // Temporary outages or unsupported server responses must not erase data.
            val pending = candidate.copy(
                isActive = existing.isActive,
                status = "Connexion à vérifier"
            )
            db.subscriptionDao().update(pending)
            // Preserve the edited subscription and cached catalogue, while exposing
            // the actual sync failure to the UI and clearing its loading indicator.
            throw t
        }
        db.subscriptionDao().setActive(synced.id)
        db.subscriptionDao().getById(synced.id) ?: synced
    }

    private fun isConfirmedExpired(error: Throwable): Boolean {
        var current: Throwable? = error
        while (current != null) {
            val message = current.message.orEmpty()
            if (message.contains("Abonnement expiré le", ignoreCase = true) ||
                message.contains("subscription expired on", ignoreCase = true)
            ) return true
            current = current.cause
        }
        return false
    }

    suspend fun syncSubscription(subscriptionId: Long): Result<SubscriptionEntity> = resultOf {
        val sub = db.subscriptionDao().getById(subscriptionId)
            ?: error("Abonnement introuvable.")
        syncSubscriptionInternal(sub)
    }

    private suspend fun syncSubscriptionInternal(sub: SubscriptionEntity): SubscriptionEntity {
        if (sub.isDemo) {
            return loadDemoIntoSubscription(sub)
        }

        when (sub.type) {
            SubscriptionType.XTREAM -> {
                val res = xtreamClient.syncAll(
                    subscriptionId = sub.id,
                    serverUrl = sub.serverUrl,
                    username = sub.username,
                    password = sub.password
                )
                val updated = sub.copy(
                    status = res.account.status,
                    expirationDate = res.account.expirationDate,
                    maxConnections = res.account.maxConnections,
                    lastSyncedAt = System.currentTimeMillis(),
                    channelCount = res.channels.size,
                    movieCount = res.vodItems.count { it.mediaType == VodType.MOVIE },
                    seriesCount = res.vodItems.count { it.mediaType == VodType.SERIES }
                )
                db.withTransaction {
                    db.channelDao().deleteBySubscription(sub.id)
                    db.vodDao().deleteBySubscription(sub.id)
                    db.episodeDao().deleteBySubscription(sub.id)
                    insertChannelsInBatches(res.channels)
                    insertVodInBatches(res.vodItems)
                    db.subscriptionDao().update(updated)
                }
                return updated
            }

            SubscriptionType.M3U, SubscriptionType.M3U8 -> {
                val embeddedXtream = XtreamClient.extractCredentialsFromUrl(sub.serverUrl)
                val res = try {
                    m3uClient.fetchAndParse(
                        subscriptionId = sub.id,
                        rawUrl = sub.serverUrl,
                        subscriptionName = sub.name,
                        preferredUserAgent = preferredUserAgent
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (err: Throwable) {
                    val isProviderBlock = (err is com.example.data.iptv.M3uHttpException &&
                        (err.httpCode == com.example.data.iptv.PlaybackDiagnostics.HTTP_PROVIDER_BLOCKED_884 ||
                            err.httpCode == 403 ||
                            err.httpCode == 404)) ||
                        err.message?.contains("884") == true
                    if (embeddedXtream != null && isProviderBlock) {
                        val upgradedSub = sub.copy(
                            type = SubscriptionType.XTREAM,
                            serverUrl = embeddedXtream.baseUrl,
                            username = embeddedXtream.username,
                            password = embeddedXtream.password
                        )
                        return syncSubscriptionInternal(upgradedSub)
                    }
                    throw err
                }
                val updated = sub.copy(
                    status = "Actif",
                    expirationDate = sub.expirationDate.ifBlank { "Sans expiration" },
                    lastSyncedAt = System.currentTimeMillis(),
                    channelCount = res.channels.size,
                    movieCount = res.vodItems.count { it.mediaType == VodType.MOVIE },
                    seriesCount = res.vodItems.count { it.mediaType == VodType.SERIES }
                )
                db.withTransaction {
                    db.channelDao().deleteBySubscription(sub.id)
                    db.vodDao().deleteBySubscription(sub.id)
                    db.episodeDao().deleteBySubscription(sub.id)
                    insertChannelsInBatches(res.channels)
                    insertVodInBatches(res.vodItems)
                    db.subscriptionDao().update(updated)
                }
                return updated
            }

            SubscriptionType.OTHER -> {
                val saved = sub.copy(
                    status = "Format OTT / STB enregistré - protocole à identifier",
                    expirationDate = sub.expirationDate.ifBlank { "Non renseignée" },
                    lastSyncedAt = System.currentTimeMillis()
                )
                db.subscriptionDao().update(saved)
                return saved
            }

            SubscriptionType.STALKER -> {
                val res = stalkerClient.syncPortal(
                    subscriptionId = sub.id,
                    portalUrl = sub.serverUrl,
                    macAddress = sub.macAddress
                )
                val updated = sub.copy(
                    status = "Connecté (MAC)",
                    expirationDate = sub.expirationDate.ifBlank { "Sans expiration" },
                    lastSyncedAt = System.currentTimeMillis(),
                    channelCount = res.channels.size,
                    movieCount = res.vodItems.count { it.mediaType == VodType.MOVIE },
                    seriesCount = res.vodItems.count { it.mediaType == VodType.SERIES }
                )
                db.withTransaction {
                    db.channelDao().deleteBySubscription(sub.id)
                    db.vodDao().deleteBySubscription(sub.id)
                    db.episodeDao().deleteBySubscription(sub.id)
                    insertChannelsInBatches(res.channels)
                    insertVodInBatches(res.vodItems)
                    db.subscriptionDao().update(updated)
                }
                return updated
            }
        }
    }

    // Split large catalogue writes into safe SQLite batches without imposing a
    // maximum catalogue size. The surrounding Room transaction keeps replacement
    // atomic: old rows are restored if any batch fails.
    private suspend fun insertChannelsInBatches(items: List<ChannelEntity>) {
        // Iterate by range instead of chunked(): chunked() first allocates a
        // second list containing every batch, which is unnecessary for huge playlists.
        for (start in items.indices step 400) {
            val end = minOf(start + 400, items.size)
            db.channelDao().insertAll(items.subList(start, end))
        }
    }

    private suspend fun insertVodInBatches(items: List<VodItemEntity>) {
        for (start in items.indices step 400) {
            val end = minOf(start + 400, items.size)
            db.vodDao().insertAll(items.subList(start, end))
        }
    }

    suspend fun loadPublicDemoCatalog(): SubscriptionEntity {
        val existingDemo = db.subscriptionDao().getAllOnce().firstOrNull { it.isDemo }
        if (existingDemo != null) {
            db.subscriptionDao().setActive(existingDemo.id)
            return loadDemoIntoSubscription(existingDemo.copy(isActive = true))
        }
        val demoEntity = SubscriptionEntity(
            name = "LILI8K Sélection Publique",
            type = SubscriptionType.M3U8,
            serverUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            status = "Flux Ouverts Actifs",
            expirationDate = "Accès Libre",
            maxConnections = 4,
            isActive = true,
            isDemo = true
        )
        val id = db.subscriptionDao().insert(demoEntity)
        db.subscriptionDao().setActive(id)
        return loadDemoIntoSubscription(demoEntity.copy(id = id))
    }

    private suspend fun loadDemoIntoSubscription(sub: SubscriptionEntity): SubscriptionEntity {
        val channels = PublicDemoStreams.buildDemoChannels(sub.id)
        val vod = PublicDemoStreams.buildDemoVod(sub.id)
        val episodes = PublicDemoStreams.buildDemoEpisodes(sub.id)

        val updated = sub.copy(
            status = "Flux Ouverts Actifs",
            lastSyncedAt = System.currentTimeMillis(),
            channelCount = channels.size,
            movieCount = vod.count { it.mediaType == VodType.MOVIE },
            seriesCount = vod.count { it.mediaType == VodType.SERIES }
        )
        db.withTransaction {
            db.channelDao().deleteBySubscription(sub.id)
            db.vodDao().deleteBySubscription(sub.id)
            db.episodeDao().deleteBySubscription(sub.id)
            db.channelDao().insertAll(channels)
            db.vodDao().insertAll(vod)
            db.episodeDao().insertAll(episodes)
            db.subscriptionDao().update(updated)
        }
        return updated
    }

    suspend fun setActiveSubscription(id: Long) {
        db.subscriptionDao().setActive(id)
    }

    /**
     * Adds the SilverVPN Stalker/MAG portal entry once as an independent subscription
     * without overwriting, deleting, or displacing any existing user subscription.
     */
    suspend fun ensurePresetSilverVpnSubscription(): SubscriptionEntity {
        val existingList = db.subscriptionDao().getAllOnce()
        val normalizedTargetUrl = normalizePresetUrl(PRESET_SILVERVPN_URL)
        val normalizedTargetMac = PRESET_SILVERVPN_MAC.trim().uppercase(Locale.ROOT)
        val existing = existingList.firstOrNull { sub ->
            sub.type == SubscriptionType.STALKER &&
                normalizePresetUrl(sub.serverUrl) == normalizedTargetUrl &&
                sub.macAddress.trim().uppercase(Locale.ROOT) == normalizedTargetMac
        }
        if (existing != null) return existing

        val hasActiveSubscription = existingList.any { it.isActive }
        val preset = SubscriptionEntity(
            name = PRESET_SILVERVPN_NAME,
            type = SubscriptionType.STALKER,
            serverUrl = PRESET_SILVERVPN_URL,
            username = "",
            password = "",
            macAddress = PRESET_SILVERVPN_MAC,
            epgUrl = "",
            expirationDate = "Non vérifiée",
            isActive = !hasActiveSubscription,
            isDemo = false,
            status = "Prêt à synchroniser (MAC)"
        )
        val newId = db.subscriptionDao().insert(preset)
        return preset.copy(id = newId)
    }

    private fun normalizePresetUrl(url: String): String {
        val trimmed = url.trim().trimEnd('/').lowercase(Locale.ROOT)
        return trimmed.removeSuffix(":80")
    }

    suspend fun deleteSubscription(id: Long) {
        var deletedTarget: SubscriptionEntity? = null
        var remaining: List<SubscriptionEntity> = emptyList()
        db.withTransaction {
            deletedTarget = db.subscriptionDao().getById(id)
            db.channelDao().deleteBySubscription(id)
            db.vodDao().deleteBySubscription(id)
            db.episodeDao().deleteBySubscription(id)
            db.subscriptionDao().deleteById(id)
            remaining = db.subscriptionDao().getAllOnce()
            if (deletedTarget?.isActive == true) {
                val fallback = remaining.firstOrNull()
                if (fallback != null) {
                    db.subscriptionDao().setActive(fallback.id)
                }
            }
        }
        val target = deletedTarget
        if (target?.type == SubscriptionType.STALKER) {
            val targetUrl = normalizePresetUrl(target.serverUrl)
            val targetMac = target.macAddress.trim().uppercase(Locale.ROOT)
            val stillInUse = remaining.any { sub ->
                sub.type == SubscriptionType.STALKER &&
                    normalizePresetUrl(sub.serverUrl) == targetUrl &&
                    sub.macAddress.trim().uppercase(Locale.ROOT) == targetMac
            }
            if (!stillInUse) {
                stalkerClient.clearSession(target.serverUrl, target.macAddress)
            }
        }
    }

    suspend fun loadEpisodesForSeries(series: VodItemEntity): List<EpisodeEntity> {
        val sub = db.subscriptionDao().getById(series.subscriptionId)
            ?: error("Abonnement associé introuvable.")
        if (sub.isDemo) {
            return PublicDemoStreams.buildDemoEpisodes(sub.id)
                .filter { it.seriesExternalId == series.externalId }
        }
        return when (sub.type) {
            SubscriptionType.XTREAM -> {
                try {
                    val eps = xtreamClient.fetchSeriesEpisodes(
                        subscriptionId = sub.id,
                        serverUrl = sub.serverUrl,
                        username = sub.username,
                        password = sub.password,
                        seriesExternalId = series.externalId
                    )
                    if (eps.isNotEmpty()) {
                        db.withTransaction {
                            db.episodeDao().deleteForSeries(sub.id, series.externalId)
                            db.episodeDao().insertAll(eps)
                        }
                    }
                    eps
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    val cached = db.episodeDao().getEpisodesOnce(sub.id, series.externalId)
                    if (cached.isNotEmpty()) cached else throw t
                }
            }
            SubscriptionType.OTHER -> emptyList()
            SubscriptionType.STALKER -> {
                try {
                    val eps = stalkerClient.fetchSeriesEpisodes(
                        subscriptionId = sub.id,
                        portalUrl = sub.serverUrl,
                        macAddress = sub.macAddress,
                        seriesExternalId = series.externalId,
                        fallbackCmd = series.stalkerCmd
                    )
                    if (eps.isNotEmpty()) {
                        db.withTransaction {
                            db.episodeDao().deleteForSeries(sub.id, series.externalId)
                            db.episodeDao().insertAll(eps)
                        }
                    }
                    eps
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    val cached = db.episodeDao().getEpisodesOnce(sub.id, series.externalId)
                    if (cached.isNotEmpty()) cached else throw t
                }
            }
            SubscriptionType.M3U, SubscriptionType.M3U8 -> {
                if (series.streamUrl.isNotBlank()) {
                    listOf(
                        EpisodeEntity(
                            subscriptionId = sub.id,
                            seriesExternalId = series.externalId,
                            seasonNumber = 1,
                            episodeNumber = 1,
                            title = series.title,
                            streamUrl = series.streamUrl,
                            stillUrl = series.backdropUrl
                        )
                    )
                } else {
                    emptyList()
                }
            }
        }
    }

    suspend fun resolvePlayableUrl(request: PlaybackRequest): String {
        val decodedEpisodeStalkerCmd = StalkerClient.decodeEpisodeCommandUrl(request.streamUrl)
        val stalkerCommand = when {
            !decodedEpisodeStalkerCmd.isNullOrBlank() -> decodedEpisodeStalkerCmd
            request.stalkerCmd.isNotBlank() -> request.stalkerCmd
            else -> ""
        }

        if (stalkerCommand.isNotBlank() && request.subscriptionId > 0L) {
            val sub = db.subscriptionDao().getById(request.subscriptionId)
            if (sub != null && sub.type == SubscriptionType.STALKER) {
                val resolved = stalkerClient.createPlayableLink(
                    portalUrl = sub.serverUrl,
                    macAddress = sub.macAddress,
                    cmd = stalkerCommand,
                    isVod = !request.isLive
                )
                if (!resolved.isNullOrBlank()) return resolved
            }
        }

        val direct = request.streamUrl.trim()
        val lower = direct.lowercase(Locale.ROOT)
        if (lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("rtmp://") ||
            lower.startsWith("udp://") ||
            lower.startsWith("rtp://") ||
            lower.startsWith("srt://")
        ) {
            return direct
        }
        return direct
    }

    suspend fun toggleFavorite(
        itemKey: String,
        itemType: String,
        refId: Long,
        title: String,
        subtitle: String,
        imageUrl: String,
        streamUrl: String,
        isAdult: Boolean,
        currentlyFavorite: Boolean
    ) {
        if (currentlyFavorite) {
            db.favoriteDao().deleteByKey(itemKey)
        } else {
            db.favoriteDao().upsert(
                FavoriteEntity(
                    itemKey = itemKey,
                    itemType = itemType,
                    refId = refId,
                    title = title,
                    subtitle = subtitle,
                    imageUrl = imageUrl,
                    streamUrl = streamUrl,
                    isAdult = isAdult
                )
            )
        }
    }

    suspend fun saveWatchProgress(
        itemKey: String,
        title: String,
        subtitle: String,
        imageUrl: String,
        streamUrl: String,
        itemType: String,
        positionMs: Long,
        durationMs: Long
    ) {
        db.watchHistoryDao().upsert(
            WatchHistoryEntity(
                itemKey = itemKey,
                title = title,
                subtitle = subtitle,
                imageUrl = imageUrl,
                streamUrl = streamUrl,
                itemType = itemType,
                positionMs = positionMs,
                durationMs = durationMs
            )
        )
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
