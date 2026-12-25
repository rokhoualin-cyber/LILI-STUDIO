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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.LiliTheme
import com.example.ui.theme.LocalLiliDeviceType
import com.example.ui.theme.SoftBlueFocusBorder
import com.example.ui.theme.SoftBlueFocusFill
import com.example.ui.theme.SoftBlueFocusGlow

/**
 * Focus & touch modifier for LILI8K cards and navigation pills.
 * On Android TV, applies the requested soft translucent blue focus highlight & halo
 * when navigating via D-pad remote control.
 */
fun Modifier.liliFocusableCard(
    shape: Shape = RoundedCornerShape(16.dp),
    focusedScale: Float = 1.045f,
    unfocusedBorderColor: Color? = null,
    focusedBorderColor: Color? = null,
    borderWidth: Dp = 1.6.dp,
    onFocused: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val palette = LiliTheme.colors
    val deviceType = LocalLiliDeviceType.current
    val isTvOrTablet = deviceType != LiliDeviceType.PHONE
    val resolvedUnfocused = unfocusedBorderColor ?: palette.textSecondary.copy(alpha = 0.14f)
    val resolvedFocused = focusedBorderColor ?: palette.primary

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(isFocused) {
        if (isFocused && onFocused != null) {
            onFocused()
        }
    }

    val targetScale = if (isFocused) {
        if (deviceType == LiliDeviceType.ANDROID_TV) focusedScale else (focusedScale - 0.015f).coerceAtLeast(1.012f)
    } else 1f

    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tv_focus_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) resolvedFocused else resolvedUnfocused,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tv_focus_border"
    )
    val overlayColor by animateColorAsState(
        targetValue = if (isFocused) {
            if (isTvOrTablet) palette.primary.copy(alpha = 0.10f) else Color.Transparent
        } else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tv_focus_fill"
    )
    val animatedElevation by animateDpAsState(
        targetValue = if (isFocused) 14.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tv_focus_elevation"
    )

    val glowColor = if (isTvOrTablet) palette.secondary.copy(alpha = 0.58f) else palette.secondary.copy(alpha = 0.45f)
    val borderBrush = if (isFocused) {
        Brush.linearGradient(
            listOf(
                palette.primarySoft,
                palette.secondaryLight,
                palette.primary,
                palette.textSecondary.copy(alpha = 0.85f),
                palette.secondary
            )
        )
    } else {
        Brush.linearGradient(listOf(borderColor, borderColor))
    }

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .shadow(
            elevation = animatedElevation,
            shape = shape,
            ambientColor = glowColor,
            spotColor = palette.primary.copy(alpha = 0.52f)
        )
        .clip(shape)
        .background(overlayColor, shape)
        .border(
            BorderStroke(
                width = if (isFocused) borderWidth + 0.6.dp else 0.8.dp,
                brush = borderBrush
            ),
            shape
        )
        .focusable(interactionSource = interactionSource)
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(color = resolvedFocused),
            onClick = onClick
        )
}
