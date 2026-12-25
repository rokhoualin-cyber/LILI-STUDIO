package com.example.data.model

import kotlinx.serialization.Serializable

enum class SubscriptionType(val labelFr: String) {
    XTREAM("Xtream Codes"),
    M3U("Playlist M3U"),
    M3U8("Flux M3U8"),
    STALKER("Portail Stalker"),
    OTHER("OTT / STB / Autre")
}

enum class ChannelSection {
    LIVE,
    SPORT,
    REPLAY
}

enum class VodType {
    MOVIE,
    SERIES
}

enum class BufferProfile(val labelFr: String, val minBufferMs: Int, val maxBufferMs: Int, val playbackMs: Int) {
    LOW_LATENCY("Faible latence (Direct)", 2500, 12000, 800),
    BALANCED("Équilibré (Recommandé)", 8000, 30000, 1500),
    CINEMA_8K("Cinéma 4K / 8K", 15000, 60000, 2500)
}

@Serializable
data class SubscriptionDraft(
    val name: String,
    val type: String, // "XTREAM", "M3U", "M3U8", "STALKER"
    val serverUrl: String,
    val username: String = "",
    val password: String = "",
    val macAddress: String = "",
    val epgUrl: String = "",
    val expirationDate: String = ""
) {
    fun resolvedType(): SubscriptionType {
        val normalized = type.trim().uppercase().replace('-', '_').replace(' ', '_')
        return when (normalized) {
            "XTREAM", "XTREAM_CODES", "XTREAMCODE", "XTREAMCODES", "XC", "XC_API" ->
                SubscriptionType.XTREAM
            "M3U8", "HLS", "HTTP_LIVE_STREAMING" -> SubscriptionType.M3U8
            "STALKER", "MAG", "MAC", "MINISTRA", "STALKER_PORTAL", "MAG_PORTAL", "MAC_PORTAL" ->
                SubscriptionType.STALKER
            "M3U", "M3U_URL", "M3U_PLAYLIST", "PLAYLIST", "URL" ->
                SubscriptionType.M3U
            // OTT/STB are generic labels, not wire protocols. Detect the actual
            // supported format from the supplied URL and credentials instead of
            // silently saving a playable Xtream/M3U/Stalker subscription as OTHER.
            "OTT", "STB", "OTT_STB", "OTHER", "AUTRE" -> inferFromConnectionDetails()
            else -> inferFromConnectionDetails()
        }
    }

    private fun inferFromConnectionDetails(): SubscriptionType {
        val url = serverUrl.trim().lowercase()
        val hasMac = macAddress.filter { it.isLetterOrDigit() }.length >= 12
        return when {
            url.contains(".m3u8") -> SubscriptionType.M3U8
            url.contains(".m3u") || url.contains("get.php") || url.contains("playlist") ->
                SubscriptionType.M3U
            url.contains("stalker_portal") || url.contains("/c/") || url.endsWith("/portal.php") ||
                (hasMac && username.isBlank() && password.isBlank()) -> SubscriptionType.STALKER
            username.isNotBlank() && password.isNotBlank() -> SubscriptionType.XTREAM
            else -> SubscriptionType.OTHER
        }
    }
}

data class PlaybackRequest(
    val itemKey: String,
    val title: String,
    val subtitle: String,
    val streamUrl: String,
    val imageUrl: String,
    val isLive: Boolean,
    val section: String, // "LIVE", "SPORT", "REPLAY", "MOVIE", "SERIES"
    val subscriptionId: Long = 0L,
    val stalkerCmd: String = "",
    val isAdult: Boolean = false,
    val fallbackUrls: List<String> = emptyList(),
    val initialPositionMs: Long = 0L
)
