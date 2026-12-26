package com.thoramp.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.thoramp.audio.EqPreset
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "queue_tracks")
data class QueueTrackEntity(
    @PrimaryKey val id: String,
    val position: Int,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val fileName: String,
    val durationMs: Long,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val channelCount: Int,
    val mimeType: String,
    val folderName: String,
    val isStream: Boolean = false,
    val artworkUrl: String = "",
    val sourceType: String = "LOCAL",
    val parentId: String = "",
    val publishedAt: Long = 0L,
    val downloadedPath: String = "",
    val played: Boolean = false
) {
    fun toTrack(): Track = Track(
        id = id,
        uri = uri,
        title = title,
        artist = artist,
        album = album,
        fileName = fileName,
        durationMs = durationMs,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        channelCount = channelCount,
        mimeType = mimeType,
        folderName = folderName,
        isStream = isStream,
        artworkUrl = artworkUrl,
        sourceType = SourceType.entries.firstOrNull { it.name == sourceType } ?: SourceType.LOCAL,
        parentId = parentId,
        publishedAt = publishedAt,
        downloadedPath = downloadedPath,
        played = played
    )

    companion object {
        fun fromTrack(track: Track, position: Int): QueueTrackEntity = QueueTrackEntity(
            id = track.id,
            position = position,
            uri = track.uri,
            title = track.title,
            artist = track.artist,
            album = track.album,
            fileName = track.fileName,
            durationMs = track.durationMs,
            bitrateKbps = track.bitrateKbps,
            sampleRateHz = track.sampleRateHz,
            channelCount = track.channelCount,
            mimeType = track.mimeType,
            folderName = track.folderName,
            isStream = track.isStream,
            artworkUrl = track.artworkUrl,
            sourceType = track.sourceType.name,
            parentId = track.parentId,
            publishedAt = track.publishedAt,
            downloadedPath = track.downloadedPath,
            played = track.played
        )
    }
}

@Entity(tableName = "podcast_feeds")
data class PodcastFeedEntity(
    @PrimaryKey val feedUrl: String,
    val title: String,
    val author: String,
    val artworkUrl: String,
    val description: String,
    val etag: String,
    val lastModified: String,
    val lastFetched: Long,
    val autoRefresh: Boolean = false
)

@Entity(tableName = "custom_eq_presets")
data class CustomEqPresetEntity(
    @PrimaryKey val name: String,
    val preampDb: Float,
    val bandGainsCsv: String
) {
    fun toEqPreset(): EqPreset {
        val parsed = bandGainsCsv.split(",").mapNotNull { it.trim().toFloatOrNull() }
        val normalized = List(EqPreset.BAND_COUNT) { idx -> parsed.getOrElse(idx) { 0f } }
        return EqPreset(name = name, preampDb = preampDb, bandGainsDb = normalized, isBuiltIn = false)
    }

    companion object {
        fun fromEqPreset(preset: EqPreset): CustomEqPresetEntity = CustomEqPresetEntity(
            name = preset.name,
            preampDb = preset.preampDb,
            bandGainsCsv = preset.bandGainsDb.joinToString(",")
        )
    }
}

@Dao
interface ThorDao {
    @Query("SELECT * FROM queue_tracks ORDER BY position ASC")
    suspend fun getQueueOnce(): List<QueueTrackEntity>

    @Query("DELETE FROM queue_tracks")
    suspend fun clearQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueue(items: List<QueueTrackEntity>)

    @Transaction
    suspend fun replaceQueue(tracks: List<Track>) {
        clearQueue()
        if (tracks.isNotEmpty()) {
            insertQueue(tracks.mapIndexed { idx, t -> QueueTrackEntity.fromTrack(t, idx) })
        }
    }

    @Query("SELECT * FROM custom_eq_presets ORDER BY name ASC")
    fun observeCustomPresets(): Flow<List<CustomEqPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomPreset(entity: CustomEqPresetEntity)

    @Query("DELETE FROM custom_eq_presets WHERE name = :name")
    suspend fun deleteCustomPreset(name: String)

    @Query("SELECT * FROM podcast_feeds ORDER BY title ASC")
    suspend fun getPodcastFeeds(): List<PodcastFeedEntity>

    @Query("SELECT * FROM podcast_feeds ORDER BY title ASC")
    fun observePodcastFeeds(): Flow<List<PodcastFeedEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPodcastFeed(entity: PodcastFeedEntity)

    @Query("DELETE FROM podcast_feeds WHERE feedUrl = :feedUrl")
    suspend fun deletePodcastFeed(feedUrl: String)
}

@Database(
    entities = [QueueTrackEntity::class, CustomEqPresetEntity::class, PodcastFeedEntity::class],
    version = 4,
    exportSchema = false
)
abstract class ThorDatabase : RoomDatabase() {
    abstract fun thorDao(): ThorDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE queue_tracks ADD COLUMN isStream INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE queue_tracks ADD COLUMN artworkUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE queue_tracks ADD COLUMN downloadedPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE queue_tracks ADD COLUMN played INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE queue_tracks ADD COLUMN sourceType TEXT NOT NULL DEFAULT 'LOCAL'")
                db.execSQL("ALTER TABLE queue_tracks ADD COLUMN parentId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE queue_tracks ADD COLUMN publishedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE queue_tracks SET sourceType = 'RADIO' WHERE isStream = 1")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS podcast_feeds (" +
                        "feedUrl TEXT NOT NULL PRIMARY KEY, " +
                        "title TEXT NOT NULL, " +
                        "author TEXT NOT NULL, " +
                        "artworkUrl TEXT NOT NULL, " +
                        "description TEXT NOT NULL, " +
                        "etag TEXT NOT NULL, " +
                        "lastModified TEXT NOT NULL, " +
                        "lastFetched INTEGER NOT NULL, " +
                        "autoRefresh INTEGER NOT NULL)"
                )
            }
        }

        @Volatile
        private var INSTANCE: ThorDatabase? = null

        fun getInstance(context: Context): ThorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ThorDatabase::class.java,
                    "thor_amp.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { INSTANCE = it }
            }
        }
    }
}
