package com.example.data.local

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
import com.example.data.model.CloudPlaylist
import com.example.data.model.CloudTrack
import com.example.data.model.HotCuePoint
import com.example.data.model.RecordedMix
import com.example.data.model.SavedLoop
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val sourceType: String,
    val mediaUri: String?,
    val builtinAssetId: String?,
    val artworkKey: String,
    val vjPreset: String,
    val durationMs: Long,
    val bpm: Double,
    val musicalKey: String,
    val camelotCode: String,
    val beatGridOffsetMs: Long,
    val autoGainDb: Double,
    val waveformBands: String,
    val hotCuesJson: String,
    val savedLoopsJson: String,
    val playCount: Long,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val trackIdsJson: String,
    val automixEnabled: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "recorded_mixes")
data class RecordedMixEntity(
    @PrimaryKey val id: String,
    val title: String,
    val durationMs: Long,
    val averageBpm: Double,
    val trackTitlesJson: String,
    val localWavPath: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tracks: List<TrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(track: TrackEntity)

    @Query("UPDATE tracks SET hotCuesJson = :hotCuesJson, savedLoopsJson = :savedLoopsJson, updatedAtMs = :updatedAtMs WHERE id = :trackId")
    suspend fun updateCuesAndLoops(trackId: String, hotCuesJson: String, savedLoopsJson: String, updatedAtMs: Long)

    @Query("UPDATE tracks SET playCount = playCount + 1, updatedAtMs = :updatedAtMs WHERE id = :trackId")
    suspend fun incrementPlayCount(trackId: String, updatedAtMs: Long)

    @Query("DELETE FROM tracks WHERE id = :trackId")
    suspend fun deleteById(trackId: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(playlists: List<PlaylistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET trackIdsJson = :trackIdsJson, automixEnabled = :automixEnabled, updatedAtMs = :updatedAtMs WHERE id = :playlistId")
    suspend fun updateTracks(playlistId: String, trackIdsJson: String, automixEnabled: Boolean, updatedAtMs: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deleteById(playlistId: String)
}

@Dao
interface RecordedMixDao {
    @Query("SELECT * FROM recorded_mixes ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<RecordedMixEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(mix: RecordedMixEntity)

    @Query("DELETE FROM recorded_mixes WHERE id = :mixId")
    suspend fun deleteById(mixId: String)
}

@Database(
    entities = [TrackEntity::class, PlaylistEntity::class, RecordedMixEntity::class],
    version = 1,
    exportSchema = false
)
abstract class DeckFlowDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun recordedMixDao(): RecordedMixDao

    companion object {
        @Volatile
        private var INSTANCE: DeckFlowDatabase? = null

        fun getInstance(context: Context): DeckFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DeckFlowDatabase::class.java,
                    "deckflow_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

internal object LocalModelMappers {
    fun encodeHotCues(cues: List<HotCuePoint>): String {
        val arr = JSONArray()
        for (c in cues.take(8)) {
            arr.put(
                JSONObject().apply {
                    put("index", c.index)
                    put("positionMs", c.positionMs)
                    put("label", c.label)
                    put("colorHex", c.colorHex)
                }
            )
        }
        return arr.toString()
    }

    fun decodeHotCues(json: String): List<HotCuePoint> {
        return try {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                HotCuePoint(
                    index = obj.optLong("index", 0L),
                    positionMs = obj.optLong("positionMs", 0L),
                    label = obj.optString("label", ""),
                    colorHex = obj.optString("colorHex", "#00E5FF")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeSavedLoops(loops: List<SavedLoop>): String {
        val arr = JSONArray()
        for (l in loops.take(8)) {
            arr.put(
                JSONObject().apply {
                    put("index", l.index)
                    put("startMs", l.startMs)
                    put("endMs", l.endMs)
                    put("beats", l.beats)
                    put("label", l.label)
                }
            )
        }
        return arr.toString()
    }

    fun decodeSavedLoops(json: String): List<SavedLoop> {
        return try {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                SavedLoop(
                    index = obj.optLong("index", 0L),
                    startMs = obj.optLong("startMs", 0L),
                    endMs = obj.optLong("endMs", 0L),
                    beats = obj.optLong("beats", 4L),
                    label = obj.optString("label", "LOOP")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeStringList(json: String): List<String> {
        return try {
            val arr = JSONArray(json)
            List(arr.length()) { i -> arr.optString(i, "") }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun TrackEntity.toDomain(): CloudTrack = CloudTrack(
        id = id,
        title = title,
        artist = artist,
        genre = genre,
        sourceType = sourceType,
        mediaUri = mediaUri,
        builtinAssetId = builtinAssetId,
        artworkKey = artworkKey,
        vjPreset = vjPreset,
        durationMs = durationMs,
        bpm = bpm,
        musicalKey = musicalKey,
        camelotCode = camelotCode,
        beatGridOffsetMs = beatGridOffsetMs,
        autoGainDb = autoGainDb,
        waveformBands = waveformBands,
        hotCues = decodeHotCues(hotCuesJson),
        savedLoops = decodeSavedLoops(savedLoopsJson),
        playCount = playCount,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    fun CloudTrack.toEntity(resolvedId: String): TrackEntity = TrackEntity(
        id = resolvedId,
        title = title,
        artist = artist,
        genre = genre,
        sourceType = sourceType,
        mediaUri = mediaUri,
        builtinAssetId = builtinAssetId,
        artworkKey = artworkKey,
        vjPreset = vjPreset,
        durationMs = durationMs,
        bpm = bpm,
        musicalKey = musicalKey,
        camelotCode = camelotCode,
        beatGridOffsetMs = beatGridOffsetMs,
        autoGainDb = autoGainDb,
        waveformBands = waveformBands,
        hotCuesJson = encodeHotCues(hotCues),
        savedLoopsJson = encodeSavedLoops(savedLoops),
        playCount = playCount,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    fun PlaylistEntity.toDomain(): CloudPlaylist = CloudPlaylist(
        id = id,
        name = name,
        description = description,
        trackIds = decodeStringList(trackIdsJson),
        automixEnabled = automixEnabled,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    fun CloudPlaylist.toEntity(resolvedId: String): PlaylistEntity = PlaylistEntity(
        id = resolvedId,
        name = name,
        description = description,
        trackIdsJson = encodeStringList(trackIds),
        automixEnabled = automixEnabled,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    fun RecordedMixEntity.toDomain(): RecordedMix = RecordedMix(
        id = id,
        title = title,
        durationMs = durationMs,
        averageBpm = averageBpm,
        trackTitles = decodeStringList(trackTitlesJson),
        localWavPath = localWavPath,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )

    fun RecordedMix.toEntity(resolvedId: String): RecordedMixEntity = RecordedMixEntity(
        id = resolvedId,
        title = title,
        durationMs = durationMs,
        averageBpm = averageBpm,
        trackTitlesJson = encodeStringList(trackTitles),
        localWavPath = localWavPath,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )
}
