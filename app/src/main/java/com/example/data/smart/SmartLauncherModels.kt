package com.example.data.smart

import kotlinx.serialization.Serializable

@Serializable
data class SmartProfile(
    val id: String,
    val name: String,
    val accentHex: Long = 0xFFF3E27A,
    val isKidsMode: Boolean = false
)

@Serializable
data class AppFolder(
    val id: String,
    val name: String,
    val packageNames: List<String> = emptyList(),
    val isAutoCategory: Boolean = false
)

@Serializable
data class RemoteShortcut(
    val keyLabel: String,
    val targetRouteName: String
)

@Serializable
data class SmartLauncherBackup(
    val version: Int = 1,
    val favoriteApps: List<String> = emptyList(),
    val hiddenApps: List<String> = emptyList(),
    val lockedApps: List<String> = emptyList(),
    val customFolders: List<AppFolder> = emptyList(),
    val profiles: List<SmartProfile> = emptyList(),
    val activeProfileId: String = "default",
    val watchLaterKeys: List<String> = emptyList(),
    val recommendationsEnabled: Boolean = true,
    val episodeRemindersEnabled: Boolean = false,
    val screensaverEnabled: Boolean = true,
    val screensaverTimeoutMinutes: Int = 5,
    val remoteShortcuts: List<RemoteShortcut> = emptyList(),
    val backdropRotationSeconds: Int = 60,
    val backdropMotionEnabled: Boolean = true,
    val sectionFixedBackdrops: Map<String, Int> = emptyMap(),
    val customBackdropUri: String? = null
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val category: String
)

data class WeatherSnapshot(
    val tempCelsius: Int,
    val conditionFr: String,
    val cityName: String
)

data class SystemMemorySnapshot(
    val usedRamMb: Long,
    val totalRamMb: Long,
    val cacheSizeMb: Double,
    val freeStorageGb: Double,
    val totalStorageGb: Double
)
