package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.ChannelSection
import com.example.data.model.SubscriptionDraft
import com.example.ui.components.CinematicBackdropLayer
import com.example.ui.components.Lili8kLogo
import com.example.ui.components.LiliBackdrops
import com.example.ui.components.TopSystemStatusPill
import com.example.ui.components.liliFocusableCard
import com.example.ui.dialogs.AddSubscriptionDialog
import com.example.ui.dialogs.ParentalPinPromptDialog
import com.example.ui.dialogs.ParentalPinSetupDialog
import com.example.ui.dialogs.QrOnboardingDialog
import com.example.ui.dialogs.QrScannerDialog
import com.example.ui.dialogs.ShareSubscriptionQrDialog
import com.example.ui.dialogs.UpdateAvailableDialog
import com.example.ui.navigation.LiliNavTab
import com.example.ui.navigation.LiliRoute
import com.example.ui.player.LiliAudioPlayerController
import com.example.ui.player.LiliVideoPlayerScreen
import com.example.ui.screens.AccueilScreen
import com.example.ui.screens.ActualitesScreen
import com.example.ui.screens.CinemaDiscoveryScreen
import com.example.ui.screens.CultureScreen
import com.example.ui.screens.DocumentairesScreen
import com.example.ui.screens.FamilleScreen
import com.example.ui.screens.FavorisScreen
import com.example.ui.screens.IslamQuranScreen
import com.example.ui.screens.JeuxScreen
import com.example.ui.screens.KidsScreen
import com.example.ui.screens.LiveAndChannelsScreen
import com.example.ui.screens.LivresScreen
import com.example.ui.screens.MusiqueRadioScreen
import com.example.ui.screens.ParametresScreen
import com.example.ui.screens.PlatformDetailDialog
import com.example.ui.screens.RamadanScreen
import com.example.ui.screens.SportScreen
import com.example.ui.screens.VodCatalogScreen
import com.example.ui.screens.VodDetailDialog
import com.example.ui.theme.Lili8kTheme
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.resolveDeviceType
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Lili8kApp(
    incomingSubscriptionDraft: SubscriptionDraft? = null,
    onConsumeIncomingDraft: () -> Unit = {},
    viewModel: Lili8kViewModel = viewModel()
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val deviceType = remember(context, configuration.smallestScreenWidthDp) {
        resolveDeviceType(context, configuration.smallestScreenWidthDp)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val activeSubscription by viewModel.activeSubscription.collectAsStateWithLifecycle()
    val homeChannelsPreview by viewModel.homeChannelsPreview.collectAsStateWithLifecycle()
    val homeLiveChannels by viewModel.homeLiveChannels.collectAsStateWithLifecycle()
    val sportChannelCount by viewModel.sportChannelCount.collectAsStateWithLifecycle()
    val replayChannelCount by viewModel.replayChannelCount.collectAsStateWithLifecycle()
    val homeMovies by viewModel.homeMovies.collectAsStateWithLifecycle()
    val homeSeries by viewModel.homeSeries.collectAsStateWithLifecycle()
    val featuredShowcase by viewModel.featuredShowcase.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val favoriteKeys by viewModel.favoriteKeys.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val audioScope = rememberCoroutineScope()
    val audioController = remember(context, audioScope) {
        LiliAudioPlayerController(context, audioScope)
    }
    DisposableEffect(audioController) {
        onDispose { audioController.release() }
    }

    LaunchedEffect(incomingSubscriptionDraft) {
        if (incomingSubscriptionDraft != null) {
            viewModel.addSubscription(incomingSubscriptionDraft)
            onConsumeIncomingDraft()
        }
    }

    LaunchedEffect(userSettings.autoCheckUpdates) {
        if (userSettings.autoCheckUpdates) {
            viewModel.checkForUpdates(manual = false)
        }
    }

    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        if (uiState.statusMessage != null || uiState.errorMessage != null) {
            delay(5000L)
            viewModel.clearBanners()
        }
    }

    Lili8kTheme(
        deviceType = deviceType,
        phoneColorPreset = userSettings.phoneColorPreset
    ) {
        val palette = LiliTheme.colors
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination
        var showPhoneMenuSheet by remember { mutableStateOf(false) }
        var showIntroLogo by remember { mutableStateOf(true) }

        LaunchedEffect(Unit) {
            delay(1800L)
            showIntroLogo = false
        }

        fun navigateToTab(tab: LiliNavTab) {
            val doNavigate = {
                viewModel.setFocusedBackdrop(null)
                viewModel.updateSearchQuery("")
                navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            if (tab == LiliNavTab.PARAMETRES) {
                viewModel.requestSettingsAccess { doNavigate() }
            } else {
                doNavigate()
            }
        }

        val currentTab = remember(currentDestination) {
            LiliNavTab.entries.firstOrNull { tab ->
                currentDestination?.hasRoute(tab.route::class) == true
            } ?: LiliNavTab.ACCUEIL
        }

        Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
            CinematicBackdropLayer(
                overrideBackdropUrl = uiState.focusedBackdropUrl,
                rotationIntervalSeconds = if (deviceType == LiliDeviceType.PHONE) {
                    userSettings.phoneBackdropRotationSeconds
                } else {
                    userSettings.backdropRotationSeconds
                },
                phoneBackdropStyle = userSettings.phoneBackdropStyle,
                motionEnabled = userSettings.backdropMotionEnabled,
                fixedBackdropIndex = userSettings.sectionFixedBackdrops[currentTab.name]
                    ?: LiliBackdrops.sectionDefaultBackdropIndex(currentTab.name),
                customBackdropUri = userSettings.customBackdropUri
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isTv = deviceType == LiliDeviceType.ANDROID_TV
                val isTabletWide = !isTv && maxWidth >= 720.dp
                val isWideContent = isTv || isTabletWide

                Row(modifier = Modifier.fillMaxSize()) {
                    // Tablet & Wide-Landscape Navigation Rail
                    if (isTabletWide) {
                        LiliNavigationRail(
                            currentTab = currentTab,
                            onSelectTab = ::navigateToTab,
                            onOpenQr = { viewModel.openQrOnboarding(true) }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        if (isTv) {
                            // Dedicated Android TV Cinematic Floating Top Bar with Clock & Wi-Fi
                            LiliTvTopBar(
                                currentTab = currentTab,
                                onSelectTab = ::navigateToTab,
                                onOpenQr = { viewModel.openQrOnboarding(true) },
                                onAddSubscription = { viewModel.openAddSubscription(true) }
                            )
                        } else if (isTabletWide) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .padding(horizontal = 28.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TopSystemStatusPill(compact = false)
                            }
                        } else {
                            // Bespoke Touch Top Header — Logo + Live Clock/Wi-Fi + quick medallions
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Lili8kLogo(emblemSize = 28.dp, fontSize = 18.sp, showTagline = false)
                                    TopSystemStatusPill(compact = true)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PhoneHeaderPillAction(
                                        icon = Icons.Rounded.Favorite,
                                        contentDescription = "Favoris",
                                        tint = if (currentTab == LiliNavTab.FAVORIS) palette.primary else palette.textPrimary,
                                        isActive = currentTab == LiliNavTab.FAVORIS,
                                        testTag = LiliNavTab.FAVORIS.testTag,
                                        onClick = { navigateToTab(LiliNavTab.FAVORIS) }
                                    )
                                    PhoneHeaderPillAction(
                                        icon = Icons.Rounded.QrCode2,
                                        contentDescription = "QR Code",
                                        tint = palette.primary,
                                        isActive = false,
                                        testTag = "topbar_qr_button",
                                        onClick = { viewModel.openQrOnboarding(true) }
                                    )
                                    PhoneHeaderPillAction(
                                        icon = Icons.Rounded.Add,
                                        contentDescription = "Ajouter abonnement",
                                        tint = palette.textPrimary,
                                        isActive = false,
                                        testTag = "topbar_add_button",
                                        onClick = { viewModel.openAddSubscription(true) }
                                    )
                                    PhoneHeaderPillAction(
                                        icon = Icons.Rounded.Settings,
                                        contentDescription = "Paramètres",
                                        tint = if (currentTab == LiliNavTab.PARAMETRES) palette.primary else palette.textPrimary,
                                        isActive = currentTab == LiliNavTab.PARAMETRES,
                                        testTag = LiliNavTab.PARAMETRES.testTag,
                                        onClick = { navigateToTab(LiliNavTab.PARAMETRES) }
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = uiState.isSyncing || uiState.statusMessage != null || uiState.errorMessage != null,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            val isError = uiState.errorMessage != null
                            Surface(
                                color = if (isError) palette.liveBadge.copy(alpha = 0.9f) else palette.surface.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, if (isError) palette.liveBadge else palette.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = if (isWideContent) 40.dp else 16.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (uiState.isSyncing) {
                                        CircularProgressIndicator(
                                            color = palette.primary,
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                    Text(
                                        text = uiState.errorMessage ?: uiState.statusMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isError) palette.textPrimary else palette.successBadge,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(
                                        onClick = { viewModel.clearBanners() },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .then(
                                    if (isTabletWide) Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                                    else Modifier
                                )
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = LiliRoute.Accueil,
                                enterTransition = { fadeIn() },
                                exitTransition = { fadeOut() }
                            ) {
                                composable<LiliRoute.Accueil> {
                                    AccueilScreen(
                                        activeSubscription = activeSubscription,
                                        featuredVod = featuredShowcase,
                                        liveChannels = homeLiveChannels,
                                        allChannels = homeChannelsPreview,
                                        sportCount = sportChannelCount,
                                        replayCount = replayChannelCount,
                                        movies = homeMovies,
                                        series = homeSeries,
                                        watchHistory = watchHistory,
                                        parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                                        isWideLayout = isWideContent,
                                        onPlayVod = { viewModel.playVodItem(it) },
                                        onOpenVodDetail = { viewModel.openVodDetail(it) },
                                        onPlayChannel = { viewModel.playChannel(it) },
                                        onPlayHistory = { viewModel.playFromHistory(it) },
                                        onFocusBackdrop = { viewModel.setFocusedBackdrop(it) },
                                        onSelectPlatform = { viewModel.selectPlatform(it) },
                                        onNavigateTab = ::navigateToTab,
                                        onAddSubscription = { viewModel.openAddSubscription(true) },
                                        onOpenQrOnboarding = { viewModel.openQrOnboarding(true) },
                                        onLoadPublicDemo = { viewModel.loadPublicDemoCatalog() },
                                        onNavigateToLive = { navigateToTab(LiliNavTab.LIVE_TV) },
                                        onNavigateToMovies = { navigateToTab(LiliNavTab.FILMS) },
                                        onNavigateToSeries = { navigateToTab(LiliNavTab.SERIES) },
                                        onNavigateToSport = { navigateToTab(LiliNavTab.SPORT) },
                                        onNavigateToReplay = { navigateToTab(LiliNavTab.REPLAY) },
                                        onNavigateToFavoris = { navigateToTab(LiliNavTab.FAVORIS) }
                                    )
                                }

                                composable<LiliRoute.LiveTv> {
                                    val liveChannels by viewModel.liveChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                                    LiveAndChannelsScreen(
                                        title = "Live TV",
                                        subtitle = "Chaînes en direct haute définition et zapping instantané.",
                                        channels = liveChannels,
                                        favoriteKeys = favoriteKeys,
                                        parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                                        searchQuery = uiState.searchQuery,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onPlayChannel = viewModel::playChannel,
                                        onToggleFavorite = viewModel::toggleFavoriteChannel,
                                        onAddSubscription = { viewModel.openAddSubscription(true) },
                                        isWideLayout = isWideContent,
                                        quickSwitchTabs = listOf(
                                            "Live TV" to { navigateToTab(LiliNavTab.LIVE_TV) },
                                            "Sport" to { navigateToTab(LiliNavTab.SPORT) },
                                            "Replay" to { navigateToTab(LiliNavTab.REPLAY) }
                                        )
                                    )
                                }

                                composable<LiliRoute.Films> {
                                    val movies by viewModel.movies.collectAsStateWithLifecycle(initialValue = emptyList())
                                    VodCatalogScreen(
                                        title = "Films",
                                        subtitle = "Cinéma 4K & 8K à la demande avec affiches et fiches détaillées.",
                                        items = movies,
                                        parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                                        searchQuery = uiState.searchQuery,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onOpenDetail = viewModel::openVodDetail,
                                        onFocusBackdrop = viewModel::setFocusedBackdrop,
                                        onAddSubscription = { viewModel.openAddSubscription(true) },
                                        isWideLayout = isWideContent
                                    )
                                }

                                composable<LiliRoute.Series> {
                                    val seriesList by viewModel.seriesList.collectAsStateWithLifecycle(initialValue = emptyList())
                                    VodCatalogScreen(
                                        title = "Séries",
                                        subtitle = "Saisons et épisodes organisés pour le grand écran.",
                                        items = seriesList,
                                        parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                                        searchQuery = uiState.searchQuery,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onOpenDetail = viewModel::openVodDetail,
                                        onFocusBackdrop = viewModel::setFocusedBackdrop,
                                        onAddSubscription = { viewModel.openAddSubscription(true) },
                                        isWideLayout = isWideContent
                                    )
                                }

                                composable<LiliRoute.Kids> {
                                    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val movies by viewModel.movies.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val seriesList by viewModel.seriesList.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val allVod = movies + seriesList
                                    KidsScreen(
                                        allChannels = allChannels,
                                        allVod = allVod,
                                        favoriteKeys = favoriteKeys,
                                        isWideLayout = isWideContent,
                                        onPlayChannel = viewModel::playChannel,
                                        onToggleFavoriteChannel = viewModel::toggleFavoriteChannel,
                                        onOpenVodDetail = viewModel::openVodDetail,
                                        onAddSubscription = { viewModel.openAddSubscription(true) }
                                    )
                                }

                                composable<LiliRoute.Sport> {
                                    val sportChannels by viewModel.sportChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val movies by viewModel.movies.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val seriesList by viewModel.seriesList.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val allVod = movies + seriesList
                                    SportScreen(
                                        sportChannels = sportChannels,
                                        vodItems = allVod,
                                        favoriteKeys = favoriteKeys,
                                        parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                                        isWideLayout = isWideContent,
                                        onPlayChannel = viewModel::playChannel,
                                        onToggleFavorite = viewModel::toggleFavoriteChannel,
                                        onOpenVodDetail = viewModel::openVodDetail,
                                        onAddSubscription = { viewModel.openAddSubscription(true) }
                                    )
                                }

                                composable<LiliRoute.Replay> {
                                    val replayChannels by viewModel.replayChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                                    LiveAndChannelsScreen(
                                        title = "Replay",
                                        subtitle = "Programmes en rattrapage et rediffusions TV.",
                                        channels = replayChannels,
                                        favoriteKeys = favoriteKeys,
                                        parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                                        searchQuery = uiState.searchQuery,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onPlayChannel = viewModel::playChannel,
                                        onToggleFavorite = viewModel::toggleFavoriteChannel,
                                        onAddSubscription = { viewModel.openAddSubscription(true) },
                                        isWideLayout = isWideContent,
                                        quickSwitchTabs = listOf(
                                            "Live TV" to { navigateToTab(LiliNavTab.LIVE_TV) },
                                            "Sport" to { navigateToTab(LiliNavTab.SPORT) },
                                            "Replay" to { navigateToTab(LiliNavTab.REPLAY) }
                                        )
                                    )
                                }

                                composable<LiliRoute.Documentaires> {
                                    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val movies by viewModel.movies.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val seriesList by viewModel.seriesList.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val allVod = movies + seriesList
                                    DocumentairesScreen(
                                        allChannels = allChannels,
                                        allVod = allVod,
                                        favoriteKeys = favoriteKeys,
                                        parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                                        isWideLayout = isWideContent,
                                        onPlayChannel = viewModel::playChannel,
                                        onToggleFavorite = viewModel::toggleFavoriteChannel,
                                        onOpenVodDetail = viewModel::openVodDetail,
                                        onAddSubscription = { viewModel.openAddSubscription(true) }
                                    )
                                }

                                composable<LiliRoute.Cinema> {
                                    val movies by viewModel.movies.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val seriesList by viewModel.seriesList.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val allVod = movies + seriesList
                                    CinemaDiscoveryScreen(
                                        allVod = allVod,
                                        isWideLayout = isWideContent,
                                        onOpenVodDetail = viewModel::openVodDetail
                                    )
                                }

                                composable<LiliRoute.Culture> {
                                    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                                    CultureScreen(
                                        allChannels = allChannels,
                                        favoriteKeys = favoriteKeys,
                                        parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                                        isWideLayout = isWideContent,
                                        onPlayChannel = viewModel::playChannel,
                                        onToggleFavoriteChannel = viewModel::toggleFavoriteChannel
                                    )
                                }

                                composable<LiliRoute.Livres> {
                                    LivresScreen(isWideLayout = isWideContent)
                                }

                                composable<LiliRoute.Musique> {
                                    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                                    MusiqueRadioScreen(
                                        allChannels = allChannels,
                                        audioController = audioController,
                                        isWideLayout = isWideContent
                                    )
                                }

                                composable<LiliRoute.Actualites> {
                                    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                                    ActualitesScreen(
                                        allChannels = allChannels,
                                        favoriteKeys = favoriteKeys,
                                        parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                                        isWideLayout = isWideContent,
                                        onPlayChannel = viewModel::playChannel,
                                        onToggleFavoriteChannel = viewModel::toggleFavoriteChannel
                                    )
                                }

                                composable<LiliRoute.Jeux> {
                                    JeuxScreen(isWideLayout = isWideContent)
                                }

                                composable<LiliRoute.Famille> {
                                    val movies by viewModel.movies.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val seriesList by viewModel.seriesList.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val allVod = movies + seriesList
                                    FamilleScreen(
                                        allVod = allVod,
                                        watchHistory = watchHistory,
                                        favorites = favorites,
                                        parentalEnabled = userSettings.parentalEnabled,
                                        isWideLayout = isWideContent,
                                        onOpenVodDetail = viewModel::openVodDetail,
                                        onPlayHistory = viewModel::playFromHistory,
                                        onPlayFavorite = viewModel::playFromFavorite,
                                        onOpenKids = { navigateToTab(LiliNavTab.KIDS) },
                                        onOpenSettings = { navigateToTab(LiliNavTab.PARAMETRES) }
                                    )
                                }

                                composable<LiliRoute.Islam> {
                                    IslamQuranScreen(
                                        selectedCityName = userSettings.selectedCity,
                                        audioController = audioController,
                                        isWideLayout = isWideContent,
                                        onSelectCity = { city -> viewModel.setIslamicCity(city.city, city.country) }
                                    )
                                }

                                composable<LiliRoute.Ramadan> {
                                    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val movies by viewModel.movies.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val seriesList by viewModel.seriesList.collectAsStateWithLifecycle(initialValue = emptyList())
                                    val allVod = movies + seriesList
                                    RamadanScreen(
                                        userSettings = userSettings,
                                        allChannels = allChannels,
                                        allVod = allVod,
                                        favoriteKeys = favoriteKeys,
                                        parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                                        isWideLayout = isWideContent,
                                        onSelectCity = { city -> viewModel.setIslamicCity(city.city, city.country) },
                                        onUpdateRamadanAlerts = viewModel::setRamadanAlerts,
                                        onOpenQuran = { navigateToTab(LiliNavTab.ISLAM) },
                                        onPlayChannel = viewModel::playChannel,
                                        onToggleFavoriteChannel = viewModel::toggleFavoriteChannel
                                    )
                                }

                                composable<LiliRoute.Favoris> {
                                    FavorisScreen(
                                        favorites = favorites,
                                        onPlayFavorite = viewModel::playFromFavorite,
                                        onRemoveFavorite = viewModel::removeFavorite,
                                        isWideLayout = isWideContent
                                    )
                                }

                                composable<LiliRoute.Parametres> {
                                    ParametresScreen(
                                        subscriptions = subscriptions,
                                        userSettings = userSettings,
                                        isWideLayout = isWideContent,
                                        isCheckingUpdate = uiState.isCheckingUpdate,
                                        onAddSubscription = { viewModel.openAddSubscription(true) },
                                        onEditSubscription = viewModel::openEditSubscription,
                                        onOpenQrOnboarding = { viewModel.openQrOnboarding(true) },
                                        onOpenQrScanner = { viewModel.openQrScanner(true) },
                                        onLoadPublicDemo = { viewModel.loadPublicDemoCatalog() },
                                        onSyncSubscription = viewModel::syncSubscription,
                                        onSetActiveSubscription = viewModel::setActiveSubscription,
                                        onShareSubscriptionQr = { viewModel.openShareSubscriptionQr(it) },
                                        onDeleteSubscription = viewModel::deleteSubscription,
                                        onToggleParentalEnabled = viewModel::setParentalEnabled,
                                        onOpenPinSetup = { viewModel.openPinSetup(true) },
                                        onClearParentalPin = viewModel::clearParentalPin,
                                        onToggleLockAdult = viewModel::setLockAdultContent,
                                        onToggleLockSettings = viewModel::setLockSettings,
                                        onSetBackdropInterval = viewModel::setBackdropRotationSeconds,
                                        onSetPhoneBackdropInterval = viewModel::setPhoneBackdropRotationSeconds,
                                        onSetPhoneColorPreset = viewModel::setPhoneColorPreset,
                                        onSetPhoneBackdropStyle = viewModel::setPhoneBackdropStyle,
                                        onSetBufferProfile = viewModel::setBufferProfile,
                                        onToggleHardwareDecoding = viewModel::setHardwareDecoding,
                                        onToggleAutoUpdates = viewModel::setAutoCheckUpdates,
                                        onCheckUpdates = { viewModel.checkForUpdates(manual = true) },
                                        onSetSectionFixedBackdrop = viewModel::setSectionFixedBackdrop,
                                        onSetBackdropMotionEnabled = viewModel::setBackdropMotionEnabled
                                    )
                                }
                            }
                        }

                        // Phone Touch Bottom Navigation Bar — Frosted Luxury Dock
                        if (!isWideContent) {
                            val phoneBottomTabs = listOf(
                                LiliNavTab.ACCUEIL,
                                LiliNavTab.LIVE_TV,
                                LiliNavTab.FILMS,
                                LiliNavTab.SERIES
                            )
                            val isPlusActive = currentTab !in phoneBottomTabs
                            Surface(
                                color = palette.surface.copy(alpha = 0.84f),
                                border = BorderStroke(
                                    width = 0.8.dp,
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            palette.borderSubtle.copy(alpha = 0.25f),
                                            palette.primary.copy(alpha = 0.65f),
                                            palette.borderSubtle.copy(alpha = 0.25f)
                                        )
                                    )
                                ),
                                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                            ) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    phoneBottomTabs.forEach { tab ->
                                        val selected = tab == currentTab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateToTab(tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = tab.icon,
                                                    contentDescription = tab.labelFr
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.labelFr,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = palette.background,
                                                selectedTextColor = palette.primary,
                                                indicatorColor = palette.primary,
                                                unselectedIconColor = palette.textSecondary,
                                                unselectedTextColor = palette.textSecondary
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }

                                    NavigationBarItem(
                                        selected = isPlusActive || showPhoneMenuSheet,
                                        onClick = { showPhoneMenuSheet = true },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Apps,
                                                contentDescription = "Explorer"
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Explorer",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = palette.background,
                                            selectedTextColor = palette.primary,
                                            indicatorColor = palette.primary,
                                            unselectedIconColor = palette.textSecondary,
                                            unselectedTextColor = palette.textSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_phone_explorer")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showPhoneMenuSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showPhoneMenuSheet = false },
                    containerColor = palette.surface,
                    contentColor = palette.textPrimary
                ) {
                    val extraTabs = LiliNavTab.entries.filterNot {
                        it in listOf(
                            LiliNavTab.ACCUEIL,
                            LiliNavTab.LIVE_TV,
                            LiliNavTab.FILMS,
                            LiliNavTab.SERIES
                        )
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                text = "Explorer LILI8K",
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.primary
                            )
                        }

                        items(extraTabs.chunked(2)) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { tab ->
                                    val selected = tab == currentTab
                                    Surface(
                                        color = if (selected) palette.primary else palette.surfaceGlass,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, if (selected) palette.primary else palette.borderSubtle),
                                        modifier = Modifier
                                            .weight(1f)
                                            .liliFocusableCard(
                                                shape = RoundedCornerShape(14.dp),
                                                onClick = {
                                                    showPhoneMenuSheet = false
                                                    navigateToTab(tab)
                                                }
                                            )
                                            .testTag("sheet_${tab.testTag}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = tab.labelFr,
                                                tint = if (selected) palette.background else palette.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = tab.labelFr,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) palette.background else palette.primarySoft,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = palette.surfaceGlass,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier
                                        .weight(1f)
                                        .liliFocusableCard(
                                            shape = RoundedCornerShape(14.dp),
                                            onClick = {
                                                showPhoneMenuSheet = false
                                                viewModel.openQrOnboarding(true)
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = palette.primary)
                                        Text("QR Mobile", style = MaterialTheme.typography.labelLarge, color = palette.primarySoft)
                                    }
                                }
                                Surface(
                                    color = palette.surfaceGlass,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier
                                        .weight(1f)
                                        .liliFocusableCard(
                                            shape = RoundedCornerShape(14.dp),
                                            onClick = {
                                                showPhoneMenuSheet = false
                                                viewModel.openAddSubscription(true)
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.primary)
                                        Text("Abonnement", style = MaterialTheme.typography.labelLarge, color = palette.primarySoft)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Streaming Platform Detail Modal
            uiState.selectedPlatform?.let { platform ->
                val allChannels by viewModel.allChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                val movies by viewModel.movies.collectAsStateWithLifecycle(initialValue = emptyList())
                val seriesList by viewModel.seriesList.collectAsStateWithLifecycle(initialValue = emptyList())
                val allVod = movies + seriesList
                PlatformDetailDialog(
                    platform = platform,
                    allVod = allVod,
                    allChannels = allChannels,
                    favoriteKeys = favoriteKeys,
                    parentalLockedAdult = userSettings.parentalEnabled && userSettings.lockAdultContent,
                    onDismiss = { viewModel.selectPlatform(null) },
                    onOpenVodDetail = {
                        viewModel.selectPlatform(null)
                        viewModel.openVodDetail(it)
                    },
                    onPlayChannel = {
                        viewModel.selectPlatform(null)
                        viewModel.playChannel(it)
                    },
                    onToggleFavoriteChannel = viewModel::toggleFavoriteChannel,
                    onAddSubscription = {
                        viewModel.selectPlatform(null)
                        viewModel.openAddSubscription(true)
                    }
                )
            }

            // Movie / Series Detail Modal
            uiState.selectedVodDetail?.let { detailItem ->
                VodDetailDialog(
                    item = detailItem,
                    episodes = uiState.seriesEpisodes,
                    isLoadingEpisodes = uiState.isLoadingEpisodes,
                    isFavorite = favoriteKeys.contains("VOD_${detailItem.id}"),
                    onDismiss = viewModel::closeVodDetail,
                    onPlayMovie = viewModel::playVodItem,
                    onPlayEpisode = viewModel::playEpisode,
                    onToggleFavorite = viewModel::toggleFavoriteVod
                )
            }

            // Fullscreen ExoPlayer Overlay (unchanged)
            uiState.activePlayback?.let { playback ->
                val allChannels by viewModel.allChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                BackHandler {
                    viewModel.stopPlayback()
                }
                val zappingList = remember(allChannels, playback.request.section) {
                    when (playback.request.section) {
                        ChannelSection.SPORT.name -> allChannels.filter { it.section == ChannelSection.SPORT }
                        ChannelSection.REPLAY.name -> allChannels.filter { it.section == ChannelSection.REPLAY }
                        ChannelSection.LIVE.name -> allChannels.filter { it.section == ChannelSection.LIVE }
                        else -> emptyList()
                    }
                }
                LiliVideoPlayerScreen(
                    request = playback.request,
                    resolvedUrl = playback.resolvedUrl,
                    channelsForZapping = zappingList,
                    isFavorite = favoriteKeys.contains(playback.request.itemKey),
                    bufferProfile = userSettings.bufferProfile,
                    userAgent = userSettings.userAgent,
                    onBack = viewModel::stopPlayback,
                    onToggleFavorite = { viewModel.toggleFavoritePlayback(playback.request) },
                    onZapChannel = viewModel::playChannel,
                    onSaveProgress = { pos, dur ->
                        viewModel.saveWatchProgress(playback.request, pos, dur)
                    },
                    onRetryResolve = viewModel::retryActivePlayback
                )
            }

            if (uiState.showAddSubscriptionDialog) {
                AddSubscriptionDialog(
                    initialSubscription = uiState.editingSubscription,
                    onDismiss = { viewModel.openAddSubscription(false) },
                    onSubmit = viewModel::saveSubscription
                )
            }

            if (uiState.showQrOnboardingDialog) {
                QrOnboardingDialog(
                    onDismiss = { viewModel.openQrOnboarding(false) },
                    onSubscriptionReceived = viewModel::addSubscription
                )
            }

            if (uiState.showQrScannerDialog) {
                QrScannerDialog(
                    onDismiss = { viewModel.openQrScanner(false) },
                    onSubscriptionScanned = viewModel::addSubscription
                )
            }

            uiState.shareQrSubscription?.let { sub ->
                ShareSubscriptionQrDialog(
                    subscription = sub,
                    onDismiss = { viewModel.openShareSubscriptionQr(null) }
                )
            }

            if (uiState.pinPromptVisible) {
                ParentalPinPromptDialog(
                    onVerifyPin = viewModel::submitParentalPinCheck,
                    onDismiss = viewModel::dismissPinPrompt
                )
            }

            if (uiState.showPinSetupDialog) {
                ParentalPinSetupDialog(
                    onSavePin = viewModel::saveParentalPin,
                    onDismiss = { viewModel.openPinSetup(false) }
                )
            }

            uiState.availableUpdate?.let { updateInfo ->
                UpdateAvailableDialog(
                    updateInfo = updateInfo,
                    downloadProgress = uiState.updateDownloadProgress,
                    onDismiss = viewModel::dismissUpdateDialog,
                    onInstallNow = { viewModel.downloadAndInstallUpdate(context) }
                )
            }

            AnimatedVisibility(
                visible = showIntroLogo,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF04120F)),
                    contentAlignment = Alignment.Center
                ) {
                    Lili8kLogo(
                        emblemSize = 112.dp,
                        fontSize = 46.sp,
                        showTagline = true
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneHeaderPillAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LiliTheme.colors
    Surface(
        color = if (isActive) palette.primary.copy(alpha = 0.18f) else palette.surfaceGlass.copy(alpha = 0.72f),
        shape = CircleShape,
        border = BorderStroke(
            width = if (isActive) 1.2.dp else 0.8.dp,
            color = if (isActive) palette.primary else palette.borderSubtle.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .size(48.dp)
            .liliFocusableCard(
                shape = CircleShape,
                focusedScale = 1.04f,
                unfocusedBorderColor = Color.Transparent,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun LiliTvTopBar(
    currentTab: LiliNavTab,
    onSelectTab: (LiliNavTab) -> Unit,
    onOpenQr: () -> Unit,
    onAddSubscription: () -> Unit
) {
    val palette = LiliTheme.colors
    Surface(
        color = palette.surface.copy(alpha = 0.68f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    palette.primary.copy(alpha = 0.65f),
                    palette.borderSubtle.copy(alpha = 0.35f),
                    palette.secondaryLight.copy(alpha = 0.45f)
                )
            )
        ),
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 36.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Lili8kLogo(emblemSize = 30.dp, fontSize = 18.sp, showTagline = false)

            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(LiliNavTab.entries, key = { it.name }) { tab ->
                    val selected = tab == currentTab
                    Surface(
                        color = if (selected) palette.primary else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .liliFocusableCard(
                                shape = RoundedCornerShape(10.dp),
                                focusedScale = 1.05f,
                                unfocusedBorderColor = if (selected) palette.primary else Color.Transparent,
                                onClick = { onSelectTab(tab) }
                            )
                            .testTag(tab.testTag)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.labelFr,
                                tint = if (selected) palette.background else palette.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tab.labelFr,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) palette.background else palette.primarySoft,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TopSystemStatusPill(compact = false)

                Surface(
                    color = palette.surfaceGlass,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .liliFocusableCard(
                            shape = RoundedCornerShape(12.dp),
                            focusedScale = 1.06f,
                            onClick = onOpenQr
                        )
                        .testTag("rail_qr_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = "QR Mobile", tint = palette.primary, modifier = Modifier.size(17.dp))
                        Text("QR", style = MaterialTheme.typography.labelMedium, color = palette.primarySoft)
                    }
                }

                Surface(
                    color = palette.surfaceGlass,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .liliFocusableCard(
                            shape = RoundedCornerShape(12.dp),
                            focusedScale = 1.06f,
                            onClick = onAddSubscription
                        )
                        .testTag("topbar_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Ajouter abonnement",
                        tint = palette.primary,
                        modifier = Modifier.padding(8.dp).size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiliNavigationRail(
    currentTab: LiliNavTab,
    onSelectTab: (LiliNavTab) -> Unit,
    onOpenQr: () -> Unit
) {
    val palette = LiliTheme.colors
    Surface(
        color = palette.surface.copy(alpha = 0.84f),
        border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(204.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Lili8kLogo(
                emblemSize = 32.dp,
                fontSize = 20.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
            )

            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(LiliNavTab.entries, key = { it.name }) { tab ->
                    val selected = tab == currentTab
                    Surface(
                        color = if (selected) palette.primary else Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .liliFocusableCard(
                                shape = RoundedCornerShape(14.dp),
                                focusedScale = 1.03f,
                                unfocusedBorderColor = if (selected) palette.primary else Color.Transparent,
                                onClick = { onSelectTab(tab) }
                            )
                            .testTag(tab.testTag)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.labelFr,
                                tint = if (selected) palette.background else palette.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tab.labelFr,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) palette.background else palette.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Surface(
                color = palette.surfaceGlass,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .liliFocusableCard(
                        shape = RoundedCornerShape(14.dp),
                        onClick = onOpenQr
                    )
                    .testTag("rail_qr_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = palette.primary)
                    Text(
                        text = "QR Mobile",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}
