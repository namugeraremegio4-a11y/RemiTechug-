package com.example.data.local

import android.content.Context
import com.example.data.local.LocalModelMappers.toDomain
import com.example.data.local.LocalModelMappers.toEntity
import com.example.data.model.CloudPlaylist
import com.example.data.model.CloudTrack
import com.example.data.model.HotCuePoint
import com.example.data.model.RecordedMix
import com.example.data.model.SavedLoop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LibraryRepository(private val db: DeckFlowDatabase) {

    constructor(context: Context) : this(DeckFlowDatabase.getInstance(context))

    private val trackDao = db.trackDao()
    private val playlistDao = db.playlistDao()
    private val mixDao = db.recordedMixDao()

    fun observeTracks(): Flow<List<CloudTrack>> =
        trackDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observePlaylists(): Flow<List<CloudPlaylist>> =
        playlistDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeMixes(): Flow<List<RecordedMix>> =
        mixDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun seedStarterLibraryIfEmpty(
        starterTracks: List<CloudTrack>,
        starterPlaylists: List<CloudPlaylist>
    ): Result<Boolean> {
        return try {
            if (trackDao.count() > 0) {
                return Result.success(false)
            }
            val now = System.currentTimeMillis()
            val trackEntities = starterTracks.mapIndexed { idx, track ->
                val id = track.id.ifBlank { UUID.randomUUID().toString() }
                track.copy(createdAtMs = now + idx, updatedAtMs = now + idx).toEntity(id)
            }
            val playlistEntities = starterPlaylists.mapIndexed { idx, playlist ->
                val id = playlist.id.ifBlank { UUID.randomUUID().toString() }
                playlist.copy(createdAtMs = now + idx, updatedAtMs = now + idx).toEntity(id)
            }
            trackDao.insertAll(trackEntities)
            playlistDao.insertAll(playlistEntities)
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addTrack(track: CloudTrack): Result<String> {
        return try {
            val id = track.id.ifBlank { UUID.randomUUID().toString() }
            val now = System.currentTimeMillis()
            trackDao.insert(track.copy(createdAtMs = now, updatedAtMs = now).toEntity(id))
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTrackCuesAndLoops(
        trackId: String,
        hotCues: List<HotCuePoint>,
        savedLoops: List<SavedLoop>
    ): Result<Unit> {
        return try {
            trackDao.updateCuesAndLoops(
                trackId = trackId,
                hotCuesJson = LocalModelMappers.encodeHotCues(hotCues),
                savedLoopsJson = LocalModelMappers.encodeSavedLoops(savedLoops),
                updatedAtMs = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun incrementPlayCount(trackId: String): Result<Unit> {
        return try {
            trackDao.incrementPlayCount(trackId, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTrack(trackId: String): Result<Unit> {
        return try {
            trackDao.deleteById(trackId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createPlaylist(
        name: String,
        description: String,
        trackIds: List<String>,
        automixEnabled: Boolean
    ): Result<String> {
        return try {
            val id = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val entity = CloudPlaylist(
                id = id,
                name = name.trim().ifBlank { "Untitled Crate" }.take(80),
                description = description.trim().take(240),
                trackIds = trackIds.take(200),
                automixEnabled = automixEnabled,
                createdAtMs = now,
                updatedAtMs = now
            ).toEntity(id)
            playlistDao.insert(entity)
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePlaylistTracks(
        playlistId: String,
        trackIds: List<String>,
        automixEnabled: Boolean
    ): Result<Unit> {
        return try {
            playlistDao.updateTracks(
                playlistId = playlistId,
                trackIdsJson = LocalModelMappers.encodeStringList(trackIds.take(200)),
                automixEnabled = automixEnabled,
                updatedAtMs = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        return try {
            playlistDao.deleteById(playlistId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveRecordedMix(mix: RecordedMix): Result<String> {
        return try {
            val id = mix.id.ifBlank { UUID.randomUUID().toString() }
            val now = System.currentTimeMillis()
            mixDao.insert(mix.copy(createdAtMs = now, updatedAtMs = now).toEntity(id))
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMix(mixId: String): Result<Unit> {
        return try {
            mixDao.deleteById(mixId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
