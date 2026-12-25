package com.example

import com.example.ai.LiliCommandRouter
import com.example.ai.LiliSmartCommand
import com.example.data.smart.SmartLauncherBackup
import com.example.ui.components.LiliBackdrops
import com.example.ui.navigation.LiliNavTab
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UltimateUpgradeTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun commandRouter_handlesArabicFrenchEnglishNavigation() {
        assertEquals(LiliSmartCommand.OpenTab(LiliNavTab.LIVE_TV), LiliCommandRouter.parseCommand("افتح القنوات"))
        assertEquals(LiliSmartCommand.OpenTab(LiliNavTab.FILMS), LiliCommandRouter.parseCommand("ouvre films"))
        assertEquals(LiliSmartCommand.OpenTab(LiliNavTab.SERIES), LiliCommandRouter.parseCommand("go to series"))
        assertEquals(LiliSmartCommand.OpenTab(LiliNavTab.SPORT), LiliCommandRouter.parseCommand("افتح الرياضة"))
        assertEquals(LiliSmartCommand.OpenTab(LiliNavTab.ISLAM), LiliCommandRouter.parseCommand("افتح القرآن"))
        assertEquals(LiliSmartCommand.OpenTab(LiliNavTab.RAMADAN), LiliCommandRouter.parseCommand("ramadan"))
        assertEquals(LiliSmartCommand.OpenTab(LiliNavTab.PARAMETRES), LiliCommandRouter.parseCommand("settings"))
    }

    @Test
    fun commandRouter_handlesActionCommands() {
        assertEquals(LiliSmartCommand.ReloadVodOnly, LiliCommandRouter.parseCommand("تحديث الأفلام"))
        assertEquals(LiliSmartCommand.ReloadVodOnly, LiliCommandRouter.parseCommand("recharger vod"))
        assertEquals(LiliSmartCommand.ReloadVodOnly, LiliCommandRouter.parseCommand("reload vod"))
        assertEquals(LiliSmartCommand.OpenScreensaver, LiliCommandRouter.parseCommand("شاشة توقف"))
        assertEquals(LiliSmartCommand.OpenScreensaver, LiliCommandRouter.parseCommand("screensaver"))
        assertEquals(LiliSmartCommand.ReplayIntro, LiliCommandRouter.parseCommand("replay intro"))
        assertEquals(LiliSmartCommand.ReplayIntro, LiliCommandRouter.parseCommand("rejouer intro"))
    }

    @Test
    fun commandRouter_ignoresRegularAiQuestions() {
        val question = "Peux-tu me recommander un bon film de science-fiction sorti récemment avec une belle bande sonore ?"
        assertNull(LiliCommandRouter.parseCommand(question))
        assertNull(LiliCommandRouter.parseCommand(""))
        assertNull(LiliCommandRouter.parseCommand("   "))
    }

    @Test
    fun backupJson_roundTripsNewBackdropSettings() {
        val original = SmartLauncherBackup(
            backdropMotionEnabled = false,
            sectionFixedBackdrops = mapOf("FILMS" to 0, "SPORT" to 20),
            customBackdropUri = "file:///data/user/0/com.aistudio.lili8k.xqmzpk/files/custom_backdrop.jpg"
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<SmartLauncherBackup>(encoded)

        assertFalse(decoded.backdropMotionEnabled)
        assertEquals(mapOf("FILMS" to 0, "SPORT" to 20), decoded.sectionFixedBackdrops)
        assertEquals(original.customBackdropUri, decoded.customBackdropUri)
    }

    @Test
    fun backupJson_backwardsCompatibleWithLegacyPayload() {
        val legacyJson = """{"version":1,"activeProfileId":"family","backdropRotationSeconds":30}"""
        val decoded = json.decodeFromString<SmartLauncherBackup>(legacyJson)
        assertTrue(decoded.backdropMotionEnabled)
        assertTrue(decoded.sectionFixedBackdrops.isEmpty())
        assertNull(decoded.customBackdropUri)
        assertEquals("family", decoded.activeProfileId)
        assertEquals(30, decoded.backdropRotationSeconds)
    }

    @Test
    fun backdrops_has72DistinctScenesIncluding12New3dWebpAndSafeWrap() {
        assertEquals(12, LiliBackdrops.pack3dWebp.size)
        assertEquals(72, LiliBackdrops.gallery.size)
        assertEquals(72, LiliBackdrops.gallery.distinct().size)
        assertEquals(72, LiliBackdrops.interleavedSequence.size)
        assertEquals(LiliBackdrops.gallery[0], LiliBackdrops.backdropAt(0))
        assertEquals(LiliBackdrops.gallery[0], LiliBackdrops.backdropAt(72))
        assertEquals(LiliBackdrops.gallery[71], LiliBackdrops.backdropAt(-1))
        val heroSet = LiliNavTab.entries.map { LiliBackdrops.sectionHeroRes(it.name) }.toSet()
        assertTrue(heroSet.size >= 10)
    }
}
