package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType
import com.example.ui.theme.PhoneBackdropStyle
import kotlinx.coroutines.delay

object LiliBackdrops {
    val gallery: List<Int> = listOf(
        // Cinéma & Films (01..10)
        R.drawable.img_bg_01_1797189119118,
        R.drawable.img_bg_02_1797189119662,
        R.drawable.img_bg_03_1797189120215,
        R.drawable.img_bg_04_1797189120233,
        R.drawable.img_bg_05_1797189120542,
        R.drawable.img_bg_06_1797189120527,
        R.drawable.img_bg_07_1797189136081,
        R.drawable.img_bg_08_1797189136785,
        R.drawable.img_bg_09_1797189135053,
        R.drawable.img_bg_10_1797189135815,
        // Espace & Galaxies (11..20)
        R.drawable.img_bg_11_1797189136304,
        R.drawable.img_bg_12_1797189136170,
        R.drawable.img_bg_13_1797189135528,
        R.drawable.img_bg_14_1797189136403,
        R.drawable.img_bg_15_1797189136639,
        R.drawable.img_bg_16_1797189134988,
        R.drawable.img_bg_17_1797189169967,
        R.drawable.img_bg_18_1797189170328,
        R.drawable.img_bg_19_1797189170936,
        R.drawable.img_bg_20_1797189173438,
        // Nature Grandiose (21..30)
        R.drawable.img_bg_21_1797189173931,
        R.drawable.img_bg_22_1797189175052,
        R.drawable.img_bg_23_1797189172518,
        R.drawable.img_bg_24_1797189188844,
        R.drawable.img_bg_25_1797189188541,
        R.drawable.img_bg_26_1797189186884,
        R.drawable.img_bg_27_1797189202591,
        R.drawable.img_bg_28_1797189201428,
        R.drawable.img_bg_29_1797189201269,
        R.drawable.img_bg_30_1797189201651,
        // Villes Nocturnes (31..40)
        R.drawable.img_bg_31_1797189202560,
        R.drawable.img_bg_32_1797189202564,
        R.drawable.img_bg_33_1797189203471,
        R.drawable.img_bg_34_1797189203675,
        R.drawable.img_bg_35_1797189202732,
        R.drawable.img_bg_36_1797189204413,
        R.drawable.img_bg_37_1797189216388,
        R.drawable.img_bg_38_1797189217138,
        R.drawable.img_bg_39_1797189217290,
        R.drawable.img_bg_40_1797189217180,
        // Science-Fiction & Futur (41..50)
        R.drawable.img_bg_41_1797189219775,
        R.drawable.img_bg_42_1797189217850,
        R.drawable.img_bg_43_1797189220994,
        R.drawable.img_bg_44_1797189221099,
        R.drawable.img_bg_45_1797189221626,
        R.drawable.img_bg_46_1797189219190,
        R.drawable.img_bg_47_1797189233215,
        R.drawable.img_bg_48_1797189245554,
        R.drawable.img_bg_49_1797189244776,
        R.drawable.img_bg_50_1797189246437,
        // Paysages & Architectures d'Exception (51..60)
        R.drawable.img_bg_51_1797189246323,
        R.drawable.img_bg_52_1797189246164,
        R.drawable.img_bg_53_1797189235513,
        R.drawable.img_bg_54_1797189246515,
        R.drawable.img_bg_55_1797189246271,
        R.drawable.img_bg_56_1797189245006,
        R.drawable.img_bg_57_1797189261595,
        R.drawable.img_bg_58_1797189259734,
        R.drawable.img_bg_59_1797189261754,
        R.drawable.img_bg_60_1797189260760
    )

    /**
     * Interleaved luxury sequence cycling smoothly across all 60 distinct scenes
     * (Cinema -> Space -> Nature -> Night Cities -> Sci-Fi -> Luxury Landscapes).
     */
    val interleavedSequence: List<Int> = buildList {
        val groupCount = 6
        val perGroup = 10
        for (i in 0 until perGroup) {
            for (g in 0 until groupCount) {
                add(gallery[g * perGroup + i])
            }
        }
    }

