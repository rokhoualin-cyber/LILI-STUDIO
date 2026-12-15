package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ChannelEntity
import com.example.data.local.VodItemEntity
import com.example.ui.components.ChannelRowItem
import com.example.ui.components.CinemaPosterCard
import com.example.ui.components.liliFocusableCard
import com.example.ui.theme.LiliTheme

data class StreamingPlatformSpec(
    val id: String,
    val name: String,
    val badgeText: String,
    val accentHex: Long,
    val taglineFr: String,
    val matchKeywords: List<String>
)

object StreamingPlatformsCatalog {
    val platforms: List<StreamingPlatformSpec> = listOf(
        StreamingPlatformSpec("netflix", "Netflix", "N", 0xFFE50914, "Séries & Films originaux dans vos sources", listOf("netflix", "nf")),
        StreamingPlatformSpec("prime", "Prime Video", "P", 0xFF00A8E1, "Catalogue Amazon & Originals dans vos sources", listOf("prime", "amazon")),
        StreamingPlatformSpec("disney", "Disney+", "D+", 0xFF113CCF, "Disney, Pixar, Marvel & Star Wars", listOf("disney", "pixar", "marvel")),
        StreamingPlatformSpec("shahid", "Shahid", "SH", 0xFF00C78C, "Séries arabes & créations Shahid VIP", listOf("shahid", "mbc")),
        StreamingPlatformSpec("apple", "Apple TV+", "TV+", 0xFF94A3B8, "Créations Apple Originals 4K HDR", listOf("apple", "apple tv")),
        StreamingPlatformSpec("youtube", "YouTube", "YT", 0xFFFF0033, "Chaînes et flux vidéo dans vos listes", listOf("youtube", "yt")),
        StreamingPlatformSpec("max", "Max", "MAX", 0xFF2563EB, "HBO, Warner & Max dans vos abonnements", listOf("max", "hbo")),
        StreamingPlatformSpec("paramount", "Paramount+", "P+", 0xFF0064FF, "Studios Paramount & blockbusters", listOf("paramount", "showtime")),
        StreamingPlatformSpec("hulu", "Hulu", "HU", 0xFF1CE783, "Séries & divertissement US", listOf("hulu")),
        StreamingPlatformSpec("peacock", "Peacock", "PK", 0xFFF59E0B, "NBCUniversal & programmes live", listOf("peacock", "nbc")),
        StreamingPlatformSpec("crunchyroll", "Crunchyroll", "CR", 0xFFF47521, "Anime & simulcasts japonais", listOf("crunchy", "anime", "manga"))
    )

    fun matchVodForPlatform(platform: StreamingPlatformSpec, vod: List<VodItemEntity>): List<VodItemEntity> {
        return vod.filter { item ->
            val hay = "${item.title} ${item.category} ${item.genre} ${item.synopsis}".lowercase()
            platform.matchKeywords.any { kw -> hay.contains(kw) }
        }
    }

    fun matchChannelsForPlatform(platform: StreamingPlatformSpec, channels: List<ChannelEntity>): List<ChannelEntity> {
        return channels.filter { ch ->
            val hay = "${ch.name} ${ch.category} ${ch.currentProgram}".lowercase()
            platform.matchKeywords.any { kw -> hay.contains(kw) }
        }
    }

    // The home row only needs a count. Avoid allocating a second full filtered
    // catalogue for every visible platform card on memory-constrained TV boxes.
    fun countMatchesForPlatform(
        platform: StreamingPlatformSpec,
        vod: List<VodItemEntity>,
        channels: List<ChannelEntity>
    ): Int {
        val keywords = platform.matchKeywords
        val vodCount = vod.count { item ->
            val hay = "${item.title} ${item.category} ${item.genre} ${item.synopsis}".lowercase()
            keywords.any(hay::contains)
        }
        val channelCount = channels.count { channel ->
            val hay = "${channel.name} ${channel.category} ${channel.currentProgram}".lowercase()
            keywords.any(hay::contains)
        }
        return vodCount + channelCount
    }
}

