package com.example

import com.example.data.preferences.UserSettings
import com.example.ui.components.LiliBackdrops
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LiliDeviceType
import com.example.ui.theme.MidnightSapphire
import com.example.ui.theme.PhoneColorPreset
import com.example.ui.theme.PhoneObsidian
import com.example.ui.theme.PhoneRoseGold
import com.example.ui.theme.TvPalette
import com.example.ui.theme.classifyDeviceType
import com.example.ui.theme.phonePaletteFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DeviceThemeIsolationTest {

    @Test
    fun `android tv palette preserves sapphire and champagne gold colors`() {
        assertEquals(MidnightSapphire, TvPalette.background)
        assertEquals(DeepNavy, TvPalette.surface)
        assertEquals(ChampagneGold, TvPalette.primary)
    }

    @Test
    fun `phone palette is independent and distinct from android tv palette`() {
        val phoneDefault = phonePaletteFor(PhoneColorPreset.OBSIDIAN_ROSE_GOLD)
        assertEquals(PhoneObsidian, phoneDefault.background)
        assertEquals(PhoneRoseGold, phoneDefault.primary)
        assertNotEquals(TvPalette.background, phoneDefault.background)
        assertNotEquals(TvPalette.primary, phoneDefault.primary)

        PhoneColorPreset.entries.forEach { preset ->
            val palette = phonePaletteFor(preset)
            assertNotEquals(TvPalette.background, palette.background)
            assertNotEquals(TvPalette.primary, palette.primary)
        }
    }

    @Test
    fun `device profile classifies phone, tablet, and android tv accurately`() {
        assertEquals(LiliDeviceType.ANDROID_TV, classifyDeviceType(isTelevision = true, smallestScreenWidthDp = 540))
        assertEquals(LiliDeviceType.ANDROID_TV, classifyDeviceType(isTelevision = true, smallestScreenWidthDp = 1080))
        assertEquals(LiliDeviceType.PHONE, classifyDeviceType(isTelevision = false, smallestScreenWidthDp = 390))
        assertEquals(LiliDeviceType.TABLET, classifyDeviceType(isTelevision = false, smallestScreenWidthDp = 720))
    }

    @Test
    fun `backdrop gallery includes 72 distinct worlds and defaults to 60s rotation`() {
        assertEquals(12, LiliBackdrops.pack3dWebp.size)
        assertEquals(72, LiliBackdrops.gallery.size)
        assertEquals(72, LiliBackdrops.gallery.distinct().size)
        assertEquals(72, LiliBackdrops.interleavedSequence.distinct().size)
        val defaults = UserSettings()
        assertEquals(60, defaults.backdropRotationSeconds)
        assertEquals(60, defaults.phoneBackdropRotationSeconds)
    }
}
