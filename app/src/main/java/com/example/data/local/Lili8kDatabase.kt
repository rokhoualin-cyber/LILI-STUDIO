package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.ChannelSection
import com.example.data.model.SubscriptionType
import com.example.data.model.VodType

class Lili8kConverters {
    @TypeConverter
    fun fromSubscriptionType(value: SubscriptionType): String = value.name

    @TypeConverter
    fun toSubscriptionType(value: String): SubscriptionType =
        runCatching { SubscriptionType.valueOf(value) }.getOrDefault(SubscriptionType.OTHER)

    @TypeConverter
    fun fromChannelSection(value: ChannelSection): String = value.name

    @TypeConverter
    fun toChannelSection(value: String): ChannelSection = ChannelSection.valueOf(value)

    @TypeConverter
    fun fromVodType(value: VodType): String = value.name

    @TypeConverter
    fun toVodType(value: String): VodType = VodType.valueOf(value)
}

@Database(
    entities = [
        SubscriptionEntity::class,
        ChannelEntity::class,
        VodItemEntity::class,
        EpisodeEntity::class,
        FavoriteEntity::class,
        WatchHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Lili8kConverters::class)
abstract class Lili8kDatabase : RoomDatabase() {
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun channelDao(): ChannelDao
    abstract fun vodDao(): VodDao
    abstract fun episodeDao(): EpisodeDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun watchHistoryDao(): WatchHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: Lili8kDatabase? = null

        fun getInstance(context: Context): Lili8kDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    Lili8kDatabase::class.java,
                    "lili8k_iptv.db"
                ).build()
                    .also { INSTANCE = it }
            }
        }
    }
}
