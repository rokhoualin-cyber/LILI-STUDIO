package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ChannelEntity
import com.example.data.local.VodItemEntity
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType

@Composable
fun CinemaPosterCard(
    item: VodItemEntity,
    isLocked: Boolean,
    width: Dp = 158.dp,
    modifier: Modifier = Modifier.width(width),
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val gallery = LiliBackdrops.gallery
    val fallbackRes = gallery[((item.id.toInt() % gallery.size) + gallery.size) % gallery.size]
    val focusScale = if (deviceType == LiliDeviceType.ANDROID_TV) 1.06f else 1.025f

    Surface(
        color = palette.surfaceCard,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .aspectRatio(0.68f)
            .lili3dTiltCard(
                shape = RoundedCornerShape(20.dp),
                focusedScale = focusScale,
                onFocused = onFocused,
                onClick = onClick
            )
            .testTag("vod_poster_${item.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (item.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = fallbackRes,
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
                                0.0f to palette.background.copy(alpha = 0.28f),
                                0.44f to Color.Transparent,
                                0.74f to palette.background.copy(alpha = 0.76f),
                                1.0f to palette.background.copy(alpha = 0.96f)
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.48f), Color.Transparent)
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = palette.secondary.copy(alpha = 0.38f),
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(0.8.dp, palette.primary.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = item.qualityBadge,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primarySoft,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                if (isLocked) {
                    Surface(
                        color = palette.liveBadge.copy(alpha = 0.9f),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Verrouillé",
                            tint = palette.textPrimary,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(14.dp)
                        )
                    }
                } else if (item.rating.isNotBlank()) {
                    Surface(
                        color = palette.background.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = item.rating.take(3),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    item.year.takeIf { it.isNotBlank() },
                    item.genre.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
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

@Composable
fun ChannelRowItem(
    channel: ChannelEntity,
    isFavorite: Boolean,
    isLocked: Boolean,
    isSelected: Boolean = false,
    onFocused: () -> Unit = {},
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val isTv = deviceType == LiliDeviceType.ANDROID_TV

    Surface(
        color = if (isSelected) palette.surfaceGlassElevated else palette.surfaceGlass,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .liliFocusableCard(
                shape = RoundedCornerShape(16.dp),
                focusedScale = if (isTv) 1.025f else 1.012f,
                unfocusedBorderColor = if (isSelected) palette.primary else palette.borderSubtle.copy(alpha = 0.28f),
                onFocused = onFocused,
                onClick = onPlay
            )
            .testTag("channel_row_${channel.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isTv) 16.dp else 12.dp, vertical = if (isTv) 13.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isTv) 14.dp else 10.dp)
        ) {
            Text(
                text = channel.channelNumber.toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelMedium,
                color = palette.primary,
                modifier = Modifier.width(28.dp)
            )

            Surface(
                color = palette.secondary.copy(alpha = 0.22f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(palette.primary.copy(alpha = 0.45f), palette.secondaryLight.copy(alpha = 0.35f))
                    )
                ),
                modifier = Modifier.size(if (isTv) 50.dp else 44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (channel.logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = channel.logoUrl,
                            contentDescription = channel.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                        )
                    } else {
                        Lili3DOrbIcon(
                            icon = Icons.Rounded.Tv,
                            size = if (isTv) 42.dp else 36.dp,
                            accentColor = palette.secondary
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = channel.name,
                        style = if (isTv) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLocked) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Verrouillé",
                            tint = palette.liveBadge,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                val sub = channel.currentProgram.ifBlank { channel.category }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (channel.catchupDays > 0) {
                Surface(
                    color = palette.primary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${channel.catchupDays}j",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }
                }
            }

            Surface(
                color = palette.surface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.8.dp, palette.borderSubtle)
            ) {
                Text(
                    text = channel.qualityBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .focusable()
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favori",
                    tint = if (isFavorite) palette.primary else palette.textSecondary
                )
            }

            Surface(
                color = palette.primary,
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPlay)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Regarder",
                        tint = palette.background,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryFilterStrip(
    categories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val isTv = deviceType == LiliDeviceType.ANDROID_TV
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
    ) {
        items(categories, key = { it }) { cat ->
            val selected = cat == selectedCategory
            Surface(
                color = if (selected) palette.primary else palette.surfaceGlassElevated.copy(alpha = 0.86f),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .liliFocusableCard(
                        shape = RoundedCornerShape(99.dp),
                        focusedScale = if (isTv) 1.05f else 1.02f,
                        unfocusedBorderColor = if (selected) palette.primarySoft else palette.secondaryLight.copy(alpha = 0.30f),
                        onClick = { onSelectCategory(cat) }
                    )
            ) {
                Text(
                    text = cat,
                    style = if (isTv) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                    color = if (selected) palette.background else palette.textPrimary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(
                        horizontal = if (isTv) 18.dp else 15.dp,
                        vertical = if (isTv) 11.dp else 9.dp
                    )
                )
            }
        }
    }
}
