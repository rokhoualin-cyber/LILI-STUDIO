package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.room.TypeConverter
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 2,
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
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_channels_subscriptionId_channelNumber_name ON channels(subscriptionId, channelNumber, name)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_channels_subscriptionId_section_channelNumber_name ON channels(subscriptionId, section, channelNumber, name)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_channels_subscriptionId_category_channelNumber_name ON channels(subscriptionId, category, channelNumber, name)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vod_items_subscriptionId_isFeatured_id ON vod_items(subscriptionId, isFeatured, id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_vod_items_subscriptionId_mediaType_isFeatured_id ON vod_items(subscriptionId, mediaType, isFeatured, id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_episodes_subscriptionId_seriesExternalId_seasonNumber_episodeNumber ON episodes(subscriptionId, seriesExternalId, seasonNumber, episodeNumber)")
            }
        }

        @Volatile
        private var INSTANCE: Lili8kDatabase? = null

        fun getInstance(context: Context): Lili8kDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    Lili8kDatabase::class.java,
                    "lili8k_iptv.db"
                ).addMigrations(MIGRATION_1_2).build()
                    .also { INSTANCE = it }
            }
        }
    }
}
