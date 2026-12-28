package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LuminousBlue
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SapphireAccent
import com.example.ui.theme.SilverMist
import com.example.ui.theme.SoftGold

/**
 * LILI STUDIO ? Aurora Glass ? identity logo & wordmark:
 * Pairs the folded prism-L aurora ribbon emblem (abyss, glacier mint, arctic cyan & lemon)
 * with a refined editorial Cinzel/Outfit wordmark.
 */
@Composable
fun Lili8kLogo(
    modifier: Modifier = Modifier,
    emblemSize: Dp = 38.dp,
    fontSize: TextUnit = 22.sp,
    showWordmark: Boolean = true,
    showTagline: Boolean = false
) {
    val palette = LiliTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (emblemSize > 0.dp && showWordmark) 12.dp else 0.dp)
    ) {
        if (emblemSize > 0.dp) {
            Lili8kEmblem(modifier = Modifier.size(emblemSize))
        }
        if (showWordmark) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color(0xFFFFFFFF), SilverMist)
                                    ),
                                    fontFamily = CinzelFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 3.2.sp
                                )
                            ) {
                                append("LILI")
                            }
                            withStyle(
                                SpanStyle(
                                    brush = Brush.linearGradient(
                                        colors = listOf(SoftGold, palette.primary, BurnishedGold)
                                    ),
                                    fontFamily = CinzelFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.8.sp
                                )
                            ) {
                                append("8K")
                            }
                        },
                        fontSize = fontSize,
                        maxLines = 1
                    )
                    if (emblemSize >= 44.dp) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(SapphireAccent.copy(alpha = 0.28f), palette.primary.copy(alpha = 0.20f))
                                    )
                                )
                                .border(
                                    BorderStroke(0.7.dp, palette.secondaryLight.copy(alpha = 0.45f)),
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "ULTRA",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                letterSpacing = 1.6.sp,
                                color = palette.secondaryLight,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (showTagline) {
                    Text(
                        text = "ENTERTAINMENT • CINÉMA PRIVÉ",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 8.5.sp,
                        letterSpacing = 2.4.sp,
                        color = SilverMist.copy(alpha = 0.82f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun Lili8kEmblem(modifier: Modifier = Modifier) {
    val palette = LiliTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "lili_new_emblem_aura")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "emblem_glow"
    )
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(id = R.drawable.img_lili8k_brand_logo_1798202993242)
    } else null

    val shape = RoundedCornerShape(26)
    Box(
        modifier = modifier
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = SapphireAccent.copy(alpha = glowAlpha),
                spotColor = palette.primary.copy(alpha = glowAlpha * 0.7f)
            )
            .clip(shape)
            .background(Color(0xFF04120F))
            .border(
                BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            SoftGold.copy(alpha = 0.85f),
                            LuminousBlue.copy(alpha = 0.75f),
                            SilverMist.copy(alpha = 0.65f),
                            palette.primary.copy(alpha = 0.8f)
                        )
                    )
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = R.drawable.img_lili8k_brand_logo_1798202993242,
            contentDescription = "LILI8K",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
