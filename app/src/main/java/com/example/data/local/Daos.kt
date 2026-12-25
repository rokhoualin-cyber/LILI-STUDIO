package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ChannelSection
import com.example.data.model.VodType
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY isActive DESC, name COLLATE NOCASE ASC, expirationDate ASC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<SubscriptionEntity?>

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun getById(id: Long): SubscriptionEntity?

    @Query("SELECT * FROM subscriptions WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveOnce(): SubscriptionEntity?

    @Query("SELECT * FROM subscriptions")
    suspend fun getAllOnce(): List<SubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subscription: SubscriptionEntity): Long

    @Update
    suspend fun update(subscription: SubscriptionEntity)

    @Query("UPDATE subscriptions SET isActive = (id = :activeId)")
    suspend fun setActive(activeId: Long)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ChannelDao {
    @Query(
        "SELECT * FROM channels " +
            "WHERE subscriptionId IN (SELECT id FROM subscriptions WHERE isActive = 1) " +
            "ORDER BY channelNumber ASC, name ASC"
    )
    fun observeAll(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE subscriptionId IN (SELECT id FROM subscriptions WHERE isActive = 1) ORDER BY channelNumber ASC, name ASC LIMIT :limit")
    fun observeHomePreview(limit: Int): Flow<List<ChannelEntity>>

    @Query(
        "SELECT * FROM channels " +
            "WHERE section = :section " +
            "AND subscriptionId IN (SELECT id FROM subscriptions WHERE isActive = 1) " +
            "ORDER BY channelNumber ASC, name ASC"
    )
    fun observeBySection(section: ChannelSection): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE section = :section AND subscriptionId IN (SELECT id FROM subscriptions WHERE isActive = 1) ORDER BY channelNumber ASC, name ASC LIMIT :limit")
    fun observePreviewBySection(section: ChannelSection, limit: Int): Flow<List<ChannelEntity>>

    @Query("SELECT COUNT(*) FROM channels WHERE section = :section AND subscriptionId IN (SELECT id FROM subscriptions WHERE isActive = 1)")
    fun observeCountBySection(section: ChannelSection): Flow<Int>

    @Query("SELECT * FROM channels WHERE subscriptionId = :subscriptionId ORDER BY channelNumber ASC, name ASC")
    suspend fun getBySubscriptionOnce(subscriptionId: Long): List<ChannelEntity>

    @Query("SELECT * FROM channels WHERE id = :id")
    suspend fun getById(id: Long): ChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<ChannelEntity>)

    @Query("DELETE FROM channels WHERE subscriptionId = :subscriptionId")
    suspend fun deleteBySubscription(subscriptionId: Long)
}

@Dao
interface VodDao {
    @Query(
        "SELECT * FROM vod_items " +
            "WHERE subscriptionId IN (SELECT id FROM subscriptions WHERE isActive = 1) " +
            "ORDER BY isFeatured DESC, id ASC"
    )
    fun observeAll(): Flow<List<VodItemEntity>>

    @Query(
        "SELECT * FROM vod_items " +
            "WHERE mediaType = :type " +
            "AND subscriptionId IN (SELECT id FROM subscriptions WHERE isActive = 1) " +
            "ORDER BY isFeatured DESC, id ASC"
    )
    fun observeByType(type: VodType): Flow<List<VodItemEntity>>

    @Query("SELECT * FROM vod_items WHERE mediaType = :type AND subscriptionId IN (SELECT id FROM subscriptions WHERE isActive = 1) ORDER BY isFeatured DESC, id ASC LIMIT :limit")
    fun observePreviewByType(type: VodType, limit: Int): Flow<List<VodItemEntity>>

    @Query("SELECT * FROM vod_items WHERE subscriptionId = :subscriptionId ORDER BY isFeatured DESC, id ASC")
    suspend fun getBySubscriptionOnce(subscriptionId: Long): List<VodItemEntity>

    @Query("SELECT * FROM vod_items WHERE id = :id")
    suspend fun getById(id: Long): VodItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<VodItemEntity>)

    @Query("DELETE FROM vod_items WHERE subscriptionId = :subscriptionId")
    suspend fun deleteBySubscription(subscriptionId: Long)

    @Query("DELETE FROM vod_items WHERE subscriptionId = :subscriptionId AND mediaType = :type")
    suspend fun deleteBySubscriptionAndType(subscriptionId: Long, type: VodType)
}

@Dao
interface EpisodeDao {
    @Query("SELECT * FROM episodes WHERE subscriptionId = :subId AND seriesExternalId = :seriesExternalId ORDER BY seasonNumber ASC, episodeNumber ASC")
    fun observeEpisodes(subId: Long, seriesExternalId: String): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE subscriptionId = :subId AND seriesExternalId = :seriesExternalId ORDER BY seasonNumber ASC, episodeNumber ASC")
    suspend fun getEpisodesOnce(subId: Long, seriesExternalId: String): List<EpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(episodes: List<EpisodeEntity>)

    @Query("DELETE FROM episodes WHERE subscriptionId = :subscriptionId AND seriesExternalId = :seriesExternalId")
    suspend fun deleteForSeries(subscriptionId: Long, seriesExternalId: String)

    @Query("DELETE FROM episodes WHERE subscriptionId = :subscriptionId")
    suspend fun deleteBySubscription(subscriptionId: Long)
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE itemKey = :key)")
    fun observeIsFavorite(key: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE itemKey = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY updatedAt DESC LIMIT 20")
    fun observeRecent(): Flow<List<WatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}
