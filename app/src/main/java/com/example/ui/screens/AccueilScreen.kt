package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.VodItemEntity
import com.example.data.local.WatchHistoryEntity
import com.example.ui.components.CinemaPosterCard
import com.example.ui.components.LiliBackdrops
import com.example.ui.components.liliFocusableCard
import com.example.ui.navigation.LiliNavTab
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType

@Composable
fun AccueilScreen(
    activeSubscription: SubscriptionEntity?,
    featuredVod: List<VodItemEntity>,
    liveChannels: List<ChannelEntity>,
    allChannels: List<ChannelEntity>,
    sportCount: Int,
    replayCount: Int,
    movies: List<VodItemEntity>,
    series: List<VodItemEntity>,
    watchHistory: List<WatchHistoryEntity>,
    parentalLockedAdult: Boolean,
    isWideLayout: Boolean,
    onPlayVod: (VodItemEntity) -> Unit,
    onOpenVodDetail: (VodItemEntity) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onPlayHistory: (WatchHistoryEntity) -> Unit,
    onFocusBackdrop: (String?) -> Unit,
    onSelectPlatform: (StreamingPlatformSpec) -> Unit,
    onNavigateTab: (LiliNavTab) -> Unit,
    onAddSubscription: () -> Unit,
    onOpenQrOnboarding: () -> Unit,
    onLoadPublicDemo: () -> Unit,
    onNavigateToLive: () -> Unit,
    onNavigateToMovies: () -> Unit,
    onNavigateToSeries: () -> Unit,
    onNavigateToSport: () -> Unit,
    onNavigateToReplay: () -> Unit,
    onNavigateToFavoris: () -> Unit
) {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val isTv = deviceType == LiliDeviceType.ANDROID_TV
    val heroItem = featuredVod.firstOrNull()
    val horizontalPad = when {
        isTv -> 40.dp
        isWideLayout -> 28.dp
        else -> 16.dp
    }
    val allVod = remember(movies, series) { movies + series }
    val popularMovies = remember(movies) {
        movies.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }.ifEmpty { movies }
    }
    val popularSeries = remember(series) {
        series.sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }.ifEmpty { series }
    }
    val trendingItems = remember(featuredVod, movies, series) {
        (featuredVod + movies.take(6) + series.take(6)).distinctBy { it.id }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizontalPad,
            end = horizontalPad,
            top = if (isTv) 18.dp else 10.dp,
            bottom = if (isWideLayout) 44.dp else 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (isTv) 32.dp else 22.dp)
    ) {
        // 1. Cinematic Featured Hero Stage (TV asymmetric stage vs Phone touch hero)
        item {
            if (isWideLayout) {
                WideCinemaHeroStage(
                    heroItem = heroItem,
                    isTv = isTv,
                    onPlayVod = onPlayVod,
                    onOpenVodDetail = onOpenVodDetail,
                    onAddSubscription = onAddSubscription,
                    onOpenQrOnboarding = onOpenQrOnboarding,
                    onLoadPublicDemo = onLoadPublicDemo
                )
            } else {
                PhoneCinemaHeroStage(
                    heroItem = heroItem,
                    onPlayVod = onPlayVod,
                    onOpenVodDetail = onOpenVodDetail,
                    onAddSubscription = onAddSubscription,
                    onOpenQrOnboarding = onOpenQrOnboarding,
                    onLoadPublicDemo = onLoadPublicDemo
                )
            }
        }

        // 2. Quick Univers Hub (All LILI8K Sections)
        item {
            val hubTabs = listOf(
                LiliNavTab.LIVE_TV to "${liveChannels.size} chaînes",
                LiliNavTab.FILMS to "${movies.size} films",
                LiliNavTab.SERIES to "${series.size} séries",
                LiliNavTab.KIDS to "Enfants",
                LiliNavTab.SPORT to "$sportCount direct",
                LiliNavTab.REPLAY to "$replayCount replay",
                LiliNavTab.DOCUMENTAIRES to "Savoir & Docs",
                LiliNavTab.CINEMA to "Découverte",
                LiliNavTab.CULTURE to "Patrimoine",
                LiliNavTab.LIVRES to "Livres",
                LiliNavTab.MUSIQUE to "Radio & Audio",
                LiliNavTab.ACTUALITES to "Info Live",
                LiliNavTab.JEUX to "Quiz TV",
                LiliNavTab.FAMILLE to "Espace Famille",
                LiliNavTab.ISLAM to "Coran & Qibla",
                LiliNavTab.RAMADAN to "Imsakiyah",
                LiliNavTab.FAVORIS to "Ma sélection"
            )
            val hubEntries = hubTabs.map { (tab, sub) ->
                UniversHubEntry(
                    title = tab.labelFr,
                    subtitle = sub,
                    icon = tab.icon,
                    onClick = {
                        when (tab) {
                            LiliNavTab.LIVE_TV -> onNavigateToLive()
                            LiliNavTab.FILMS -> onNavigateToMovies()
                            LiliNavTab.SERIES -> onNavigateToSeries()
                            LiliNavTab.SPORT -> onNavigateToSport()
                            LiliNavTab.REPLAY -> onNavigateToReplay()
                            LiliNavTab.FAVORIS -> onNavigateToFavoris()
                            else -> onNavigateTab(tab)
                        }
                    }
                )
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 16.dp else 10.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(hubEntries, key = { it.title }) { entry ->
                    Surface(
                        color = palette.surfaceGlass,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .width(if (isTv) 196.dp else 138.dp)
                            .liliFocusableCard(
                                shape = RoundedCornerShape(16.dp),
                                focusedScale = if (isTv) 1.06f else 1.02f,
                                onClick = entry.onClick
                            )
                            .testTag("hub_${entry.title}")
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = if (isTv) 16.dp else 12.dp,
                                vertical = if (isTv) 15.dp else 11.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = palette.primary.copy(alpha = 0.16f),
                                shape = CircleShape,
                                modifier = Modifier.size(if (isTv) 42.dp else 34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = entry.icon,
                                        contentDescription = entry.title,
                                        tint = palette.primary,
                                        modifier = Modifier.size(if (isTv) 22.dp else 18.dp)
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = entry.title,
                                    style = if (isTv) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                                    color = palette.primarySoft,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2b. Streaming Platforms Row
        item {
            StreamingPlatformsRow(
                isTv = isTv,
                vodItems = allVod,
                channels = allChannels,
                onSelectPlatform = onSelectPlatform
            )
        }

        // 3. Continue Watching
        if (watchHistory.isNotEmpty()) {
            item {
                SectionHeaderRow(title = "Reprendre la lecture")
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(watchHistory, key = { it.itemKey }) { entry ->
                        Surface(
                            color = palette.surfaceGlass,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(if (isTv) 260.dp else 210.dp)
                                .liliFocusableCard(
                                    shape = RoundedCornerShape(16.dp),
                                    onClick = { onPlayHistory(entry) }
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = entry.itemType,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.primary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Reprendre",
                                        tint = palette.primary
                                    )
                                }
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (entry.durationMs > 0L) {
                                    val progress = (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0.05f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .background(palette.textPrimary.copy(alpha = 0.2f), RoundedCornerShape(2.dp))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(progress)
                                                .height(3.dp)
                                                .background(palette.primary, RoundedCornerShape(2.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. DERNIERS FILMS
        item {
            SectionHeaderRow(
                title = "DERNIERS FILMS",
                actionLabel = "Tous les films",
                onAction = onNavigateToMovies
            )
            Spacer(Modifier.height(10.dp))
            if (movies.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    items(movies.take(15), key = { "latest_m_${it.id}" }) { movie ->
                        CinemaPosterCard(
                            item = movie,
                            isLocked = parentalLockedAdult && movie.isAdult,
                            width = if (isTv) 176.dp else 138.dp,
                            onFocused = { onFocusBackdrop(movie.backdropUrl.ifBlank { movie.posterUrl }) },
                            onClick = { onOpenVodDetail(movie) }
                        )
                    }
                }
            } else {
                HomeEmptyRowHint(
                    text = "Aucun film synchronisé — connectez un abonnement ou chargez le flux démo.",
                    onAction = onAddSubscription
                )
            }
        }

        // 5. DERNIÈRES SÉRIES
        item {
            SectionHeaderRow(
                title = "DERNIÈRES SÉRIES",
                actionLabel = "Toutes les séries",
                onAction = onNavigateToSeries
            )
            Spacer(Modifier.height(10.dp))
            if (series.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    items(series.take(15), key = { "latest_s_${it.id}" }) { show ->
                        CinemaPosterCard(
                            item = show,
                            isLocked = parentalLockedAdult && show.isAdult,
                            width = if (isTv) 176.dp else 138.dp,
                            onFocused = { onFocusBackdrop(show.backdropUrl.ifBlank { show.posterUrl }) },
                            onClick = { onOpenVodDetail(show) }
                        )
                    }
                }
            } else {
                HomeEmptyRowHint(
                    text = "Aucune série disponible dans la source active.",
                    onAction = onAddSubscription
                )
            }
        }

        // 6. FILMS POPULAIRES
        if (popularMovies.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "FILMS POPULAIRES",
                    actionLabel = "Explorer",
                    onAction = onNavigateToMovies
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    items(popularMovies.take(15), key = { "pop_m_${it.id}" }) { movie ->
                        CinemaPosterCard(
                            item = movie,
                            isLocked = parentalLockedAdult && movie.isAdult,
                            width = if (isTv) 176.dp else 138.dp,
                            onFocused = { onFocusBackdrop(movie.backdropUrl.ifBlank { movie.posterUrl }) },
                            onClick = { onOpenVodDetail(movie) }
                        )
                    }
                }
            }
        }

        // 7. SÉRIES POPULAIRES
        if (popularSeries.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "SÉRIES POPULAIRES",
                    actionLabel = "Explorer",
                    onAction = onNavigateToSeries
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    items(popularSeries.take(15), key = { "pop_s_${it.id}" }) { show ->
                        CinemaPosterCard(
                            item = show,
                            isLocked = parentalLockedAdult && show.isAdult,
                            width = if (isTv) 176.dp else 138.dp,
                            onFocused = { onFocusBackdrop(show.backdropUrl.ifBlank { show.posterUrl }) },
                            onClick = { onOpenVodDetail(show) }
                        )
                    }
                }
            }
        }

        // 8. TRENDING NOW
        if (trendingItems.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "TRENDING NOW",
                    actionLabel = "Découverte",
                    onAction = { onNavigateTab(LiliNavTab.CINEMA) }
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    items(trendingItems.take(15), key = { "trend_${it.id}" }) { vod ->
                        CinemaPosterCard(
                            item = vod,
                            isLocked = parentalLockedAdult && vod.isAdult,
                            width = if (isTv) 176.dp else 138.dp,
                            onFocused = { onFocusBackdrop(vod.backdropUrl.ifBlank { vod.posterUrl }) },
                            onClick = { onOpenVodDetail(vod) }
                        )
                    }
                }
            }
        }

        // 9. LIVE TV
        item {
            SectionHeaderRow(
                title = "LIVE TV",
                actionLabel = "Tout voir",
                onAction = onNavigateToLive
            )
            Spacer(Modifier.height(10.dp))
            if (liveChannels.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(liveChannels.take(12), key = { "live_spot_${it.id}" }) { channel ->
                        Surface(
                            color = palette.surfaceGlass,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(if (isTv) 264.dp else 212.dp)
                                .liliFocusableCard(
                                    shape = RoundedCornerShape(16.dp),
                                    onClick = { onPlayChannel(channel) }
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                palette.surface.copy(alpha = 0.88f),
                                                palette.background.copy(alpha = 0.80f)
                                            )
                                        )
                                    )
                                    .padding(15.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(color = palette.liveBadge, shape = RoundedCornerShape(6.dp)) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .background(palette.textPrimary, CircleShape)
                                                )
                                                Text(
                                                    text = "DIRECT",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.textPrimary
                                                )
                                            }
                                        }
                                        Text(
                                            text = channel.qualityBadge,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.primary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.LiveTv,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primarySoft,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = channel.currentProgram.ifBlank { channel.category },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                HomeEmptyRowHint(
                    text = "Aucune chaîne Live TV disponible — ajoutez un abonnement Xtream, M3U ou Stalker.",
                    onAction = onAddSubscription
                )
            }
        }

        // 7. Active Subscription Status Strip
        if (activeSubscription != null) {
            item {
                Surface(
                    color = palette.surfaceGlass,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = activeSubscription.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${activeSubscription.type.labelFr} • ${activeSubscription.channelCount} chaînes • ${activeSubscription.movieCount} films",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                        Surface(
                            color = palette.primary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = activeSubscription.status,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class UniversHubEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun WideCinemaHeroStage(
    heroItem: VodItemEntity?,
    isTv: Boolean,
    onPlayVod: (VodItemEntity) -> Unit,
    onOpenVodDetail: (VodItemEntity) -> Unit,
    onAddSubscription: () -> Unit,
    onOpenQrOnboarding: () -> Unit,
    onLoadPublicDemo: () -> Unit
) {
    val palette = LiliTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isTv) 16.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (heroItem != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = palette.primary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "À LA UNE  •  ${heroItem.qualityBadge}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primarySoft,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.dp)
                        )
                    }
                    if (heroItem.rating.isNotBlank()) {
                        Surface(
                            color = palette.surfaceGlass.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(0.8.dp, palette.borderSubtle.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = palette.primary, modifier = Modifier.size(15.dp))
                                Text(heroItem.rating, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                            }
                        }
                    }
                }

                Text(
                    text = heroItem.title,
                    style = MaterialTheme.typography.displayLarge,
                    color = palette.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val meta = listOfNotNull(
                    heroItem.year.takeIf { it.isNotBlank() },
                    heroItem.duration.takeIf { it.isNotBlank() },
                    heroItem.genre.takeIf { it.isNotBlank() }
                ).joinToString("  •  ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primarySoft
                    )
                }

                if (heroItem.synopsis.isNotBlank()) {
                    Text(
                        text = heroItem.synopsis,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 600.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = palette.primary,
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .liliFocusableCard(
                                shape = RoundedCornerShape(99.dp),
                                focusedScale = if (isTv) 1.07f else 1.03f,
                                unfocusedBorderColor = palette.primarySoft.copy(alpha = 0.6f),
                                onClick = {
                                    if (heroItem.streamUrl.isNotBlank()) onPlayVod(heroItem)
                                    else onOpenVodDetail(heroItem)
                                }
                            )
                            .testTag("hero_watch_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.background)
                            Text("Regarder", style = MaterialTheme.typography.labelLarge, color = palette.background, fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        color = palette.surfaceGlass.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .liliFocusableCard(
                                shape = RoundedCornerShape(99.dp),
                                focusedScale = if (isTv) 1.07f else 1.03f,
                                unfocusedBorderColor = palette.borderSubtle.copy(alpha = 0.45f),
                                onClick = { onOpenVodDetail(heroItem) }
                            )
                            .testTag("hero_detail_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.primary)
                            Text("Détails", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                        }
                    }
                }
            } else {
                Surface(
                    color = palette.primary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "ATELIER CINÉMA PRIVÉ  •  8K HDR",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primarySoft,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }

                Text(
                    text = "Votre salon IPTV d'exception",
                    style = MaterialTheme.typography.displayLarge,
                    color = palette.primary
                )

                Text(
                    text = "Connectez Xtream Codes, M3U, M3U8 ou Portail Stalker en quelques secondes sur grand écran ou via votre téléphone.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textSecondary,
                    modifier = Modifier.widthIn(max = 580.dp)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        color = palette.primary,
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .liliFocusableCard(
                                shape = RoundedCornerShape(99.dp),
                                focusedScale = if (isTv) 1.06f else 1.03f,
                                unfocusedBorderColor = palette.primarySoft.copy(alpha = 0.6f),
                                onClick = onAddSubscription
                            )
                            .testTag("home_add_subscription_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.background)
                            Text("Abonnement", style = MaterialTheme.typography.labelLarge, color = palette.background, fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        color = palette.surfaceGlass.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .liliFocusableCard(
                                shape = RoundedCornerShape(99.dp),
                                focusedScale = if (isTv) 1.06f else 1.03f,
                                unfocusedBorderColor = palette.borderSubtle.copy(alpha = 0.45f),
                                onClick = onOpenQrOnboarding
                            )
                            .testTag("home_qr_onboarding_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = palette.primary)
                            Text("QR Mobile", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                        }
                    }

                    Surface(
                        color = palette.surfaceGlass.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .liliFocusableCard(
                                shape = RoundedCornerShape(99.dp),
                                focusedScale = if (isTv) 1.06f else 1.03f,
                                unfocusedBorderColor = palette.primary.copy(alpha = 0.45f),
                                onClick = onLoadPublicDemo
                            )
                            .testTag("home_load_demo_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.primary)
                            Text("Flux Démo", style = MaterialTheme.typography.labelLarge, color = palette.primarySoft)
                        }
                    }
                }
            }
        }

        if (heroItem != null) {
            Surface(
                color = palette.surfaceCard,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .width(if (isTv) 224.dp else 188.dp)
                    .aspectRatio(0.68f)
                    .liliFocusableCard(
                        shape = RoundedCornerShape(24.dp),
                        focusedScale = 1.06f,
                        onClick = { onOpenVodDetail(heroItem) }
                    )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val imgUrl = heroItem.posterUrl.ifBlank { heroItem.backdropUrl }
                    if (imgUrl.isNotBlank()) {
                        AsyncImage(
                            model = imgUrl,
                            contentDescription = heroItem.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = LiliBackdrops.backdropAt(heroItem.id.toInt())),
                            contentDescription = heroItem.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, palette.background.copy(alpha = 0.75f))
                                )
                            )
                    )
                    Surface(
                        color = palette.primary,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                            .size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Lire", tint = palette.background)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneCinemaHeroStage(
    heroItem: VodItemEntity?,
    onPlayVod: (VodItemEntity) -> Unit,
    onOpenVodDetail: (VodItemEntity) -> Unit,
    onAddSubscription: () -> Unit,
    onOpenQrOnboarding: () -> Unit,
    onLoadPublicDemo: () -> Unit
) {
    val palette = LiliTheme.colors

    Surface(
        color = palette.surfaceGlass.copy(alpha = 0.62f),
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    palette.primary.copy(alpha = 0.65f),
                    palette.borderSubtle.copy(alpha = 0.25f),
                    palette.secondaryLight.copy(alpha = 0.45f)
                )
            )
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
    ) {
        if (heroItem != null) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = palette.surfaceCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .width(96.dp)
                            .aspectRatio(0.68f)
                    ) {
                        val imgUrl = heroItem.posterUrl.ifBlank { heroItem.backdropUrl }
                        if (imgUrl.isNotBlank()) {
                            AsyncImage(
                                model = imgUrl,
                                contentDescription = heroItem.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = LiliBackdrops.backdropAt(heroItem.id.toInt())),
                                contentDescription = heroItem.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = palette.primary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(0.8.dp, palette.primary.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "À LA UNE • ${heroItem.qualityBadge}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primarySoft,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = heroItem.title,
                            style = MaterialTheme.typography.displayMedium,
                            color = palette.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            heroItem.year.takeIf { it.isNotBlank() },
                            heroItem.genre.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primarySoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (heroItem.synopsis.isNotBlank()) {
                    Text(
                        text = heroItem.synopsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (heroItem.streamUrl.isNotBlank()) onPlayVod(heroItem)
                            else onOpenVodDetail(heroItem)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.background
                        ),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_watch_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Regarder", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { onOpenVodDetail(heroItem) },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hero_detail_button")
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.primary)
                        Spacer(Modifier.width(4.dp))
                        Text("Détails")
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = palette.primary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "ATELIER CINÉMA MOBILE • 8K HDR",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primarySoft,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "Votre univers IPTV d'exception",
                    style = MaterialTheme.typography.displayMedium,
                    color = palette.primary
                )
                Text(
                    text = "Xtream Codes, M3U, M3U8 ou Portail Stalker, et transfert instantané par QR Code.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAddSubscription,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.background
                        ),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_add_subscription_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Abonnement", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenQrOnboarding,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_qr_onboarding_button")
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = palette.primary)
                        Spacer(Modifier.width(4.dp))
                        Text("QR Mobile", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onLoadPublicDemo,
                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.primarySoft),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("home_load_demo_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("Tester avec flux publics ouverts (HLS)")
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val palette = LiliTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = palette.primary,
            fontWeight = FontWeight.Bold
        )
        if (actionLabel != null && onAction != null) {
            Surface(
                color = palette.surfaceGlass.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.liliFocusableCard(
                    shape = RoundedCornerShape(10.dp),
                    unfocusedBorderColor = palette.borderSubtle.copy(alpha = 0.25f),
                    onClick = onAction
                )
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeEmptyRowHint(
    text: String,
    onAction: () -> Unit
) {
    val palette = LiliTheme.colors
    Surface(
        color = palette.surfaceGlass.copy(alpha = 0.7f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.8.dp, palette.borderSubtle.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .liliFocusableCard(shape = RoundedCornerShape(14.dp), onClick = onAction)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "+ Ajouter",
                style = MaterialTheme.typography.labelLarge,
                color = palette.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
