package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChannelEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.Lili8kDatabase
import com.example.data.local.SubscriptionEntity
import com.example.data.local.VodItemEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.model.BufferProfile
import com.example.data.model.ChannelSection
import com.example.data.model.PlaybackRequest
import com.example.data.model.SubscriptionDraft
import com.example.data.model.VodType
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserSettings
import com.example.data.repository.IptvRepository
import android.content.Context
import com.example.data.update.AppUpdateCheckResult
import com.example.data.update.AppUpdateInfo
import com.example.data.update.AppUpdateManager
import com.example.ui.screens.StreamingPlatformSpec
import com.example.ui.theme.PhoneBackdropStyle
import com.example.ui.theme.PhoneColorPreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActivePlaybackState(
    val request: PlaybackRequest,
    val resolvedUrl: String
)

data class Lili8kUiState(
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val focusedBackdropUrl: String? = null,
    val selectedVodDetail: VodItemEntity? = null,
    val seriesEpisodes: List<EpisodeEntity> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val activePlayback: ActivePlaybackState? = null,
    val pendingPinRequest: (() -> Unit)? = null,
    val pinPromptVisible: Boolean = false,
    val showPinSetupDialog: Boolean = false,
    val showAddSubscriptionDialog: Boolean = false,
    val editingSubscription: SubscriptionEntity? = null,
    val showQrOnboardingDialog: Boolean = false,
    val showQrScannerDialog: Boolean = false,
    val shareQrSubscription: SubscriptionEntity? = null,
    val selectedPlatform: StreamingPlatformSpec? = null,
    val availableUpdate: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val updateDownloadProgress: Int? = null
)

class Lili8kViewModel(application: Application) : AndroidViewModel(application) {

    private val database = Lili8kDatabase.getInstance(application)
    private val repository = IptvRepository(database)
    private val preferences = UserPreferencesRepository(application)

    private val _uiState = MutableStateFlow(Lili8kUiState())
    val uiState: StateFlow<Lili8kUiState> = _uiState.asStateFlow()

    private var syncJob: Job? = null

    init {
        viewModelScope.launch {
            runCatching {
                if (!preferences.isSilverVpnSeeded()) {
                    repository.ensurePresetSilverVpnSubscription()
                    preferences.markSilverVpnSeeded()
                }
            }
        }
    }

