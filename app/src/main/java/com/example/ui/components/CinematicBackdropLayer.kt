package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType
import com.example.ui.theme.PhoneBackdropStyle
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * Expandable catalog entry for the LILI8K 3D WebP (1600x900) and HD JPEG (1376x768) cinematic backdrop library.
 */
data class BackdropCatalogItem(
    val index: Int,
    val resId: Int,
    val title: String,
    val pack: String,
    val is3dPack: Boolean
)

object LiliBackdrops {
    /**
     * 12 brand-new bespoke 3D WebP widescreen architectural backdrops
     * tailored to every major LILI8K universe (Cinema, Live TV, Sport, Series,
     * Kids, Documentary, Islamic, Music, Ramadan, Library, Gaming, News).
     */
    val pack3dWebp: List<BackdropCatalogItem> = listOf(
        BackdropCatalogItem(0, R.drawable.bg3d_cinema, "Cinéma IMAX Privé", "Cinéma & Films", true),
        BackdropCatalogItem(1, R.drawable.bg3d_livetv, "Régie Broadcast 8K", "Live TV", true),
        BackdropCatalogItem(2, R.drawable.bg3d_sport, "Stade Nocturne 3D", "Sport", true),
        BackdropCatalogItem(3, R.drawable.bg3d_series, "Penthouse Nuit Noir", "Séries", true),
        BackdropCatalogItem(4, R.drawable.bg3d_kids, "Îles Enchantées 3D", "Kids & Famille", true),
        BackdropCatalogItem(5, R.drawable.bg3d_doc, "Orbite & Nébuleuse", "Documentaires", true),
        BackdropCatalogItem(6, R.drawable.bg3d_islam, "Sanctuaire de Marbre", "Islam / Coran", true),
        BackdropCatalogItem(7, R.drawable.bg3d_music, "Scène Acoustique 3D", "Musique & Radio", true),
        BackdropCatalogItem(8, R.drawable.bg3d_ramadan, "Terrasse aux Lanternes", "Ramadan", true),
        BackdropCatalogItem(9, R.drawable.bg3d_library, "Bibliothèque Cathédrale", "Culture & Livres", true),
        BackdropCatalogItem(10, R.drawable.bg3d_gaming, "Arène Prisme Esports", "Jeux & Tech", true),
        BackdropCatalogItem(11, R.drawable.bg3d_news, "Globe Newsroom 3D", "Actualités", true)
    )

