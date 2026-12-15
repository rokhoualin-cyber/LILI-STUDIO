package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.ChannelSection
import com.example.data.model.SubscriptionType
import com.example.data.model.VodType

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: SubscriptionType,
    val serverUrl: String,
    val username: String = "",
    val password: String = "",
    val macAddress: String = "",
    val epgUrl: String = "",
    val status: String = "Actif",
    val expirationDate: String = "Illimité",
    val maxConnections: Int = 1,
    val isActive: Boolean = true,
    val isDemo: Boolean = false,
    val lastSyncedAt: Long = System.currentTimeMillis(),
    val channelCount: Int = 0,
    val movieCount: Int = 0,
    val seriesCount: Int = 0
)

@Entity(
    tableName = "channels",
    indices = [Index(value = ["subscriptionId", "channelNumber", "name"]), Index(value = ["subscriptionId", "section", "channelNumber", "name"]), Index(value = ["subscriptionId", "category", "channelNumber", "name"])]
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subscriptionId: Long,
    val externalId: String,
    val name: String,
    val category: String,
    val section: ChannelSection,
    val streamUrl: String,
    val logoUrl: String = "",
    val epgChannelId: String = "",
    val currentProgram: String = "",
    val nextProgram: String = "",
    val catchupDays: Int = 0,
    val catchupUrlTemplate: String = "",
    val isAdult: Boolean = false,
    val qualityBadge: String = "HD",
    val channelNumber: Int = 0,
    val stalkerCmd: String = ""
)

@Entity(
    tableName = "vod_items",
    indices = [Index(value = ["subscriptionId", "isFeatured", "id"]), Index(value = ["subscriptionId", "mediaType", "isFeatured", "id"])]
)
data class VodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subscriptionId: Long,
    val externalId: String,
    val mediaType: VodType,
    val title: String,
    val category: String,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val streamUrl: String = "",
    val year: String = "",
    val duration: String = "",
    val rating: String = "",
    val genre: String = "",
    val director: String = "",
    val cast: String = "",
    val synopsis: String = "",
    val isFeatured: Boolean = false,
    val isAdult: Boolean = false,
    val qualityBadge: String = "4K",
    val stalkerCmd: String = ""
)

@Entity(
    tableName = "episodes",
    indices = [Index(value = ["subscriptionId", "seriesExternalId", "seasonNumber", "episodeNumber"])]
)
data class EpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subscriptionId: Long,
    val seriesExternalId: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val duration: String = "",
    val synopsis: String = "",
    val streamUrl: String,
    val stillUrl: String = ""
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val itemKey: String,
    val itemType: String, // "CHANNEL", "MOVIE", "SERIES"
    val refId: Long,
    val title: String,
    val subtitle: String,
    val imageUrl: String,
    val streamUrl: String,
    val isAdult: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val itemKey: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String,
    val streamUrl: String,
    val itemType: String,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)
