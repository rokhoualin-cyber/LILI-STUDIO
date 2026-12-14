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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.EpisodeEntity
import com.example.data.local.VodItemEntity
import com.example.data.model.VodType
import com.example.ui.components.CategoryFilterStrip
import com.example.ui.components.CinemaPosterCard
import com.example.ui.components.LiliBackdrops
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
    isWideLayout: Boolean
) {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val isTv = deviceType == LiliDeviceType.ANDROID_TV
    val categories = remember(items) {
        listOf("Tout") + items.map { it.category }.distinct().sorted()
    }
    var selectedCategory by remember(items) { mutableStateOf("Tout") }

    val filteredItems = remember(items, selectedCategory, searchQuery) {
        items.filter { vod ->
            val matchesCat = selectedCategory == "Tout" || vod.category == selectedCategory
            val matchesSearch = searchQuery.isBlank() ||
                vod.title.contains(searchQuery, ignoreCase = true) ||
                vod.genre.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesSearch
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.displayMedium,
                            color = palette.textPrimary
                        )
                        if (items.isNotEmpty()) {
                            Surface(
                                color = palette.primary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle)
                            ) {
                                Text(
                                    text = "${filteredItems.size} titres",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.primarySoft,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary
                    )
                }

                if (items.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Rechercher un titre, un genre...", color = palette.textSecondary) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.primary) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primary,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedContainerColor = palette.surfaceGlass,
                            unfocusedContainerColor = palette.surfaceGlass,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier.widthIn(min = 280.dp, max = 360.dp)
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displayMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }

            if (items.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Rechercher un titre, un genre...", color = palette.textSecondary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.primary) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.surfaceGlass,
                        unfocusedContainerColor = palette.surfaceGlass,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (items.isNotEmpty()) {
            // TV / Tablet Spotlight Strip for currently focused film/series
            if (isWideLayout && spotlightItem != null) {
                Surface(
                    color = palette.surfaceGlass,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = palette.surfaceCard,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .width(64.dp)
                                .aspectRatio(0.68f)
                        ) {
                            val imgUrl = spotlightItem.posterUrl.ifBlank { spotlightItem.backdropUrl }
                            if (imgUrl.isNotBlank()) {
                                AsyncImage(
                                    model = imgUrl,
                                    contentDescription = spotlightItem.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = LiliBackdrops.backdropAt(spotlightItem.id.toInt())),
                                    contentDescription = spotlightItem.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = spotlightItem.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    color = palette.primary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = spotlightItem.qualityBadge,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.primary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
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

                        OutlinedButton(
                            onClick = { onOpenDetail(spotlightItem) },
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Fiche complète")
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
    onDismiss: () -> Unit,
    onPlayMovie: (VodItemEntity) -> Unit,
    onPlayEpisode: (VodItemEntity, EpisodeEntity) -> Unit,
    onToggleFavorite: (VodItemEntity) -> Unit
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
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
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
                            .height(240.dp)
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
                                        listOf(Color.Transparent, palette.surface)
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

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 22.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.headlineLarge,
                                color = palette.textPrimary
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
                                Text(if (isFavorite) "Dans les favoris" else "Favori")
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
