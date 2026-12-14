package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LuminousBlue
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PureIvory
import com.example.ui.theme.SapphireAccent
import com.example.ui.theme.SoftGold

@Composable
fun Lili8kLogo(
    modifier: Modifier = Modifier,
    emblemSize: Dp = 36.dp,
    fontSize: TextUnit = 22.sp,
    showWordmark: Boolean = true,
    showTagline: Boolean = false
) {
    val palette = LiliTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Lili8kEmblem(modifier = Modifier.size(emblemSize))
        if (showWordmark) {
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = PureIvory,
                                fontFamily = CinzelFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.8.sp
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
                                letterSpacing = 1.6.sp
                            )
                        ) {
                            append("8K")
                        }
                    },
                    fontSize = fontSize,
                    maxLines = 1
                )
                if (showTagline) {
                    Text(
                        text = "HAUTE CINÉMA • UHD",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 8.sp,
                        letterSpacing = 2.2.sp,
                        color = palette.primarySoft.copy(alpha = 0.78f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun Lili8kEmblem(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "lili_emblem_aura")
    val auraAlpha by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.44f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_alpha"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val sapphireBrush = Brush.linearGradient(
            colors = listOf(LuminousBlue, SapphireAccent, Color(0xFF0A1F47)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        val goldBrush = Brush.linearGradient(
            colors = listOf(SoftGold, ChampagneGold, BurnishedGold),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )

        // Ambient golden prism halo behind crest
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ChampagneGold.copy(alpha = auraAlpha), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.56f
            ),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = w * 0.56f
        )

        // Architectural octagonal cinema crest
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.05f)
            lineTo(w * 0.90f, h * 0.24f)
            lineTo(w * 0.90f, h * 0.72f)
            lineTo(w * 0.5f, h * 0.95f)
            lineTo(w * 0.10f, h * 0.72f)
            lineTo(w * 0.10f, h * 0.24f)
            close()
        }
        drawPath(
            path = shield,
            brush = sapphireBrush,
            alpha = 0.38f
        )
        drawPath(
            path = shield,
            brush = goldBrush,
            style = Stroke(width = w * 0.042f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Inner faceted sapphire cinema prism
        val prism = Path().apply {
            moveTo(w * 0.36f, h * 0.36f)
            lineTo(w * 0.74f, h * 0.56f)
            lineTo(w * 0.36f, h * 0.76f)
            close()
        }
        drawPath(path = prism, brush = sapphireBrush)
        drawPath(
            path = prism,
            brush = goldBrush,
            style = Stroke(width = w * 0.025f, join = StrokeJoin.Round)
        )

        // Royal crown floating atop the prism
        val crown = Path().apply {
            moveTo(w * 0.27f, h * 0.35f)
            lineTo(w * 0.32f, h * 0.19f)
            lineTo(w * 0.44f, h * 0.29f)
            lineTo(w * 0.50f, h * 0.15f)
            lineTo(w * 0.56f, h * 0.29f)
            lineTo(w * 0.68f, h * 0.19f)
            lineTo(w * 0.73f, h * 0.35f)
        }
        drawPath(
            path = crown,
            brush = goldBrush,
            style = Stroke(width = w * 0.052f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        drawCircle(color = SoftGold, radius = w * 0.030f, center = Offset(w * 0.50f, h * 0.13f))
        drawCircle(color = ChampagneGold, radius = w * 0.022f, center = Offset(w * 0.32f, h * 0.18f))
        drawCircle(color = ChampagneGold, radius = w * 0.022f, center = Offset(w * 0.68f, h * 0.18f))
    }
}
