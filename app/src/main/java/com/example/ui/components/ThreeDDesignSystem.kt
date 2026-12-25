package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType

/**
 * Tracks whether the host lifecycle is actively resumed so ambient 3D animations
 * and drifting backdrops pause cleanly when the user leaves the screen.
 */
@Composable
fun rememberIsAppResumed(): State<Boolean> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val isResumed = remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed.value = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed.value = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return isResumed
}

/**
 * Lightweight 3D perspective tilt & specular rim focus modifier for TV D-pad and touch cards.
 * Uses GPU-accelerated graphicsLayer properties with zero layout thrash.
 */
fun Modifier.lili3dTiltCard(
    shape: Shape = RoundedCornerShape(22.dp),
    tiltYDegrees: Float = 0f,
    focusedScale: Float = 1.055f,
    unfocusedBorderColor: Color? = null,
    onFocused: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val isTv = deviceType == LiliDeviceType.ANDROID_TV
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(isFocused) {
        if (isFocused && onFocused != null) onFocused()
    }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) (if (isTv) focusedScale else 1.02f) else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "lili_3d_scale"
    )
    val rotY by animateFloatAsState(
        targetValue = if (isFocused) (if (tiltYDegrees == 0f) -2.5f else 0f) else tiltYDegrees,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lili_3d_roty"
    )
    val rotX by animateFloatAsState(
        targetValue = if (isFocused) 1.6f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lili_3d_rotx"
    )
    val elevation by animateDpAsState(
        targetValue = if (isFocused) 20.dp else 6.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lili_3d_elev"
    )
    val rimAlpha by animateFloatAsState(
        targetValue = if (isFocused) 0.92f else 0.34f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lili_3d_rim"
    )
    val glowColor by animateColorAsState(
        targetValue = if (isFocused) palette.secondary.copy(alpha = 0.65f) else palette.background.copy(alpha = 0.45f),
        label = "lili_3d_glow"
    )
    val resolvedBorderBrush = if (isFocused) {
        Brush.linearGradient(
            listOf(
                palette.primarySoft,
                palette.secondaryLight,
                palette.primary,
                Color.White.copy(alpha = 0.72f)
            )
        )
    } else {
        val base = unfocusedBorderColor ?: palette.textSecondary.copy(alpha = 0.24f)
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = rimAlpha * 0.45f),
                base,
                palette.secondary.copy(alpha = 0.16f)
            )
        )
    }

    this
        .graphicsLayer {
            cameraDistance = 14f * density
            scaleX = scale
            scaleY = scale
            rotationY = rotY
            rotationX = rotX
        }
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = glowColor,
            spotColor = if (isFocused) palette.primary.copy(alpha = 0.58f) else Color.Black.copy(alpha = 0.6f)
        )
        .clip(shape)
        .border(
            BorderStroke(width = if (isFocused) 1.8.dp else 0.95.dp, brush = resolvedBorderBrush),
            shape = shape
        )
        .focusable(interactionSource = interactionSource)
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(color = palette.primary),
            onClick = onClick
        )
}

/**
 * Sculpted 3D glass prism container featuring an angled specular top light sheen
 * and subtle recessed bottom shadow for real physical depth.
 */
@Composable
fun Lili3DPrismPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    accentColor: Color? = null,
    elevation: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LiliTheme.colors
    val accent = accentColor ?: palette.secondaryLight
    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = palette.secondary.copy(alpha = 0.34f),
                spotColor = Color.Black.copy(alpha = 0.72f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to palette.surfaceGlassElevated.copy(alpha = 0.92f),
                        0.55f to palette.surface.copy(alpha = 0.86f),
                        1.0f to palette.background.copy(alpha = 0.90f)
                    )
                )
            )
            .drawBehind {
                // Specular diagonal glass highlight across upper edge
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.09f),
                            accent.copy(alpha = 0.07f),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.7f, size.height * 0.65f)
                    )
                )
            }
            .border(
                BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            palette.primary.copy(alpha = 0.62f),
                            accent.copy(alpha = 0.38f),
                            palette.textSecondary.copy(alpha = 0.22f),
                            palette.primary.copy(alpha = 0.35f)
                        )
                    )
                ),
                shape = shape
            ),
        content = content
    )
}

/**
 * Full-bleed 3D cinematic stage banner with async WebP backdrop decoding,
 * depth vignette, specular metallic horizon rim, and flexible overlay content.
 */
