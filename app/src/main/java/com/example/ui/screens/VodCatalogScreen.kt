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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.EpisodeEntity
import com.example.data.local.VodItemEntity
import com.example.data.model.VodType
import com.example.data.repository.SubscriptionSyncProgress
import com.example.ui.components.CategoryFilterStrip
import com.example.ui.components.CinemaPosterCard
import com.example.ui.components.Lili3DOrbIcon
import com.example.ui.components.Lili3DStageBanner
import com.example.ui.components.LiliBackdrops
import com.example.ui.components.LiliSearchField
import com.example.ui.components.LiliSectionHeader
import com.example.ui.components.lili3dTiltCard
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType

@Composable
fun VodCatalogScreen(
    title: String,
    subtitle: String,
    items: List<VodItemEntity>,
    parentalLockedAdult: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onOpenDetail: (VodItemEntity) -> Unit,
    onFocusBackdrop: (String?) -> Unit,
    onAddSubscription: () -> Unit,
    isWideLayout: Boolean,
    syncProgress: SubscriptionSyncProgress? = null,
    sectionError: String? = null,
    onReloadVodOnly: (() -> Unit)? = null
) {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val isTv = deviceType == LiliDeviceType.ANDROID_TV
    val categories = remember(items) {
        listOf("Tout") + items.map { it.category }.distinct().sorted()
    }
    val years = remember(items) {
        listOf("Toutes années") + items.map { it.year.trim() }.filter { it.length == 4 }.distinct().sortedDescending().take(12)
    }
    var selectedCategory by remember(items) { mutableStateOf("Tout") }
    var selectedYear by remember(items) { mutableStateOf("Toutes années") }

    val filteredItems = remember(items, selectedCategory, selectedYear, searchQuery) {
        items.filter { vod ->
            val matchesCat = selectedCategory == "Tout" || vod.category == selectedCategory
            val matchesYear = selectedYear == "Toutes années" || vod.year.trim() == selectedYear
            val matchesSearch = searchQuery.isBlank() ||
                vod.title.contains(searchQuery, ignoreCase = true) ||
                vod.genre.contains(searchQuery, ignoreCase = true) ||
                vod.year.contains(searchQuery, ignoreCase = true) ||
                vod.category.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesYear && matchesSearch
        }
    }

    var focusedItemId by remember(filteredItems) {
        mutableStateOf(filteredItems.firstOrNull()?.id)
    }
    val spotlightItem = remember(filteredItems, focusedItemId) {
        filteredItems.firstOrNull { it.id == focusedItemId } ?: filteredItems.firstOrNull()
    }

    val horizontalPad = when {
        isTv -> 40.dp
        isWideLayout -> 28.dp
        else -> 16.dp
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isWideLayout) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiliSectionHeader(
                    icon = Icons.Rounded.Movie,
                    title = title,
                    subtitle = subtitle,
                    countBadge = if (items.isNotEmpty()) "${filteredItems.size} titres" else null,
                    modifier = Modifier.weight(1f)
                )

                if (items.isNotEmpty()) {
                    Spacer(Modifier.width(16.dp))
                    LiliSearchField(
                        query = searchQuery,
                        onQueryChange = onSearchChange,
                        placeholder = "Rechercher un titre, un genre...",
                        testTag = "vod_search_field",
                        modifier = Modifier.widthIn(min = 260.dp, max = 360.dp)
                    )
                }
            }
        } else {
            LiliSectionHeader(
                icon = Icons.Rounded.Movie,
                title = title,
                subtitle = subtitle,
                countBadge = if (items.isNotEmpty()) "${filteredItems.size}" else null
            )

            if (items.isNotEmpty()) {
                LiliSearchField(
                    query = searchQuery,
                    onQueryChange = onSearchChange,
                    placeholder = "Rechercher un titre, un genre...",
                    testTag = "vod_search_field_compact"
                )
            }
        }

        if (items.isNotEmpty()) {
            // 3D IMAX Showcase Stage for currently focused film/series
            if (isWideLayout && spotlightItem != null) {
                val stageBackdrop = if (title.contains("Série", ignoreCase = true)) {
                    R.drawable.bg3d_series
                } else {
                    R.drawable.bg3d_cinema
                }
                Lili3DStageBanner(
                    backdropRes = stageBackdrop,
                    shape = RoundedCornerShape(26.dp),
                    accentTint = palette.secondary,
                    scrimStrength = 0.86f
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .aspectRatio(0.68f)
                                .graphicsLayer {
                                    cameraDistance = 14f * density
                                    rotationY = 9f
                                }
                                .shadow(18.dp, RoundedCornerShape(16.dp), ambientColor = palette.primary.copy(alpha = 0.45f))
                                .clip(RoundedCornerShape(16.dp))
                                .border(BorderStroke(1.2.dp, palette.primary.copy(alpha = 0.72f)), RoundedCornerShape(16.dp))
                        ) {
                            val imgUrl = spotlightItem.posterUrl.ifBlank { spotlightItem.backdropUrl }
                            AsyncImage(
                                model = imgUrl.ifBlank { LiliBackdrops.backdropAt(spotlightItem.id.toInt()) },
                                contentDescription = spotlightItem.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = spotlightItem.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = palette.primarySoft,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    color = palette.secondary.copy(alpha = 0.36f),
                                    shape = RoundedCornerShape(99.dp),
                                    border = BorderStroke(0.8.dp, palette.primary.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = spotlightItem.qualityBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.primarySoft,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                if (spotlightItem.rating.isNotBlank()) {
                                    Surface(
                                        color = palette.background.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(99.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Rounded.Star, contentDescription = null, tint = palette.primary, modifier = Modifier.size(12.dp))
                                            Text(spotlightItem.rating.take(3), style = MaterialTheme.typography.labelSmall, color = palette.textPrimary)
                                        }
                                    }
                                }
                            }
                            val meta = listOfNotNull(
                                spotlightItem.year.takeIf { it.isNotBlank() },
                                spotlightItem.genre.takeIf { it.isNotBlank() },
                                spotlightItem.duration.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.primary
                                )
                            }
                            if (spotlightItem.synopsis.isNotBlank()) {
                                Text(
                                    text = spotlightItem.synopsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            color = palette.primary,
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .lili3dTiltCard(
                                    shape = RoundedCornerShape(99.dp),
                                    focusedScale = 1.05f,
                                    onClick = { onOpenDetail(spotlightItem) }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.background)
                                Text("Fiche complète", color = palette.background, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (syncProgress?.isActive == true || !sectionError.isNullOrBlank()) {
                Surface(
                    color = if (!sectionError.isNullOrBlank()) palette.liveBadge.copy(alpha = 0.22f) else palette.surfaceGlass,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (!sectionError.isNullOrBlank()) palette.liveBadge else palette.primary.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (syncProgress?.isActive == true) {
                            CircularProgressIndicator(
                                color = palette.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = sectionError
                                ?: "${syncProgress?.stageLabel.orEmpty()} (${items.size} chargé(s))",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!sectionError.isNullOrBlank()) palette.liveBadge else palette.primarySoft,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (onReloadVodOnly != null && !sectionError.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onReloadVodOnly,
                                border = BorderStroke(1.dp, palette.primary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp).testTag("vod_reload_only_btn")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Actualiser VOD", color = palette.primary, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (categories.size > 2) {
                CategoryFilterStrip(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it }
                )
            }

            if (years.size > 2) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(years, key = { "yr_$it" }) { yr ->
                        val selected = yr == selectedYear
                        Surface(
                            color = if (selected) palette.primary else palette.secondary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.liliFocusableCard(
                                shape = RoundedCornerShape(99.dp),
                                unfocusedBorderColor = if (selected) palette.primarySoft else palette.secondaryLight.copy(alpha = 0.32f),
                                onClick = { selectedYear = yr }
                            )
                        ) {
                            Text(
                                text = yr,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.background else palette.primarySoft,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = if (isTv) 172.dp else if (isWideLayout) 158.dp else 136.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (isTv) 20.dp else 14.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredItems, key = { it.id }) { item ->
                    CinemaPosterCard(
                        item = item,
                        isLocked = parentalLockedAdult && item.isAdult,
                        modifier = Modifier.fillMaxWidth(),
                        onFocused = {
                            focusedItemId = item.id
                            onFocusBackdrop(item.backdropUrl.ifBlank { item.posterUrl })
                        },
                        onClick = { onOpenDetail(item) }
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = palette.surfaceGlass,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.widthIn(max = 500.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(54.dp)
                        )
                        Text(
                            text = "Votre vidéothèque est prête",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Ajoutez un abonnement IPTV ou activez les flux de démonstration pour parcourir vos titres.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onAddSubscription,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.background
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Ajouter un abonnement", fontWeight = FontWeight.Bold)
                            }
                            if (onReloadVodOnly != null) {
                                OutlinedButton(
                                    onClick = onReloadVodOnly,
                                    border = BorderStroke(1.dp, palette.primary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(48.dp).testTag("vod_empty_reload_only_btn")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.primary)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Actualiser VOD", color = palette.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VodDetailDialog(
    item: VodItemEntity,
    episodes: List<EpisodeEntity>,
    isLoadingEpisodes: Boolean,
    isFavorite: Boolean,
    isWatchLater: Boolean = false,
    onDismiss: () -> Unit,
    onPlayMovie: (VodItemEntity) -> Unit,
    onPlayEpisode: (VodItemEntity, EpisodeEntity) -> Unit,
    onToggleFavorite: (VodItemEntity) -> Unit,
    onToggleWatchLater: (VodItemEntity) -> Unit = {}
) {
    val palette = LiliTheme.colors
    val seasons = remember(episodes) {
        episodes.map { it.seasonNumber }.distinct().sorted()
    }
    var selectedSeason by remember(seasons) { mutableIntStateOf(seasons.firstOrNull() ?: 1) }
    val seasonEpisodes = remember(episodes, selectedSeason) {
        episodes.filter { it.seasonNumber == selectedSeason }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(
                1.1.dp,
                Brush.linearGradient(
                    listOf(palette.primary.copy(alpha = 0.68f), palette.secondaryLight.copy(alpha = 0.45f), palette.textSecondary.copy(alpha = 0.28f))
                )
            ),
            modifier = Modifier
                .padding(18.dp)
                .widthIn(max = 780.dp)
                .fillMaxWidth()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    ) {
                        val artUrl = item.backdropUrl.ifBlank { item.posterUrl }
                        if (artUrl.isNotBlank()) {
                            AsyncImage(
                                model = artUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = LiliBackdrops.backdropAt(item.id.toInt())),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to palette.secondary.copy(alpha = 0.16f),
                                            0.45f to Color.Transparent,
                                            1.0f to palette.surface
                                        )
                                    )
                                )
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(48.dp)
                                .background(palette.background.copy(alpha = 0.72f), CircleShape)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = palette.textPrimary)
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(86.dp)
                                    .aspectRatio(0.68f)
                                    .graphicsLayer {
                                        cameraDistance = 14f * density
                                        rotationY = 8f
                                    }
                                    .shadow(20.dp, RoundedCornerShape(16.dp), ambientColor = palette.primary.copy(alpha = 0.5f))
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(BorderStroke(1.2.dp, palette.primary.copy(alpha = 0.72f)), RoundedCornerShape(16.dp))
                            ) {
                                AsyncImage(
                                    model = item.posterUrl.ifBlank { artUrl.ifBlank { LiliBackdrops.backdropAt(item.id.toInt()) } },
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = palette.primarySoft,
                                    fontWeight = FontWeight.Bold
                                )
                                val meta = listOfNotNull(
                                    item.year.takeIf { it.isNotBlank() },
                                    item.duration.takeIf { it.isNotBlank() },
                                    item.genre.takeIf { it.isNotBlank() },
                                    item.qualityBadge
                                ).joinToString("  •  ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.primary
                                )
                            }
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.mediaType == VodType.MOVIE || episodes.isEmpty()) {
                                Button(
                                    onClick = {
                                        if (item.mediaType == VodType.MOVIE || item.streamUrl.isNotBlank()) {
                                            onPlayMovie(item)
                                        } else if (episodes.isNotEmpty()) {
                                            onPlayEpisode(item, episodes.first())
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primary,
                                        contentColor = palette.background
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("detail_play_button")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Regarder", fontWeight = FontWeight.Bold)
                                }
                            }

                            OutlinedButton(
                                onClick = { onToggleFavorite(item) },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    tint = palette.primary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isFavorite) "Favori" else "Ajouter")
                            }

                            OutlinedButton(
                                onClick = { onToggleWatchLater(item) },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp).testTag("detail_watch_later_btn")
                            ) {
                                Icon(
                                    imageVector = if (isWatchLater) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = null,
                                    tint = palette.primary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isWatchLater) "Enregistré" else "Plus tard")
                            }

                            if (item.rating.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = palette.primary)
                                    Text(item.rating, color = palette.textPrimary, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }

                        if (item.synopsis.isNotBlank()) {
                            Text(
                                text = item.synopsis,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.textSecondary
                            )
                        }
                        if (item.director.isNotBlank() || item.cast.isNotBlank()) {
                            val credits = listOfNotNull(
                                item.director.takeIf { it.isNotBlank() }?.let { "Réalisation : $it" },
                                item.cast.takeIf { it.isNotBlank() }?.let { "Distribution : $it" }
                            ).joinToString("\n")
                            Text(
                                text = credits,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                if (item.mediaType == VodType.SERIES) {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Épisodes",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                            if (isLoadingEpisodes) {
                                CircularProgressIndicator(color = palette.primary, modifier = Modifier.size(32.dp))
                            } else if (seasons.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(seasons, key = { it }) { sNum ->
                                        val selected = sNum == selectedSeason
                                        Surface(
                                            color = if (selected) palette.primary else palette.surfaceGlassElevated,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.liliFocusableCard(
                                                shape = RoundedCornerShape(10.dp),
                                                onClick = { selectedSeason = sNum }
                                            )
                                        ) {
                                            Text(
                                                text = "Saison $sNum",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) palette.background else palette.textPrimary,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(seasonEpisodes, key = { it.id }) { ep ->
                        Surface(
                            color = palette.surfaceGlassElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .padding(horizontal = 22.dp)
                                .fillMaxWidth()
                                .liliFocusableCard(
                                    shape = RoundedCornerShape(14.dp),
                                    onClick = { onPlayEpisode(item, ep) }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = palette.primary,
                                    shape = CircleShape,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Lire", tint = palette.background)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${ep.episodeNumber}. ${ep.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (ep.synopsis.isNotBlank()) {
                                        Text(
                                            text = ep.synopsis,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (ep.duration.isNotBlank()) {
                                    Text(
                                        text = ep.duration,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
