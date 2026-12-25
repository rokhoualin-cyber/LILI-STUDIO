package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.VodItemEntity
import com.example.ui.components.CategoryFilterStrip
import com.example.ui.components.ChannelRowItem
import com.example.ui.components.CinemaPosterCard
import com.example.ui.components.Lili3DMetricTile
import com.example.ui.components.Lili3DOrbIcon
import com.example.ui.components.Lili3DStageBanner
import com.example.ui.components.LiliSearchField
import com.example.ui.components.LiliSectionHeader
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType

@Composable
fun DocumentairesScreen(
    allChannels: List<ChannelEntity>,
    allVod: List<VodItemEntity>,
    favoriteKeys: Set<String>,
    parentalLockedAdult: Boolean,
    isWideLayout: Boolean,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onOpenVodDetail: (VodItemEntity) -> Unit,
    onAddSubscription: () -> Unit
) {
    val palette = LiliTheme.colors
    val isTv = LocalLiliDeviceType.current == LiliDeviceType.ANDROID_TV
    val categories = listOf("Tous", "Nature", "Sciences & Espace", "Histoire", "Technologie", "Sport")
    var selectedCategory by remember { mutableStateOf("Tous") }
    var query by remember { mutableStateOf("") }

    val docKeywords = listOf("doc", "documentaire", "planète", "planet", "nat geo", "national geographic", "discovery", "arte", "histoire", "science", "nature", "ushuaia", "space", "cosmos")

    val matchedChannels = remember(allChannels, selectedCategory, query) {
        allChannels.filter { ch ->
            val hay = "${ch.name} ${ch.category} ${ch.currentProgram}".lowercase()
            val isDoc = docKeywords.any { hay.contains(it) }
            val matchesCat = selectedCategory == "Tous" || hay.contains(selectedCategory.substringBefore(" ").lowercase())
            val matchesQ = query.isBlank() || hay.contains(query.lowercase())
            isDoc && matchesCat && matchesQ
        }
    }

    val matchedVod = remember(allVod, selectedCategory, query) {
        allVod.filter { vod ->
            val hay = "${vod.title} ${vod.category} ${vod.genre} ${vod.synopsis}".lowercase()
            val isDoc = docKeywords.any { hay.contains(it) }
            val matchesCat = selectedCategory == "Tous" || hay.contains(selectedCategory.substringBefore(" ").lowercase())
            val matchesQ = query.isBlank() || hay.contains(query.lowercase())
            isDoc && matchesCat && matchesQ
        }
    }

    val padH = if (isTv) 40.dp else if (isWideLayout) 28.dp else 16.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = padH, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Lili3DStageBanner(
                backdropRes = R.drawable.bg3d_doc,
                shape = RoundedCornerShape(28.dp),
                accentTint = palette.secondaryLight,
                scrimStrength = 0.84f
            ) {
                Column(
                    modifier = Modifier.padding(if (isTv) 24.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Lili3DOrbIcon(icon = Icons.Rounded.Public, size = if (isTv) 50.dp else 42.dp, accentColor = palette.secondaryLight)
                        Column {
                            Text(
                                text = "DOCUMENTAIRES & SAVOIR",
                                style = if (isTv) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                                color = palette.primarySoft,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                            )
                            Text(
                                text = "Nature, sciences, espace, histoire et découvertes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Lili3DMetricTile(label = "Films Docs", value = "${matchedVod.size}", icon = Icons.Rounded.PlayArrow, accentColor = palette.primary, modifier = Modifier.weight(1f))
                        Lili3DMetricTile(label = "Chaînes", value = "${matchedChannels.size}", icon = Icons.Rounded.Public, accentColor = palette.secondaryLight, modifier = Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            LiliSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Rechercher un documentaire ou thème...",
                testTag = "docs_search_field"
            )
        }

        item {
            CategoryFilterStrip(
                categories = categories,
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it }
            )
        }

        if (matchedVod.isNotEmpty()) {
            item {
                Text("Documentaires VOD (${matchedVod.size})", style = MaterialTheme.typography.titleLarge, color = palette.primary)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(matchedVod, key = { it.id }) { vod ->
                        CinemaPosterCard(
                            item = vod,
                            isLocked = parentalLockedAdult && vod.isAdult,
                            width = 154.dp,
                            onClick = { onOpenVodDetail(vod) }
                        )
                    }
                }
            }
        }

        if (matchedChannels.isNotEmpty()) {
            item {
                Text("Chaînes Découverte & Documentaires (${matchedChannels.size})", style = MaterialTheme.typography.titleLarge, color = palette.primary)
            }
            items(matchedChannels, key = { it.id }) { ch ->
                ChannelRowItem(
                    channel = ch,
                    isFavorite = favoriteKeys.contains("CH_${ch.id}"),
                    isLocked = parentalLockedAdult && ch.isAdult,
                    onPlay = { onPlayChannel(ch) },
                    onToggleFavorite = { onToggleFavorite(ch) }
                )
            }
        }

        if (matchedVod.isEmpty() && matchedChannels.isEmpty()) {
            item {
                EmptySubscriptionPromptCard(
                    icon = Icons.Rounded.Public,
                    title = "Aucun documentaire trouvé dans vos sources actuelles",
                    description = "Connectez ou actualisez votre abonnement Xtream / M3U / Stalker contenant des chaînes Discovery, National Geographic, Arte ou VOD documentaires.",
                    onAddSubscription = onAddSubscription
                )
            }
        }
    }
}