    /**
     * Legacy 60 HD worlds remain fully available in the expandable gallery.
     * Index 0..11 are the NEW 3D WebP flagship scenes, 12..71 are the 60 HD worlds.
     */
    val gallery: List<Int> = pack3dWebp.map { it.resId } + listOf(
        // Cinéma & Films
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
        // Espace & Galaxies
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
        // Nature Grandiose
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
        // Villes Nocturnes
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
        // Science-Fiction & Futur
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
        // Paysages & Architectures d'Exception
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
     * Cycles first across the 12 new bespoke 3D WebP scenes, then interleaves the HD gallery.
     */
    val interleavedSequence: List<Int> = buildList {
        addAll(pack3dWebp.map { it.resId })
        val hd = gallery.drop(pack3dWebp.size)
        val groupCount = 6
        val perGroup = 10
        for (i in 0 until perGroup) {
            for (g in 0 until groupCount) {
                val idx = g * perGroup + i
                if (idx in hd.indices) add(hd[idx])
            }
        }
    }

    fun backdropAt(seed: Int): Int {
        val safeIdx = ((seed % gallery.size) + gallery.size) % gallery.size
        return gallery[safeIdx]
    }

    /**
     * Dedicated 3D WebP backdrop drawable per section for portal cards and stage banners.
     */
    fun sectionHeroRes(tabName: String): Int = when (tabName) {
        "LIVE_TV" -> R.drawable.bg3d_livetv
        "FILMS" -> R.drawable.bg3d_cinema
        "SERIES" -> R.drawable.bg3d_series
        "KIDS" -> R.drawable.bg3d_kids
        "SPORT" -> R.drawable.bg3d_sport
        "REPLAY" -> R.drawable.bg3d_livetv
        "DOCUMENTAIRES" -> R.drawable.bg3d_doc
        "CINEMA" -> R.drawable.bg3d_cinema
        "CULTURE" -> R.drawable.bg3d_library
        "LIVRES" -> R.drawable.bg3d_library
        "MUSIQUE" -> R.drawable.bg3d_music
        "ACTUALITES" -> R.drawable.bg3d_news
        "JEUX" -> R.drawable.bg3d_gaming
        "FAMILLE" -> R.drawable.bg3d_kids
        "ISLAM" -> R.drawable.bg3d_islam
        "RAMADAN" -> R.drawable.bg3d_ramadan
        "FAVORIS" -> R.drawable.bg3d_cinema
        "PARAMETRES" -> R.drawable.bg3d_gaming
        else -> R.drawable.bg3d_cinema
    }

    /**
     * Maps every one of the 19 LILI8K sections to its dedicated 3D backdrop index.
     * ACCUEIL returns null so the home stage smoothly rotates across the 3D & HD worlds.
     */
    fun sectionDefaultBackdropIndex(tabName: String): Int? = when (tabName) {
        "ACCUEIL" -> null
        "LIVE_TV" -> 1     // bg3d_livetv
        "FILMS" -> 0       // bg3d_cinema
        "SERIES" -> 3      // bg3d_series
        "KIDS" -> 4        // bg3d_kids
        "SPORT" -> 2       // bg3d_sport
        "REPLAY" -> 15     // distinct HD cinema-replay scene
        "DOCUMENTAIRES" -> 5 // bg3d_doc
        "CINEMA" -> 12     // distinct HD cinema premiere scene
        "CULTURE" -> 9     // bg3d_library
        "LIVRES" -> 64     // distinct HD architecture/library scene
        "MUSIQUE" -> 7     // bg3d_music
        "ACTUALITES" -> 11 // bg3d_news
        "JEUX" -> 10       // bg3d_gaming
        "FAMILLE" -> 36    // distinct HD serene nature/family world
        "ISLAM" -> 6       // bg3d_islam
        "RAMADAN" -> 8     // bg3d_ramadan
        "FAVORIS" -> 62    // distinct HD luxury landscape
        "PARAMETRES" -> 52 // distinct HD sci-fi control room
        else -> null
    }
}

private data class AmbientParticle(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val phase: Float,
    val isGold: Boolean
)

private val ambientParticles = List(14) { i ->
    AmbientParticle(
        xFrac = ((i * 37) % 97 + 2) / 100f,
        yFrac = ((i * 53) % 93 + 4) / 100f,
        radiusDp = 1.6f + (i % 4) * 0.9f,
        speedFactor = 0.6f + (i % 3) * 0.35f,
        phase = i * 0.78f,
        isGold = i % 3 == 0
    )
}

@Composable
fun CinematicBackdropLayer(
    overrideBackdropUrl: String? = null,
    rotationIntervalSeconds: Int = 60,
    phoneBackdropStyle: PhoneBackdropStyle = PhoneBackdropStyle.PRIVATE_LOUNGE,
    motionEnabled: Boolean = true,
    fixedBackdropIndex: Int? = null,
    customBackdropUri: String? = null,
    modifier: Modifier = Modifier
) {
    val deviceType = LocalLiliDeviceType.current
    val palette = LiliTheme.colors
    val isAppResumed by rememberIsAppResumed()
    val runMotion = motionEnabled && isAppResumed

    if (deviceType == LiliDeviceType.PHONE &&
        phoneBackdropStyle == PhoneBackdropStyle.MINIMAL_VELVET &&
        overrideBackdropUrl.isNullOrBlank() &&
        customBackdropUri.isNullOrBlank() &&
        fixedBackdropIndex == null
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

    LaunchedEffect(rotationIntervalSeconds, fixedBackdropIndex, customBackdropUri, isAppResumed) {
        if (!isAppResumed || fixedBackdropIndex != null || !customBackdropUri.isNullOrBlank()) return@LaunchedEffect
        val intervalMs = (rotationIntervalSeconds.coerceAtLeast(12)) * 1000L
        while (true) {
            delay(intervalMs)
            currentIndex = (currentIndex + 1) % sequence.size
        }
    }

    val slowScale: Float
    val subtleDriftX: Float
    val subtleDriftY: Float
    val particlePhase: Float

    if (runMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "ken_burns_3d_motion")
        val s by infiniteTransition.animateFloat(
            initialValue = 1.03f,
            targetValue = 1.11f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 32_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "backdrop_scale"
        )
        val dx by infiniteTransition.animateFloat(
            initialValue = -18f,
            targetValue = 18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 36_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "backdrop_drift_x"
        )
        val dy by infiniteTransition.animateFloat(
            initialValue = -10f,
            targetValue = 10f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 29_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "backdrop_drift_y"
        )
        val p by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "particle_drift"
        )
        slowScale = s
        subtleDriftX = dx
        subtleDriftY = dy
        particlePhase = p
    } else {
        slowScale = 1.0f
        subtleDriftX = 0f
        subtleDriftY = 0f
        particlePhase = 0f
    }

