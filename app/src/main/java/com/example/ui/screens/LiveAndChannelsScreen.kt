package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ChannelEntity
import com.example.ui.components.CategoryFilterStrip
import com.example.ui.components.ChannelRowItem
import com.example.ui.components.Lili3DOrbIcon
import com.example.ui.components.Lili3DPrismPanel
import com.example.ui.components.Lili3DStageBanner
import com.example.ui.components.LiliBackdrops
import com.example.ui.components.LiliSearchField
import com.example.ui.components.LiliSectionHeader
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType

@Composable
fun LiveAndChannelsScreen(
    title: String,
    subtitle: String,
    channels: List<ChannelEntity>,
    favoriteKeys: Set<String>,
    parentalLockedAdult: Boolean,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onAddSubscription: () -> Unit,
    isWideLayout: Boolean,
    quickSwitchTabs: List<Pair<String, () -> Unit>> = emptyList()
) {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val isTv = deviceType == LiliDeviceType.ANDROID_TV
    val categories = remember(channels) {
        listOf("Toutes") + channels.map { it.category }.distinct().sorted()
    }
    var selectedCategory by remember(channels) { mutableStateOf("Toutes") }
    var selectedQuickFilter by remember(channels) { mutableStateOf("Tous") }
    val quickFilters = remember {
        listOf(
            "Tous" to emptyList(),
            "FR" to listOf("fr", "france", "french", "canal+", "tf1", "m6"),
            "AR" to listOf("ar", "arab", "arabe", "mbc", "bein", "al jazeera", "rotana"),
            "Sport" to listOf("sport", "foot", "bein", "rmc", "espn", "dazn", "eurosport"),
            "Info" to listOf("news", "info", "actualit", "bfm", "cnews", "cnn", "bbc"),
            "Cinéma" to listOf("cine", "ciné", "film", "movie", "hbo", "ocs", "canal"),
            "Enfants" to listOf("kids", "enfant", "cartoon", "disney", "gulli", "nickelodeon", "boing")
        )
    }

    val filteredChannels = remember(channels, selectedCategory, selectedQuickFilter, searchQuery) {
        val keywords = quickFilters.firstOrNull { it.first == selectedQuickFilter }?.second.orEmpty()
        channels.filter { ch ->
            val matchesCat = selectedCategory == "Toutes" || ch.category == selectedCategory
            val haystack = "${ch.name} ${ch.category} ${ch.currentProgram}".lowercase()
            val matchesQuick = keywords.isEmpty() || keywords.any { kw -> haystack.contains(kw) }
            val matchesSearch = searchQuery.isBlank() ||
                ch.name.contains(searchQuery, ignoreCase = true) ||
                ch.category.contains(searchQuery, ignoreCase = true) ||
                ch.currentProgram.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesQuick && matchesSearch
        }
    }

    var focusedChannelId by remember(filteredChannels) {
        mutableStateOf(filteredChannels.firstOrNull()?.id)
    }
    val spotlightChannel = remember(filteredChannels, focusedChannelId) {
        filteredChannels.firstOrNull { it.id == focusedChannelId } ?: filteredChannels.firstOrNull()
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
                    icon = Icons.Rounded.LiveTv,
                    title = title,
                    subtitle = subtitle,
                    countBadge = if (channels.isNotEmpty()) "${filteredChannels.size} chaînes" else null,
                    modifier = Modifier.weight(1f)
                )

                if (channels.isNotEmpty()) {
                    Spacer(Modifier.width(16.dp))
                    LiliSearchField(
                        query = searchQuery,
                        onQueryChange = onSearchChange,
                        placeholder = "Rechercher une chaîne...",
                        testTag = "live_search_field",
                        modifier = Modifier.widthIn(min = 260.dp, max = 360.dp)
                    )
                }
            }
        } else {
            Lili3DStageBanner(
                backdropRes = LiliBackdrops.sectionHeroRes(if (title == "Replay") "REPLAY" else "LIVE_TV"),
                shape = RoundedCornerShape(24.dp),
                accentTint = palette.liveBadge,
                scrimStrength = 0.86f
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Lili3DOrbIcon(
                                icon = if (title == "Replay") Icons.Rounded.History else Icons.Rounded.LiveTv,
                                size = 40.dp,
                                accentColor = if (title == "Replay") palette.primary else palette.liveBadge
                            )
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = palette.primarySoft,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (channels.isNotEmpty()) {
                            Surface(
                                color = palette.primary.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(99.dp),
                                border = BorderStroke(0.8.dp, palette.primary.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "${filteredChannels.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.primarySoft,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    if (quickSwitchTabs.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            quickSwitchTabs.forEach { (label, onClick) ->
                                val active = label == title
                                Surface(
                                    color = if (active) palette.primary else palette.background.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(99.dp),
                                    modifier = Modifier.liliFocusableCard(
                                        shape = RoundedCornerShape(99.dp),
                                        onClick = onClick
                                    )
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) palette.background else palette.primarySoft,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (channels.isNotEmpty()) {
                LiliSearchField(
                    query = searchQuery,
                    onQueryChange = onSearchChange,
                    placeholder = "Rechercher une chaîne ou un programme...",
                    testTag = "live_search_field_compact"
                )
            }
        }

        if (channels.isNotEmpty()) {
            if (categories.size > 2) {
                CategoryFilterStrip(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it }
                )
            }
            if (channels.size >= 6) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickFilters, key = { "qf_${it.first}" }) { (label, _) ->
                        val active = label == selectedQuickFilter
                        Surface(
                            color = if (active) palette.primary else palette.secondary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.liliFocusableCard(
                                shape = RoundedCornerShape(99.dp),
                                unfocusedBorderColor = if (active) palette.primarySoft else palette.secondaryLight.copy(alpha = 0.32f),
                                onClick = { selectedQuickFilter = label }
                            )
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) palette.background else palette.primarySoft,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            if (isWideLayout) {
                // TV & Tablet 2-Pane Live Theater Layout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp, end = 6.dp),
                        modifier = Modifier
                            .weight(0.57f)
                            .fillMaxHeight()
                    ) {
                        items(filteredChannels, key = { it.id }) { channel ->
                            ChannelRowItem(
                                channel = channel,
                                isFavorite = favoriteKeys.contains("CH_${channel.id}"),
                                isLocked = parentalLockedAdult && channel.isAdult,
                                isSelected = spotlightChannel?.id == channel.id,
                                onFocused = { focusedChannelId = channel.id },
                                onPlay = { onPlayChannel(channel) },
                                onToggleFavorite = { onToggleFavorite(channel) }
                            )
                        }
                    }

                    spotlightChannel?.let { active ->
                        LiveChannelSpotlightPane(
                            channel = active,
                            sectionTitle = title,
                            isFavorite = favoriteKeys.contains("CH_${active.id}"),
                            onPlay = { onPlayChannel(active) },
                            onToggleFavorite = { onToggleFavorite(active) },
                            modifier = Modifier
                                .weight(0.43f)
                                .fillMaxHeight()
                                .padding(bottom = 24.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredChannels, key = { it.id }) { channel ->
                        ChannelRowItem(
                            channel = channel,
                            isFavorite = favoriteKeys.contains("CH_${channel.id}"),
                            isLocked = parentalLockedAdult && channel.isAdult,
                            onPlay = { onPlayChannel(channel) },
                            onToggleFavorite = { onToggleFavorite(channel) }
                        )
                    }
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
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(54.dp)
                        )
                        Text(
                            text = "Aucune chaîne disponible dans cette section",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Connectez un abonnement Xtream, M3U, M3U8 ou Stalker pour afficher vos chaînes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Spacer(Modifier.height(4.dp))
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
private fun LiveChannelSpotlightPane(
    channel: ChannelEntity,
    sectionTitle: String,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LiliTheme.colors
    Lili3DStageBanner(
        backdropRes = LiliBackdrops.sectionHeroRes(if (sectionTitle == "Replay") "REPLAY" else "LIVE_TV"),
        shape = RoundedCornerShape(28.dp),
        accentTint = if (sectionTitle == "Replay") palette.primary else palette.liveBadge,
        scrimStrength = 0.88f,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(color = palette.liveBadge, shape = RoundedCornerShape(99.dp)) {
                            Text(
                                text = sectionTitle.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = palette.secondary.copy(alpha = 0.30f),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(0.75.dp, palette.primary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = channel.qualityBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primarySoft,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "#${channel.channelNumber.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primarySoft
                    )
                }

                Surface(
                    color = palette.secondary.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.1.dp,
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(palette.primary.copy(alpha = 0.55f), palette.secondaryLight.copy(alpha = 0.4f))
                        )
                    ),
                    modifier = Modifier.size(92.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (channel.logoUrl.isNotBlank()) {
                            AsyncImage(
                                model = channel.logoUrl,
                                contentDescription = channel.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = channel.category,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary
                )

                Surface(
                    color = palette.surface.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Programme en cours",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        Text(
                            text = channel.currentProgram.ifBlank { "Diffusion continue HD / 8K" },
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (channel.catchupDays > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = palette.primary, modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Replay disponible (${channel.catchupDays} jours)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primarySoft
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onPlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.background
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Regarder", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onToggleFavorite,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favori",
                        tint = palette.primary
                    )
                }
            }
        }
    }
}
