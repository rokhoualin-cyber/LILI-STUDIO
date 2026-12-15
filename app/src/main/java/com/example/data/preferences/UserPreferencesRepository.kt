package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BufferProfile
import com.example.ui.theme.PhoneBackdropStyle
import com.example.ui.theme.PhoneColorPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private const val DEFAULT_UPDATE_FEED_URL = "https://api.github.com/repos/rokhoualin-cyber/LILI-STUDIO/releases/latest"
private const val LEGACY_UPDATE_FEED_URL = "https://api.github.com/repos/rokhoualin/LILI8K/releases/latest"

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lili8k_settings")

data class UserSettings(
    val parentalEnabled: Boolean = false,
    val hasParentalPin: Boolean = false,
    val parentalPinHash: String = "",
    val lockAdultContent: Boolean = true,
    val lockSettings: Boolean = false,
    val backdropRotationSeconds: Int = 60,
    val phoneColorPreset: PhoneColorPreset = PhoneColorPreset.OBSIDIAN_ROSE_GOLD,
    val phoneBackdropStyle: PhoneBackdropStyle = PhoneBackdropStyle.PRIVATE_LOUNGE,
    val phoneBackdropRotationSeconds: Int = 60,
    val bufferProfile: BufferProfile = BufferProfile.BALANCED,
    val hardwareDecoding: Boolean = true,
    val userAgent: String = "LILI8K-Player/1.0 (Android)",
    // Islamic & Ramadan settings
    val selectedCity: String = "Paris",
    val selectedCountry: String = "France",
    val ramadanIftarAlertEnabled: Boolean = true,
    val ramadanSuhoorAlertEnabled: Boolean = true,
    val prayerAlertsEnabled: Boolean = false,
    // Auto-update settings
    val autoCheckUpdates: Boolean = true,
    val updateFeedUrl: String = DEFAULT_UPDATE_FEED_URL
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val PARENTAL_ENABLED = booleanPreferencesKey("parental_enabled")
        val PARENTAL_PIN_HASH = stringPreferencesKey("parental_pin_hash")
        val LOCK_ADULT_CONTENT = booleanPreferencesKey("lock_adult_content")
        val LOCK_SETTINGS = booleanPreferencesKey("lock_settings")
        val BACKDROP_ROTATION_SEC = intPreferencesKey("backdrop_rotation_sec")
        val PHONE_COLOR_PRESET = stringPreferencesKey("phone_color_preset")
        val PHONE_BACKDROP_STYLE = stringPreferencesKey("phone_backdrop_style")
        val PHONE_BACKDROP_ROTATION_SEC = intPreferencesKey("phone_backdrop_rotation_sec")
        val BUFFER_PROFILE = stringPreferencesKey("buffer_profile")
        val HARDWARE_DECODING = booleanPreferencesKey("hardware_decoding")
        val USER_AGENT = stringPreferencesKey("user_agent")
        val SELECTED_CITY = stringPreferencesKey("selected_city")
        val SELECTED_COUNTRY = stringPreferencesKey("selected_country")
        val RAMADAN_IFTAR_ALERT = booleanPreferencesKey("ramadan_iftar_alert")
        val RAMADAN_SUHOOR_ALERT = booleanPreferencesKey("ramadan_suhoor_alert")
        val PRAYER_ALERTS = booleanPreferencesKey("prayer_alerts")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val UPDATE_FEED_URL = stringPreferencesKey("update_feed_url")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val pinHash = prefs[Keys.PARENTAL_PIN_HASH].orEmpty()
        // Existing installations may still have the former LILI8K feed saved.
        val savedUpdateFeedUrl = prefs[Keys.UPDATE_FEED_URL]
            ?.takeUnless { it == LEGACY_UPDATE_FEED_URL }
            ?: DEFAULT_UPDATE_FEED_URL
        val bufferName = prefs[Keys.BUFFER_PROFILE] ?: BufferProfile.BALANCED.name
        val buffer = runCatching { BufferProfile.valueOf(bufferName) }
            .getOrDefault(BufferProfile.BALANCED)
        val phonePresetName = prefs[Keys.PHONE_COLOR_PRESET] ?: PhoneColorPreset.OBSIDIAN_ROSE_GOLD.name
        val phonePreset = runCatching { PhoneColorPreset.valueOf(phonePresetName) }
            .getOrDefault(PhoneColorPreset.OBSIDIAN_ROSE_GOLD)
        val phoneStyleName = prefs[Keys.PHONE_BACKDROP_STYLE] ?: PhoneBackdropStyle.PRIVATE_LOUNGE.name
        val phoneStyle = runCatching { PhoneBackdropStyle.valueOf(phoneStyleName) }
            .getOrDefault(PhoneBackdropStyle.PRIVATE_LOUNGE)

        UserSettings(
            parentalEnabled = prefs[Keys.PARENTAL_ENABLED] ?: false,
            hasParentalPin = pinHash.isNotBlank(),
            parentalPinHash = pinHash,
            lockAdultContent = prefs[Keys.LOCK_ADULT_CONTENT] ?: true,
            lockSettings = prefs[Keys.LOCK_SETTINGS] ?: false,
            backdropRotationSeconds = prefs[Keys.BACKDROP_ROTATION_SEC] ?: 60,
            phoneColorPreset = phonePreset,
            phoneBackdropStyle = phoneStyle,
            phoneBackdropRotationSeconds = prefs[Keys.PHONE_BACKDROP_ROTATION_SEC] ?: 60,
            bufferProfile = buffer,
            hardwareDecoding = prefs[Keys.HARDWARE_DECODING] ?: true,
            userAgent = prefs[Keys.USER_AGENT] ?: "LILI8K-Player/1.0 (Android)",
            selectedCity = prefs[Keys.SELECTED_CITY] ?: "Paris",
            selectedCountry = prefs[Keys.SELECTED_COUNTRY] ?: "France",
            ramadanIftarAlertEnabled = prefs[Keys.RAMADAN_IFTAR_ALERT] ?: true,
            ramadanSuhoorAlertEnabled = prefs[Keys.RAMADAN_SUHOOR_ALERT] ?: true,
            prayerAlertsEnabled = prefs[Keys.PRAYER_ALERTS] ?: false,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            updateFeedUrl = savedUpdateFeedUrl
        )
    }

    suspend fun setParentalPin(pin: String) {
        val hashed = hashPin(pin)
        context.dataStore.edit { prefs ->
            prefs[Keys.PARENTAL_PIN_HASH] = hashed
            prefs[Keys.PARENTAL_ENABLED] = true
        }
    }

    suspend fun setParentalEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.PARENTAL_ENABLED] = enabled }
    }

    suspend fun setLockAdultContent(locked: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.LOCK_ADULT_CONTENT] = locked }
    }

    suspend fun setLockSettings(locked: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.LOCK_SETTINGS] = locked }
    }

    suspend fun clearParentalPin() {
        context.dataStore.edit { prefs ->
            prefs[Keys.PARENTAL_PIN_HASH] = ""
            prefs[Keys.PARENTAL_ENABLED] = false
            prefs[Keys.LOCK_SETTINGS] = false
        }
    }

    suspend fun setBackdropRotationSeconds(seconds: Int) {
        context.dataStore.edit { prefs -> prefs[Keys.BACKDROP_ROTATION_SEC] = seconds }
    }

    suspend fun setPhoneColorPreset(preset: PhoneColorPreset) {
        context.dataStore.edit { prefs -> prefs[Keys.PHONE_COLOR_PRESET] = preset.name }
    }

    suspend fun setPhoneBackdropStyle(style: PhoneBackdropStyle) {
        context.dataStore.edit { prefs -> prefs[Keys.PHONE_BACKDROP_STYLE] = style.name }
    }

    suspend fun setPhoneBackdropRotationSeconds(seconds: Int) {
        context.dataStore.edit { prefs -> prefs[Keys.PHONE_BACKDROP_ROTATION_SEC] = seconds }
    }

    suspend fun setBufferProfile(profile: BufferProfile) {
        context.dataStore.edit { prefs -> prefs[Keys.BUFFER_PROFILE] = profile.name }
    }

    suspend fun setHardwareDecoding(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.HARDWARE_DECODING] = enabled }
    }

    suspend fun setUserAgent(userAgent: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_AGENT] = userAgent.ifBlank { "LILI8K-Player/1.0 (Android)" }
        }
    }

    suspend fun setIslamicCity(city: String, country: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_CITY] = city.ifBlank { "Paris" }
            prefs[Keys.SELECTED_COUNTRY] = country.ifBlank { "France" }
        }
    }

    suspend fun setRamadanAlerts(iftar: Boolean, suhoor: Boolean, prayer: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.RAMADAN_IFTAR_ALERT] = iftar
            prefs[Keys.RAMADAN_SUHOOR_ALERT] = suhoor
            prefs[Keys.PRAYER_ALERTS] = prayer
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setUpdateFeedUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.UPDATE_FEED_URL] = url.ifBlank { DEFAULT_UPDATE_FEED_URL }
        }
    }

    fun verifyPin(rawPin: String, storedHash: String): Boolean =
        Companion.verifyPin(rawPin, storedHash)

    companion object {
        fun verifyPin(rawPin: String, storedHash: String): Boolean {
            if (storedHash.isBlank()) return true
            return hashPin(rawPin) == storedHash
        }

        fun hashPin(pin: String): String {
            val salted = "lili8k_pin_v1:$pin"
            val digest = MessageDigest.getInstance("SHA-256").digest(salted.toByteArray())
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