@Composable
fun Lili3DStageBanner(
    backdropRes: Int,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    accentTint: Color? = null,
    scrimStrength: Float = 0.84f,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LiliTheme.colors
    val accent = accentTint ?: palette.secondary
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(id = backdropRes)
    } else null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 20.dp,
                shape = shape,
                ambientColor = accent.copy(alpha = 0.42f),
                spotColor = Color.Black.copy(alpha = 0.75f)
            )
            .clip(shape)
            .background(palette.background)
            .border(
                BorderStroke(
                    width = 1.15.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            palette.primary.copy(alpha = 0.76f),
                            Color.White.copy(alpha = 0.34f),
                            palette.secondaryLight.copy(alpha = 0.50f),
                            palette.primary.copy(alpha = 0.42f)
                        )
                    )
                ),
                shape = shape
            )
    ) {
        AsyncImage(
            model = backdropRes,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to palette.background.copy(alpha = scrimStrength),
                            0.50f to palette.surface.copy(alpha = scrimStrength * 0.72f),
                            1.0f to palette.background.copy(alpha = scrimStrength * 0.34f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to accent.copy(alpha = 0.14f),
                            0.45f to Color.Transparent,
                            1.0f to palette.background.copy(alpha = scrimStrength * 0.90f)
                        )
                    )
                )
        )
        // Subtle metallic specular top edge
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(1.5.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), palette.primarySoft.copy(alpha = 0.65f), Color.Transparent)
                    )
                )
        )
        content()
    }
}

/**
 * Glowing 3D sculpted spherical/squircle icon orb with specular dome reflection.
 */
@Composable
fun Lili3DOrbIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    accentColor: Color? = null,
    iconTint: Color? = null,
    contentDescription: String? = null,
    circular: Boolean = false
) {
    val palette = LiliTheme.colors
    val accent = accentColor ?: palette.secondary
    val shape: Shape = if (circular) CircleShape else RoundedCornerShape((size.value * 0.32f).dp)
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = accent.copy(alpha = 0.55f),
                spotColor = palette.primary.copy(alpha = 0.38f)
            )
            .clip(shape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        palette.primarySoft.copy(alpha = 0.28f),
                        accent.copy(alpha = 0.42f),
                        palette.background.copy(alpha = 0.92f)
                    ),
                    center = Offset(12f, 8f)
                )
            )
            .border(
                BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.55f), palette.primary.copy(alpha = 0.60f), accent.copy(alpha = 0.40f))
                    )
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint ?: palette.primarySoft,
            modifier = Modifier.size((size.value * 0.5f).dp)
        )
    }
}

/**
 * Floating 3D glass metric tile displaying key section figures with glowing depth.
 */
@Composable
fun Lili3DMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentColor: Color? = null
) {
    val palette = LiliTheme.colors
    val accent = accentColor ?: palette.secondaryLight
    Lili3DPrismPanel(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        accentColor = accent,
        elevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Lili3DOrbIcon(icon = icon, size = 36.dp, accentColor = accent)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Visual 3D portal card backed by a section's actual 3D WebP world thumbnail.
 */
@Composable
fun Lili3DPortalCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    backdropRes: Int,
    modifier: Modifier = Modifier,
    height: Dp = 116.dp,
    badgeText: String? = null,
    accentColor: Color? = null,
    onClick: () -> Unit
) {
    val palette = LiliTheme.colors
    val accent = accentColor ?: palette.secondaryLight
    val previewPainter = if (LocalInspectionMode.current) painterResource(id = backdropRes) else null

    Box(
        modifier = modifier
            .height(height)
            .lili3dTiltCard(
                shape = RoundedCornerShape(22.dp),
                focusedScale = 1.055f,
                unfocusedBorderColor = accent.copy(alpha = 0.35f),
                onClick = onClick
            )
    ) {
        AsyncImage(
            model = backdropRes,
            contentDescription = title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to palette.background.copy(alpha = 0.24f),
                            0.42f to palette.background.copy(alpha = 0.56f),
                            1.0f to palette.background.copy(alpha = 0.92f)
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
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.5f), Color.Transparent))
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .align(Alignment.TopStart),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Lili3DOrbIcon(icon = icon, size = 34.dp, accentColor = accent)
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    color = palette.background.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(0.75.dp, palette.primary.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primarySoft,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.primarySoft.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