@Composable
fun StreamingPlatformsRow(
    isTv: Boolean,
    vodItems: List<VodItemEntity>,
    channels: List<ChannelEntity>,
    onSelectPlatform: (StreamingPlatformSpec) -> Unit
) {
    val palette = LiliTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "PLATEFORMES DE STREAMING",
            style = MaterialTheme.typography.headlineMedium,
            color = palette.primary
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(if (isTv) 14.dp else 10.dp),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            items(StreamingPlatformsCatalog.platforms, key = { it.id }) { platform ->
                val accent = Color(platform.accentHex)
                val matchedCount = remember(platform.id, vodItems, channels) {
                    StreamingPlatformsCatalog.countMatchesForPlatform(platform, vodItems, channels)
                }
                Surface(
                    color = palette.surfaceGlass.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .width(if (isTv) 168.dp else 136.dp)
                        .liliFocusableCard(
                            shape = RoundedCornerShape(16.dp),
                            focusedScale = if (isTv) 1.07f else 1.02f,
                            unfocusedBorderColor = accent.copy(alpha = 0.45f),
                            onClick = { onSelectPlatform(platform) }
                        )
                        .testTag("platform_card_${platform.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(accent.copy(alpha = 0.18f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = accent,
                            shape = CircleShape,
                            modifier = Modifier.size(if (isTv) 38.dp else 32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = platform.badgeText,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (platform.badgeText.length > 2) 10.sp else 13.sp
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = platform.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.primarySoft,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (matchedCount > 0) "$matchedCount source(s)" else "Via sources",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlatformDetailDialog(
    platform: StreamingPlatformSpec,
    allVod: List<VodItemEntity>,
    allChannels: List<ChannelEntity>,
    favoriteKeys: Set<String>,
    parentalLockedAdult: Boolean,
    onDismiss: () -> Unit,
    onOpenVodDetail: (VodItemEntity) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavoriteChannel: (ChannelEntity) -> Unit,
    onAddSubscription: () -> Unit
) {
    val palette = LiliTheme.colors
    val accent = Color(platform.accentHex)
    val matchedVod = remember(platform.id, allVod) {
        StreamingPlatformsCatalog.matchVodForPlatform(platform, allVod)
    }
    val matchedChannels = remember(platform.id, allChannels) {
        StreamingPlatformsCatalog.matchChannelsForPlatform(platform, allChannels)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)),
            modifier = Modifier
                .padding(18.dp)
                .widthIn(max = 860.dp)
                .fillMaxWidth()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(color = accent, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(52.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = platform.badgeText,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 18.sp
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = platform.name,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = palette.primary
                                )
                                Text(
                                    text = platform.taglineFr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = palette.primary)
                        }
                    }
                }

                if (matchedVod.isEmpty() && matchedChannels.isEmpty()) {
                    item {
                        Surface(
                            color = palette.surfaceGlass,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.primary, modifier = Modifier.size(40.dp))
                                Text(
                                    text = "Aucun contenu ${platform.name} trouvé dans vos sources actuelles",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primary
                                )
                                Text(
                                    text = "LILI8K affiche uniquement les flux et titres légalement présents dans vos abonnements Xtream / M3U / Stalker sans contourner aucune protection DRM.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onAddSubscription()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.background),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ajouter ou synchroniser une source", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    if (matchedVod.isNotEmpty()) {
                        item {
                            Text(
                                text = "Films & Séries ${platform.name} (${matchedVod.size})",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(matchedVod, key = { it.id }) { vod ->
                                    CinemaPosterCard(
                                        item = vod,
                                        isLocked = parentalLockedAdult && vod.isAdult,
                                        width = 148.dp,
                                        onClick = { onOpenVodDetail(vod) }
                                    )
                                }
                            }
                        }
                    }
                    if (matchedChannels.isNotEmpty()) {
                        item {
                            Text(
                                text = "Chaînes ${platform.name} (${matchedChannels.size})",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.primary
                            )
                        }
                        items(matchedChannels, key = { it.id }) { ch ->
                            ChannelRowItem(
                                channel = ch,
                                isFavorite = favoriteKeys.contains("CH_${ch.id}"),
                                isLocked = parentalLockedAdult && ch.isAdult,
                                onPlay = { onPlayChannel(ch) },
                                onToggleFavorite = { onToggleFavoriteChannel(ch) }
                            )
                        }
                    }
                }
            }
        }
    }
}
