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
    val artworkUrl: String = ""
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
        artworkUrl = artworkUrl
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
            artworkUrl = track.artworkUrl
        )
    }
}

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
}

@Database(
    entities = [QueueTrackEntity::class, CustomEqPresetEntity::class],
    version = 2,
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

        @Volatile
        private var INSTANCE: ThorDatabase? = null

        fun getInstance(context: Context): ThorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ThorDatabase::class.java,
                    "thor_amp.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