    fun backdropAt(seed: Int): Int {
        val safeIdx = ((seed % gallery.size) + gallery.size) % gallery.size
        return gallery[safeIdx]
    }
}

@Composable
fun CinematicBackdropLayer(
    overrideBackdropUrl: String? = null,
    rotationIntervalSeconds: Int = 60,
    phoneBackdropStyle: PhoneBackdropStyle = PhoneBackdropStyle.PRIVATE_LOUNGE,
    modifier: Modifier = Modifier
) {
    val deviceType = LocalLiliDeviceType.current
    val palette = LiliTheme.colors

    if (deviceType == LiliDeviceType.PHONE &&
        phoneBackdropStyle == PhoneBackdropStyle.MINIMAL_VELVET &&
        overrideBackdropUrl.isNullOrBlank()
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to palette.surfaceVariant.copy(alpha = 0.78f),
                            0.45f to palette.surface,
                            1.0f to palette.background
                        )
                    )
                )
        )
        return
    }

    val sequence = remember { LiliBackdrops.interleavedSequence }
    var currentIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(rotationIntervalSeconds) {
        val intervalMs = (rotationIntervalSeconds.coerceAtLeast(10)) * 1000L
        while (true) {
            delay(intervalMs)
            currentIndex = (currentIndex + 1) % sequence.size
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "ken_burns_motion")
    val slowScale by infiniteTransition.animateFloat(
        initialValue = 1.03f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 30_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "backdrop_scale"
    )
    val subtleDriftX by infiniteTransition.animateFloat(
        initialValue = -16f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 34_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "backdrop_drift_x"
    )
    val subtleDriftY by infiniteTransition.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "backdrop_drift_y"
    )

    Box(modifier = modifier.fillMaxSize().background(palette.background)) {
        val activeTarget: Any = if (!overrideBackdropUrl.isNullOrBlank()) {
            overrideBackdropUrl
        } else {
            sequence[currentIndex]
        }

        Crossfade(
            targetState = activeTarget,
            animationSpec = tween(durationMillis = 1800),
            label = "cinema_backdrop_crossfade"
        ) { target ->
            val motionModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = slowScale
                    scaleY = slowScale
                    translationX = subtleDriftX
                    translationY = subtleDriftY
                }

            when (target) {
                is String -> AsyncImage(
                    model = target,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = motionModifier
                )
                is Int -> Image(
                    painter = painterResource(id = target),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = motionModifier
                )
            }
        }

        // Balanced cinema grading scrim: lets the 60 HD worlds breathe while keeping text crisp
        if (deviceType == LiliDeviceType.PHONE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to palette.background.copy(alpha = 0.56f),
                                0.22f to palette.surface.copy(alpha = 0.14f),
                                0.54f to palette.background.copy(alpha = 0.42f),
                                0.84f to palette.background.copy(alpha = 0.78f),
                                1.0f to palette.background.copy(alpha = 0.90f)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to palette.background.copy(alpha = 0.76f),
                                0.34f to palette.surface.copy(alpha = 0.40f),
                                0.70f to palette.background.copy(alpha = 0.14f),
                                1.0f to palette.background.copy(alpha = 0.28f)
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to palette.background.copy(alpha = 0.58f),
                                0.24f to Color.Transparent,
                                0.68f to palette.background.copy(alpha = 0.24f),
                                1.0f to palette.background.copy(alpha = 0.86f)
                            )
                        )
                    )
            )
        }

        // Subtle atmospheric gold light leak in upper corner
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.primary.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.16f),
                    radius = size.maxDimension * 0.52f
                ),
                center = Offset(size.width * 0.82f, size.height * 0.16f),
                radius = size.maxDimension * 0.52f
            )
        }
    }
}