    Box(modifier = modifier.fillMaxSize().background(palette.background)) {
        val activeTarget: Any = when {
            !overrideBackdropUrl.isNullOrBlank() -> overrideBackdropUrl
            !customBackdropUri.isNullOrBlank() -> customBackdropUri
            fixedBackdropIndex != null -> LiliBackdrops.backdropAt(fixedBackdropIndex)
            else -> sequence[currentIndex]
        }

        val isPreview = LocalInspectionMode.current

        Crossfade(
            targetState = activeTarget,
            animationSpec = tween(durationMillis = if (runMotion) 1400 else 250),
            label = "cinema_backdrop_crossfade"
        ) { target ->
            val motionModifier = if (runMotion) {
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = slowScale
                        scaleY = slowScale
                        translationX = subtleDriftX
                        translationY = subtleDriftY
                    }
            } else {
                Modifier.fillMaxSize()
            }

            val previewPainter = if (isPreview && target is Int) painterResource(id = target) else null
            AsyncImage(
                model = target,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = motionModifier
            )
        }

        // Balanced deep cinema grading scrim: reveals the 3D worlds while keeping typography razor-sharp
        if (deviceType == LiliDeviceType.PHONE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to palette.background.copy(alpha = 0.54f),
                                0.24f to palette.surface.copy(alpha = 0.16f),
                                0.56f to palette.background.copy(alpha = 0.48f),
                                0.86f to palette.background.copy(alpha = 0.82f),
                                1.0f to palette.background.copy(alpha = 0.92f)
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
                                0.0f to palette.background.copy(alpha = 0.72f),
                                0.36f to palette.surface.copy(alpha = 0.36f),
                                0.72f to palette.background.copy(alpha = 0.16f),
                                1.0f to palette.background.copy(alpha = 0.34f)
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
                                0.0f to palette.background.copy(alpha = 0.54f),
                                0.25f to Color.Transparent,
                                0.70f to palette.background.copy(alpha = 0.28f),
                                1.0f to palette.background.copy(alpha = 0.88f)
                            )
                        )
                    )
            )
        }

        // Dual ambient volumetric light glows + subtle drifting cinema dust particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.primary.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(size.width * 0.86f, size.height * 0.14f),
                    radius = size.maxDimension * 0.46f
                ),
                center = Offset(size.width * 0.86f, size.height * 0.14f),
                radius = size.maxDimension * 0.46f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.secondary.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.28f),
                    radius = size.maxDimension * 0.52f
                ),
                center = Offset(size.width * 0.12f, size.height * 0.28f),
                radius = size.maxDimension * 0.52f
            )
            if (runMotion) {
                ambientParticles.forEach { pt ->
                    val angle = particlePhase * pt.speedFactor + pt.phase
                    val x = size.width * pt.xFrac + sin(angle) * 26f
                    val y = size.height * pt.yFrac + cos(angle * 0.8f) * 22f
                    val alpha = 0.16f + 0.14f * ((sin(angle * 1.4f) + 1f) * 0.5f)
                    val color = if (pt.isGold) palette.primarySoft else palette.secondaryLight
                    drawCircle(
                        color = color.copy(alpha = alpha),
                        radius = pt.radiusDp * density,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}
