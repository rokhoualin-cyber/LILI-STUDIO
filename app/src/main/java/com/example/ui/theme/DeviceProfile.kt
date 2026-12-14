package com.example.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.staticCompositionLocalOf

enum class LiliDeviceType {
    PHONE,
    TABLET,
    ANDROID_TV
}

val LocalLiliDeviceType = staticCompositionLocalOf { LiliDeviceType.ANDROID_TV }

fun resolveDeviceType(context: Context, smallestScreenWidthDp: Int): LiliDeviceType {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isTelevision = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    return classifyDeviceType(isTelevision = isTelevision, smallestScreenWidthDp = smallestScreenWidthDp)
}

fun classifyDeviceType(isTelevision: Boolean, smallestScreenWidthDp: Int): LiliDeviceType {
    return when {
        isTelevision -> LiliDeviceType.ANDROID_TV
        smallestScreenWidthDp in 1 until 600 -> LiliDeviceType.PHONE
        else -> LiliDeviceType.TABLET
    }
}