    val userSettings: StateFlow<UserSettings> = preferences.settingsFlow
        .onEach { settings ->
            repository.preferredUserAgent = settings.userAgent.ifBlank { "LILI8K-Player/1.0 (Android)" }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val subscriptions: StateFlow<List<SubscriptionEntity>> = repository.subscriptions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSubscription: StateFlow<SubscriptionEntity?> = repository.activeSubscription
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Full catalog flows are intentionally not stateIn-cached: StateFlow retains
    // the last (potentially very large) list after a screen is closed.
    val allChannels = repository.allChannels

    val homeChannelsPreview: StateFlow<List<ChannelEntity>> = repository.observeHomeChannelPreview(100)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveChannels = repository.observeChannelsBySection(ChannelSection.LIVE)

    val homeLiveChannels: StateFlow<List<ChannelEntity>> = repository.observeChannelPreviewBySection(ChannelSection.LIVE, 24)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sportChannels = repository.observeChannelsBySection(ChannelSection.SPORT)

    val sportChannelCount: StateFlow<Int> = repository.observeChannelCountBySection(ChannelSection.SPORT)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val replayChannels = repository.observeChannelsBySection(ChannelSection.REPLAY)

    val replayChannelCount: StateFlow<Int> = repository.observeChannelCountBySection(ChannelSection.REPLAY)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val movies = repository.observeVodByType(VodType.MOVIE)

    val seriesList = repository.observeVodByType(VodType.SERIES)

    val homeMovies: StateFlow<List<VodItemEntity>> = repository.observeVodPreviewByType(VodType.MOVIE, 20)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val homeSeries: StateFlow<List<VodItemEntity>> = repository.observeVodPreviewByType(VodType.SERIES, 20)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Build only the six home showcase entries instead of allocating a second
    // combined movie+series list and filtering the entire catalogue on every update.
    val featuredShowcase: StateFlow<List<VodItemEntity>> = combine(homeMovies, homeSeries) { m, s ->
        val featured = ArrayList<VodItemEntity>(6)
        for (item in m) {
            if (item.isFeatured) featured.add(item)
            if (featured.size == 6) break
        }
        if (featured.size < 6) {
            for (item in s) {
                if (item.isFeatured) featured.add(item)
                if (featured.size == 6) break
            }
        }
        if (featured.size == 6) {
            featured
        } else {
            val fallback = ArrayList<VodItemEntity>(6)
            for (item in m) {
                fallback.add(item)
                if (fallback.size == 6) break
            }
            if (fallback.size < 6) {
                for (item in s) {
                    fallback.add(item)
                    if (fallback.size == 6) break
                }
            }
            if (featured.isNotEmpty()) featured else fallback
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<FavoriteEntity>> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteKeys: StateFlow<Set<String>> = combine(favorites) { favs ->
        favs.firstOrNull().orEmpty().map { it.itemKey }.toSet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = repository.watchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setFocusedBackdrop(url: String?) {
        _uiState.update { it.copy(focusedBackdropUrl = url?.takeIf { u -> u.isNotBlank() }) }
    }

    fun clearBanners() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun openAddSubscription(open: Boolean) {
        _uiState.update {
            it.copy(
                showAddSubscriptionDialog = open,
                editingSubscription = if (open) null else it.editingSubscription
            )
        }
    }

    fun openEditSubscription(subscription: SubscriptionEntity) {
        _uiState.update {
            it.copy(
                showAddSubscriptionDialog = true,
                editingSubscription = subscription
            )
        }
    }

    fun selectPlatform(platform: StreamingPlatformSpec?) {
        _uiState.update { it.copy(selectedPlatform = platform) }
    }

    fun openQrOnboarding(open: Boolean) {
        _uiState.update { it.copy(showQrOnboardingDialog = open) }
    }

    fun openQrScanner(open: Boolean) {
        _uiState.update { it.copy(showQrScannerDialog = open) }
    }

    fun openShareSubscriptionQr(subscription: SubscriptionEntity?) {
        _uiState.update { it.copy(shareQrSubscription = subscription) }
    }

    fun openPinSetup(open: Boolean) {
        _uiState.update { it.copy(showPinSetupDialog = open) }
    }

    fun saveSubscription(draft: SubscriptionDraft) {
        val editing = _uiState.value.editingSubscription
        if (editing == null) {
            addSubscription(draft)
            return
        }
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    errorMessage = null,
                    statusMessage = "Mise à jour de ${draft.name.ifBlank { editing.name }}...",
                    showAddSubscriptionDialog = false,
                    editingSubscription = null
                )
            }
            val result = repository.updateAndSyncSubscription(editing.id, draft)
            result.onSuccess { sub ->
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = if (sub.status == "Connexion à vérifier") {
                            "${sub.name} enregistré. Connexion à vérifier ; vos contenus déjà chargés sont conservés."
                        } else {
                            "${sub.name} mis à jour (${sub.channelCount} chaînes, ${sub.movieCount} films, ${sub.seriesCount} séries)."
                        }
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = null,
                        errorMessage = err.message ?: "Échec de mise à jour de l'abonnement."
                    )
                }
            }
        }
    }

    fun addSubscription(draft: SubscriptionDraft) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    errorMessage = null,
                    statusMessage = "Connexion à ${draft.name.ifBlank { draft.serverUrl }}...",
                    showAddSubscriptionDialog = false,
                    editingSubscription = null,
                    showQrOnboardingDialog = false,
                    showQrScannerDialog = false
                )
            }
            val result = repository.addAndSyncSubscription(draft)
            result.onSuccess { sub ->
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = if (sub.status == "Connexion à vérifier") {
                            "${sub.name} enregistré. Connexion à vérifier ; vous pourrez relancer le chargement plus tard."
                        } else {
                            "${sub.name} synchronisé (${sub.channelCount} chaînes, ${sub.movieCount} films, ${sub.seriesCount} séries)."
                        }
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = null,
                        errorMessage = err.message ?: "Échec de synchronisation de l'abonnement."
                    )
                }
            }
        }
    }

    fun syncSubscription(id: Long) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = "Actualisation du catalogue...") }
            repository.syncSubscription(id)
                .onSuccess { sub ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = "${sub.name} actualisé avec succès."
                        )
                    }
                }
                .onFailure { err ->
                    if (err is CancellationException) throw err
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = null,
                            errorMessage = err.message ?: "Erreur lors de l'actualisation."
                        )
                    }
                }
        }
    }

    fun loadPublicDemoCatalog() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, errorMessage = null) }
            runCatching { repository.loadPublicDemoCatalog() }
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = "Flux publics LILI8K activés pour lecture immédiate."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isSyncing = false, errorMessage = err.message)
                    }
                }
        }
    }

    fun setActiveSubscription(id: Long) {
        syncJob?.cancel()
        viewModelScope.launch {
            repository.setActiveSubscription(id)
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    focusedBackdropUrl = null,
                    selectedVodDetail = null,
                    seriesEpisodes = emptyList(),
                    statusMessage = "Abonnement actif sélectionné."
                )
            }
        }
    }

    fun deleteSubscription(id: Long) {
        viewModelScope.launch {
            repository.deleteSubscription(id)
            _uiState.update { it.copy(statusMessage = "Abonnement supprimé.") }
        }
    }

    fun openVodDetail(item: VodItemEntity) {
        guardWithParentalPin(isRestricted = item.isAdult) {
            _uiState.update {
                it.copy(
                    selectedVodDetail = item,
                    seriesEpisodes = emptyList(),
                    isLoadingEpisodes = item.mediaType == VodType.SERIES
                )
            }
            if (item.mediaType == VodType.SERIES) {
                viewModelScope.launch {
                    runCatching { repository.loadEpisodesForSeries(item) }
                        .onSuccess { eps ->
                            _uiState.update {
                                it.copy(
                                    seriesEpisodes = eps,
                                    isLoadingEpisodes = false
                                )
                            }
                        }
                        .onFailure { err ->
                            _uiState.update {
                                it.copy(
                                    seriesEpisodes = emptyList(),
                                    isLoadingEpisodes = false,
                                    errorMessage = err.message ?: "Impossible de charger les épisodes de la série."
                                )
                            }
                        }
                }
            }
        }
    }

    fun closeVodDetail() {
        _uiState.update { it.copy(selectedVodDetail = null, seriesEpisodes = emptyList()) }
    }

    fun playChannel(channel: ChannelEntity) {
        val request = PlaybackRequest(
            itemKey = "CH_${channel.id}",
            title = channel.name,
            subtitle = channel.currentProgram.ifBlank { channel.category },
            streamUrl = channel.streamUrl,
            imageUrl = channel.logoUrl,
            isLive = channel.section != ChannelSection.REPLAY,
            section = channel.section.name,
            subscriptionId = channel.subscriptionId,
            stalkerCmd = channel.stalkerCmd,
            isAdult = channel.isAdult
        )
        startPlayback(request)
    }

    fun playVodItem(item: VodItemEntity) {
        val request = PlaybackRequest(
            itemKey = "VOD_${item.id}",
            title = item.title,
            subtitle = listOfNotNull(
                item.year.takeIf { it.isNotBlank() },
                item.genre.takeIf { it.isNotBlank() }
            ).joinToString(" • "),
            streamUrl = item.streamUrl,
            imageUrl = item.posterUrl,
            isLive = false,
            section = item.mediaType.name,
            subscriptionId = item.subscriptionId,
            stalkerCmd = item.stalkerCmd,
            isAdult = item.isAdult
        )
        startPlayback(request)
    }

    fun playEpisode(series: VodItemEntity, episode: EpisodeEntity) {
        val request = PlaybackRequest(
            itemKey = "EP_${episode.id}",
            title = "${series.title} • S${episode.seasonNumber}E${episode.episodeNumber}",
            subtitle = episode.title,
            streamUrl = episode.streamUrl,
            imageUrl = episode.stillUrl.ifBlank { series.posterUrl },
            isLive = false,
            section = "SERIES",
            subscriptionId = series.subscriptionId,
            isAdult = series.isAdult
        )
        startPlayback(request)
    }

    fun playFromHistory(entry: WatchHistoryEntity) {
        val request = PlaybackRequest(
            itemKey = entry.itemKey,
            title = entry.title,
            subtitle = entry.subtitle,
            streamUrl = entry.streamUrl,
            imageUrl = entry.imageUrl,
            isLive = entry.itemType == "LIVE" || entry.itemType == "SPORT",
            section = entry.itemType
        )
        startPlayback(request)
    }

    fun playFromFavorite(fav: FavoriteEntity) {
        val request = PlaybackRequest(
            itemKey = fav.itemKey,
            title = fav.title,
            subtitle = fav.subtitle,
            streamUrl = fav.streamUrl,
            imageUrl = fav.imageUrl,
            isLive = fav.itemType == "CHANNEL",
            section = fav.itemType,
            isAdult = fav.isAdult
        )
        startPlayback(request)
    }

    fun startPlayback(request: PlaybackRequest) {
        guardWithParentalPin(isRestricted = request.isAdult) {
            viewModelScope.launch {
                runCatching { repository.resolvePlayableUrl(request) }
                    .onSuccess { resolved ->
                        if (resolved.isBlank()) {
                            _uiState.update {
                                it.copy(errorMessage = "Lien de lecture indisponible pour ${request.title}.")
                            }
                            return@launch
                        }
                        _uiState.update {
                            it.copy(
                                selectedVodDetail = null,
                                activePlayback = ActivePlaybackState(request = request, resolvedUrl = resolved)
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                errorMessage = err.message ?: "Impossible de résoudre le flux de lecture pour ${request.title}."
                            )
                        }
                    }
            }
        }
    }

    fun retryActivePlayback() {
        val current = _uiState.value.activePlayback ?: return
        startPlayback(current.request)
    }

    fun stopPlayback() {
        _uiState.update { it.copy(activePlayback = null) }
    }

    fun saveWatchProgress(request: PlaybackRequest, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            repository.saveWatchProgress(
                itemKey = request.itemKey,
                title = request.title,
                subtitle = request.subtitle,
                imageUrl = request.imageUrl,
                streamUrl = request.streamUrl,
                itemType = request.section,
                positionMs = positionMs,
                durationMs = durationMs
            )
        }
    }

    fun toggleFavoriteChannel(channel: ChannelEntity) {
        val key = "CH_${channel.id}"
        val isFav = favoriteKeys.value.contains(key)
        viewModelScope.launch {
            repository.toggleFavorite(
                itemKey = key,
                itemType = "CHANNEL",
                refId = channel.id,
                title = channel.name,
                subtitle = channel.category,
                imageUrl = channel.logoUrl,
                streamUrl = channel.streamUrl,
                isAdult = channel.isAdult,
                currentlyFavorite = isFav
            )
        }
    }

    fun toggleFavoriteVod(item: VodItemEntity) {
        val key = "VOD_${item.id}"
        val isFav = favoriteKeys.value.contains(key)
        viewModelScope.launch {
            repository.toggleFavorite(
                itemKey = key,
                itemType = item.mediaType.name,
                refId = item.id,
                title = item.title,
                subtitle = item.genre.ifBlank { item.category },
                imageUrl = item.posterUrl,
                streamUrl = item.streamUrl,
                isAdult = item.isAdult,
                currentlyFavorite = isFav
            )
        }
    }

    fun toggleFavoritePlayback(request: PlaybackRequest) {
        val isFav = favoriteKeys.value.contains(request.itemKey)
        viewModelScope.launch {
            repository.toggleFavorite(
                itemKey = request.itemKey,
                itemType = if (request.isLive) "CHANNEL" else request.section,
                refId = 0L,
                title = request.title,
                subtitle = request.subtitle,
                imageUrl = request.imageUrl,
                streamUrl = request.streamUrl,
                isAdult = request.isAdult,
                currentlyFavorite = isFav
            )
        }
    }

    fun removeFavorite(itemKey: String) {
        viewModelScope.launch {
            repository.toggleFavorite(
                itemKey = itemKey,
                itemType = "CHANNEL",
                refId = 0L,
                title = "",
                subtitle = "",
                imageUrl = "",
                streamUrl = "",
                isAdult = false,
                currentlyFavorite = true
            )
        }
    }

    // Parental PIN Controls (applies strictly to 18+/restricted content; Settings guarded separately)
    fun guardWithParentalPin(isRestricted: Boolean, onAuthorized: () -> Unit) {
        val settings = userSettings.value
        val needsPin = isRestricted && settings.parentalEnabled && settings.hasParentalPin && settings.lockAdultContent
        if (!needsPin) {
            onAuthorized()
        } else {
            _uiState.update {
                it.copy(
                    pinPromptVisible = true,
                    pendingPinRequest = onAuthorized
                )
            }
        }
    }

    fun requestSettingsAccess(onAuthorized: () -> Unit) {
        val settings = userSettings.value
        if (settings.parentalEnabled && settings.hasParentalPin && settings.lockSettings) {
            _uiState.update {
                it.copy(
                    pinPromptVisible = true,
                    pendingPinRequest = onAuthorized
                )
            }
        } else {
            onAuthorized()
        }
    }

    fun submitParentalPinCheck(pin: String): Boolean {
        val valid = preferences.verifyPin(pin, userSettings.value.parentalPinHash)
        if (valid) {
            val pending = _uiState.value.pendingPinRequest
            _uiState.update { it.copy(pinPromptVisible = false, pendingPinRequest = null) }
            pending?.invoke()
        }
        return valid
    }

    fun dismissPinPrompt() {
        _uiState.update { it.copy(pinPromptVisible = false, pendingPinRequest = null) }
    }

    fun saveParentalPin(pin: String) {
        viewModelScope.launch {
            preferences.setParentalPin(pin)
            _uiState.update {
                it.copy(
                    showPinSetupDialog = false,
                    statusMessage = "Code PIN parental enregistré et activé."
                )
            }
        }
    }

    fun setParentalEnabled(enabled: Boolean) {
        if (!enabled && userSettings.value.hasParentalPin) {
            _uiState.update {
                it.copy(
                    pinPromptVisible = true,
                    pendingPinRequest = {
                        viewModelScope.launch { preferences.setParentalEnabled(false) }
                    }
                )
            }
        } else if (enabled && !userSettings.value.hasParentalPin) {
            _uiState.update { it.copy(showPinSetupDialog = true) }
        } else {
            viewModelScope.launch { preferences.setParentalEnabled(enabled) }
        }
    }

    fun setLockAdultContent(locked: Boolean) {
        viewModelScope.launch { preferences.setLockAdultContent(locked) }
    }

    fun setLockSettings(locked: Boolean) {
        viewModelScope.launch { preferences.setLockSettings(locked) }
    }

    fun clearParentalPin() {
        _uiState.update {
            it.copy(
                pinPromptVisible = true,
                pendingPinRequest = {
                    viewModelScope.launch {
                        preferences.clearParentalPin()
                        _uiState.update { s -> s.copy(statusMessage = "Contrôle parental désactivé.") }
                    }
                }
            )
        }
    }

    fun setBackdropRotationSeconds(seconds: Int) {
        viewModelScope.launch { preferences.setBackdropRotationSeconds(seconds) }
    }

    fun setPhoneColorPreset(preset: PhoneColorPreset) {
        viewModelScope.launch { preferences.setPhoneColorPreset(preset) }
    }

    fun setPhoneBackdropStyle(style: PhoneBackdropStyle) {
        viewModelScope.launch { preferences.setPhoneBackdropStyle(style) }
    }

    fun setPhoneBackdropRotationSeconds(seconds: Int) {
        viewModelScope.launch { preferences.setPhoneBackdropRotationSeconds(seconds) }
    }

    fun setBackdropMotionEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setBackdropMotionEnabled(enabled) }
    }

    fun setSectionFixedBackdrop(sectionKey: String, backdropIndex: Int?) {
        viewModelScope.launch { preferences.setSectionFixedBackdrop(sectionKey, backdropIndex) }
    }

    fun setBufferProfile(profile: BufferProfile) {
        viewModelScope.launch { preferences.setBufferProfile(profile) }
    }

    fun setHardwareDecoding(enabled: Boolean) {
        viewModelScope.launch { preferences.setHardwareDecoding(enabled) }
    }

    fun setUserAgent(userAgent: String) {
        viewModelScope.launch { preferences.setUserAgent(userAgent) }
    }

    fun setIslamicCity(city: String, country: String) {
        viewModelScope.launch { preferences.setIslamicCity(city, country) }
    }

    fun setRamadanAlerts(iftar: Boolean, suhoor: Boolean, prayer: Boolean) {
        viewModelScope.launch { preferences.setRamadanAlerts(iftar, suhoor, prayer) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoCheckUpdates(enabled) }
    }

    fun setUpdateFeedUrl(url: String) {
        viewModelScope.launch { preferences.setUpdateFeedUrl(url) }
    }

    fun checkForUpdates(manual: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true) }
            val result = AppUpdateManager.checkForUpdates(userSettings.value.updateFeedUrl)
            when (result) {
                is AppUpdateCheckResult.UpdateAvailable -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = result.info,
                            statusMessage = "Mise à jour ${result.info.versionName} disponible."
                        )
                    }
                }
                AppUpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            statusMessage = if (manual) "LILI8K est déjà à jour." else it.statusMessage
                        )
                    }
                }
                is AppUpdateCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            errorMessage = if (manual) result.message else it.errorMessage
                        )
                    }
                }
            }
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val info = _uiState.value.availableUpdate ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(updateDownloadProgress = 0, errorMessage = null) }
            AppUpdateManager.downloadAndTriggerInstall(
                context = context,
                downloadUrl = info.downloadUrl,
                onProgress = { pct ->
                    _uiState.update { it.copy(updateDownloadProgress = pct) }
                }
            ).onSuccess { msg ->
                _uiState.update {
                    it.copy(
                        updateDownloadProgress = null,
                        availableUpdate = null,
                        statusMessage = msg
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        updateDownloadProgress = null,
                        errorMessage = err.message ?: "Échec du téléchargement de la mise à jour."
                    )
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(availableUpdate = null, updateDownloadProgress = null) }
    }
}
