package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.smart.WeatherSnapshot
import com.example.ui.theme.LiliTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Brand-new LILI8K Splash / Intro experience with generated obsidian-violet nebula artwork,
 * animated 3D emblem reveal, metallic wordmark, and champagne-violet loading bar.
 */
@Composable
fun CinematicIntroOverlay(
    onFinished: () -> Unit
) {
    val palette = LiliTheme.colors
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2300, easing = FastOutSlowInEasing)
        )
        delay(450L)
        onFinished()
    }

    val scale = 0.80f + (0.20f * progress.value)
    val rotY = (1f - progress.value) * -18f
    val alpha = (progress.value * 1.6f).coerceIn(0f, 1f)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(id = R.drawable.img_lili8k_splash_art_1798202991357)
    } else null

    BackHandler(onBack = onFinished)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .clickable(onClick = onFinished)
            .testTag("cinematic_intro_overlay"),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = R.drawable.img_lili8k_splash_art_1798202991357,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.02f + (0.06f * progress.value)
                    scaleY = 1.02f + (0.06f * progress.value)
                }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to palette.secondary.copy(alpha = 0.16f),
                            0.48f to palette.background.copy(alpha = 0.52f),
                            1.0f to palette.background.copy(alpha = 0.90f)
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationY = rotY
                cameraDistance = 14f * density
                this.alpha = alpha
            }
        ) {
            Lili8kEmblem(modifier = Modifier.size(116.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Lili8kLogo(
                    emblemSize = 0.dp,
                    fontSize = 44.sp,
                    showWordmark = true,
                    showTagline = true
                )
                Text(
                    text = "Streaming • Cinéma • Direct • Culture",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textSecondary.copy(alpha = 0.88f)
                )
            }

            Spacer(Modifier.height(6.dp))

            // Sleek metallic violet-to-champagne loading bar
            Box(
                modifier = Modifier
                    .width(200.dp)
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(palette.textSecondary.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.value.coerceIn(0.05f, 1f))
                        .clip(RoundedCornerShape(99.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(palette.secondary, palette.secondaryLight, palette.primary)
                            )
                        )
                )
            }
        }

        Surface(
            color = palette.surfaceGlass.copy(alpha = 0.82f),
            shape = RoundedCornerShape(99.dp),
            border = BorderStroke(0.9.dp, palette.secondaryLight.copy(alpha = 0.45f)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(28.dp)
                .liliFocusableCard(
                    shape = RoundedCornerShape(99.dp),
                    focusedScale = 1.05f,
                    onClick = onFinished
                )
                .testTag("intro_skip_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Entrer",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primarySoft,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Entrer dans LILI8K",
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun LuxuryScreensaverOverlay(
    weather: WeatherSnapshot?,
    onExit: () -> Unit
) {
    val palette = LiliTheme.colors
    var backdropIndex by remember { mutableIntStateOf((System.currentTimeMillis() / 1000L).toInt()) }
    var nowDate by remember { mutableStateOf(Date()) }

    val pulse = rememberInfiniteTransition(label = "saver_pulse")
    val kenBurnsScale by pulse.animateFloat(
        initialValue = 1.02f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "saver_scale"
    )

    LaunchedEffect(Unit) {
        while (true) {
            nowDate = Date()
            delay(15_000L)
            backdropIndex++
        }
    }

    val clockStr = remember(nowDate) {
        SimpleDateFormat("HH:mm", Locale.FRANCE).format(nowDate)
    }
    val dateStr = remember(nowDate) {
        SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(nowDate)
            .replaceFirstChar { it.titlecase(Locale.FRANCE) }
    }

    BackHandler(onBack = onExit)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onExit)
            .testTag("luxury_screensaver_overlay")
    ) {
        Crossfade(
            targetState = backdropIndex,
            animationSpec = tween(durationMillis = 1500),
            label = "saver_backdrop"
        ) { idx ->
            Image(
                painter = painterResource(id = LiliBackdrops.backdropAt(idx)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = kenBurnsScale
                        scaleY = kenBurnsScale
                    }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.background.copy(alpha = 0.28f),
                            palette.background.copy(alpha = 0.78f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(42.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Lili8kLogo(emblemSize = 36.dp, fontSize = 20.sp, showTagline = false)
            Text(
                text = clockStr,
                fontSize = 72.sp,
                fontWeight = FontWeight.Light,
                color = palette.primary
            )
            Text(
                text = dateStr,
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )
            if (weather != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                    Text(
                        text = "${weather.cityName} • ${weather.tempCelsius}°C • ${weather.conditionFr}",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primarySoft
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Appuyez sur une touche pour reprendre",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
        }
    }
}
