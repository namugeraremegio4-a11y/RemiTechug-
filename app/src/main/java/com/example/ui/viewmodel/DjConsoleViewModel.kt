package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioAnalyzer
import com.example.audio.AudioDspEngine
import com.example.audio.AudioFxType
import com.example.audio.ChannelStripMode
import com.example.audio.CrossfaderAssign
import com.example.audio.CrossfaderCurve
import com.example.audio.StarterTrackGenerator
import com.example.data.local.LibraryRepository
import com.example.data.model.CloudPlaylist
import com.example.data.model.CloudTrack
import com.example.data.model.HotCuePoint
import com.example.data.model.RecordedMix
import com.example.data.model.SavedLoop
import com.example.data.model.TrackSourceType
import com.example.data.model.VjPreset
import com.example.video.VideoDeckSyncManager
import com.example.video.VideoFxMode
import com.example.video.VideoStageState
import com.example.video.VideoTransitionMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class WorkspaceTab(val label: String) {
    CONSOLE("CONSOLE"),
    QUAD("4-DECK"),
    VIDEO("VIDEO"),
    SAMPLER("SAMPLER"),
    AUTOMIX("AUTOMIX"),
    LIBRARY("LIBRARY")
}

enum class DeckBank { AB, CD }

enum class PadMode(val label: String) {
    HOT_CUE("HOT CUE"),
    AUTO_LOOP("LOOP"),
    BEAT_JUMP("JUMP"),
    FX_PAD("FX")
}

enum class AutomixStyle(val label: String) {
    EQ_SWAP("EQ Swap"),
    NEURAL_DROP("Neural Drop"),
    SMOOTH_FADE("Smooth Fade"),
    FILTER_SWEEP("Filter Sweep")
}

data class DeckUiState(
    val deckIndex: Int,
    val track: CloudTrack? = null,
    val waveformFrames: List<AudioAnalyzer.WaveformFrame> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val effectiveBpm: Double = 126.0,
    val pitchPercent: Double = 0.0,
    val pitchRangePercent: Int = 10,
    val keyLock: Boolean = true,
    val syncEnabled: Boolean = false,
    val slipMode: Boolean = false,
    val pflCue: Boolean = false,
    val vuLevel: Float = 0f,
    val beatPhase: Float = 0f,
    val gainTrim: Float = 1f,
    val volumeFader: Float = if (deckIndex < 2) 0.85f else 0.75f,
    val eqLow: Float = 1f,
    val eqMid: Float = 1f,
    val eqHigh: Float = 1f,
    val killLow: Boolean = false,
    val killMid: Boolean = false,
    val killHigh: Boolean = false,
    val stemVocal: Float = 1f,
    val stemDrum: Float = 1f,
    val stemBass: Float = 1f,
    val stemHarmonic: Float = 1f,
    val stripMode: ChannelStripMode = ChannelStripMode.EQ,
    val filterValue: Float = 0f,
    val loopActive: Boolean = false,
    val loopStartMs: Long = 0L,
    val loopEndMs: Long = 0L,
    val loopBeats: Double = 4.0,
    val padMode: PadMode = PadMode.HOT_CUE,
    val fxType: AudioFxType = AudioFxType.NONE,
    val fxWet: Float = 0f,
    val fxParamX: Float = 0.5f,
    val fxParamY: Float = 0.5f,
    val crossfaderAssign: CrossfaderAssign =
        if (deckIndex % 2 == 0) CrossfaderAssign.A else CrossfaderAssign.B,
    val waveformZoom: Float = 1.5f
)

data class ConsoleUiState(
    val activeTab: WorkspaceTab = WorkspaceTab.CONSOLE,
    val activeBank: DeckBank = DeckBank.AB,
    val decks: List<DeckUiState> = List(4) { DeckUiState(it) },
    val masterDeckIndex: Int = 0,
    val masterBpm: Double = 126.0,
    val masterBeatPhase: Float = 0f,
    val masterLeftVu: Float = 0f,
    val masterRightVu: Float = 0f,
    val masterGain: Float = 0.9f,
    val crossfader: Float = 0.5f,
    val crossfaderCurve: CrossfaderCurve = CrossfaderCurve.CONSTANT_POWER,
    val headphoneMix: Float = 0.5f,
    val splitCue: Boolean = false,
    val quantizeEnabled: Boolean = true,
    val isRecording: Boolean = false,
    val recordingDurationMs: Long = 0L,
    val recordedTrackTitles: List<String> = emptyList(),
    val videoStage: VideoStageState = VideoStageState(),
    val sequencerEnabled: Boolean = false,
    val currentSequencerStep: Int = 0,
    val sequencerGrid: List<List<Boolean>> = List(4) { List(8) { false } },
    val samplerPadLabels: List<String> = emptyList(),
    val automixRunning: Boolean = false,
    val automixStyle: AutomixStyle = AutomixStyle.NEURAL_DROP,
    val automixTransitionBars: Int = 8,
    val automixQueueTrackIds: List<String> = emptyList(),
    val automixStatusText: String = "Queue tracks and press Start Automix",
    val isAnalyzingImport: Boolean = false,
    val importStatusMessage: String? = null,
    val targetLoadDeck: Int = 0,
    val userBannerMessage: String? = null
)

class DjConsoleViewModel(
    private val appContext: Application,
    private val repository: LibraryRepository
) : ViewModel() {

    private companion object {
        const val TAG = "DjConsoleVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        val CUE_COLORS = listOf(
            "#00E5FF", "#FF5E3A", "#00E676", "#FFD54F",
            "#B388FF", "#FF4081", "#76FF03", "#40C4FF"
        )
    }

    val dspEngine = AudioDspEngine()
    val videoManager = VideoDeckSyncManager(appContext)

    val tracksState: StateFlow<UiState<List<CloudTrack>>> = repository.observeTracks()
        .map<List<CloudTrack>, UiState<List<CloudTrack>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing tracks", error)
            emit(UiState.Error(error.message ?: "Failed to load tracks"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val playlistsState: StateFlow<UiState<List<CloudPlaylist>>> = repository.observePlaylists()
        .map<List<CloudPlaylist>, UiState<List<CloudPlaylist>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing playlists", error)
            emit(UiState.Error(error.message ?: "Failed to load crates"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val mixesState: StateFlow<UiState<List<RecordedMix>>> = repository.observeMixes()
        .map<List<RecordedMix>, UiState<List<RecordedMix>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing mixes", error)
            emit(UiState.Error(error.message ?: "Failed to load recorded mixes"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _uiState = MutableStateFlow(
        ConsoleUiState(samplerPadLabels = dspEngine.getSamplerPadLabels())
    )
    val uiState: StateFlow<ConsoleUiState> = _uiState.asStateFlow()

    private var initialDecksPopulated = false
    private var automixJob: Job? = null
    private var automixActiveDeck = 0

    init {
        dspEngine.start()
        seedAndBindInitialTracks()
        startTelemetryLoop()
    }

    private fun seedAndBindInitialTracks() {
        viewModelScope.launch(Dispatchers.Default) {
            val (starterTracks, starterPlaylists) = StarterTrackGenerator.buildStarterTracksAndPlaylists { pcm, sr ->
                AudioAnalyzer.encodeThreeBandWaveform(pcm, sr)
            }
            val seedRes = repository.seedStarterLibraryIfEmpty(starterTracks, starterPlaylists)
            if (seedRes.isFailure) {
                Log.w(TAG, "Starter seed deferred or failed: ${seedRes.exceptionOrNull()?.message}")
            }
        }
        // Auto-load Deck 1 & Deck 2 on first cloud snapshot
        viewModelScope.launch {
            tracksState.collect { state ->
                if (!initialDecksPopulated && state is UiState.Success && state.data.isNotEmpty()) {
                    initialDecksPopulated = true
                    val list = state.data
                    loadTrackOnDeck(0, list[0], incrementStats = false)
                    if (list.size > 1) loadTrackOnDeck(1, list[1], incrementStats = false)
                    if (list.size > 2) loadTrackOnDeck(2, list[2], incrementStats = false)
                    if (list.size > 3) loadTrackOnDeck(3, list[3], incrementStats = false)
                    _uiState.update { it.copy(automixQueueTrackIds = list.map { t -> t.id }) }
                }
            }
        }
    }

    private fun startTelemetryLoop() {
        viewModelScope.launch {
            while (isActive) {
                val master = dspEngine.getMasterTelemetry()
                val updatedDecks = _uiState.value.decks.map { deck ->
                    val t = dspEngine.getDeckTelemetry(deck.deckIndex)
                    // Keep Media3 video surface synced with DSP audio sample clock
                    if (deck.track?.resolvedSourceType() == TrackSourceType.LOCAL_VIDEO) {
                        val speed = (1.0 + t.pitchPercent / 100.0).toFloat()
                        videoManager.syncWithAudioDeck(deck.deckIndex, t.isPlaying, t.positionMs, speed)
                    }
                    deck.copy(
                        isPlaying = t.isPlaying,
                        positionMs = t.positionMs,
                        durationMs = if (t.durationMs > 0) t.durationMs else (deck.track?.durationMs ?: 0L),
                        effectiveBpm = t.effectiveBpm,
                        pitchPercent = t.pitchPercent,
                        vuLevel = t.vuLevel,
                        beatPhase = t.beatPhase,
                        loopActive = t.loopActive,
                        loopStartMs = t.loopStartMs,
                        loopEndMs = t.loopEndMs,
                        loopBeats = t.loopBeats
                    )
                }
                _uiState.update { state ->
                    state.copy(
                        decks = updatedDecks,
                        masterBpm = master.masterBpm,
                        masterBeatPhase = master.masterBeatPhase,
                        masterLeftVu = master.leftVu,
                        masterRightVu = master.rightVu,
                        isRecording = master.isRecording,
                        recordingDurationMs = master.recordingDurationMs,
                        currentSequencerStep = dspEngine.currentSequencerStep
                    )
                }
                delay(33L) // ~30 Hz smooth UI telemetry
            }
        }
    }

    fun selectTab(tab: WorkspaceTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun switchBank(bank: DeckBank) {
        _uiState.update { it.copy(activeBank = bank) }
    }

    fun setTargetLoadDeck(deckIndex: Int) {
        _uiState.update { it.copy(targetLoadDeck = deckIndex.coerceIn(0, 3)) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(userBannerMessage = null, importStatusMessage = null) }
    }

    fun loadTrackOnDeck(deckIndex: Int, track: CloudTrack, incrementStats: Boolean = true) {
        viewModelScope.launch {
            val frames = AudioAnalyzer.decodeWaveformFrames(track.waveformBands)
            _uiState.update { state ->
                val list = state.decks.toMutableList()
                list[deckIndex] = list[deckIndex].copy(
                    track = track,
                    waveformFrames = frames,
                    durationMs = track.durationMs,
                    effectiveBpm = track.bpm,
                    positionMs = 0L,
                    isPlaying = false,
                    loopActive = false
                )
                val recTitles = if (state.isRecording && !state.recordedTrackTitles.contains(track.title)) {
                    state.recordedTrackTitles + track.title
                } else state.recordedTrackTitles
                state.copy(decks = list, recordedTrackTitles = recTitles)
            }

            when (track.resolvedSourceType()) {
                TrackSourceType.BUILTIN_STEM -> {
                    videoManager.loadVideoUri(deckIndex, null)
                    val stems = kotlinx.coroutines.withContext(Dispatchers.Default) {
                        StarterTrackGenerator.getOrGenerateStems(track.builtinAssetId ?: "stem_neon_horizon")
                    }
                    dspEngine.loadBuiltinTrack(deckIndex, track, stems)
                }
                TrackSourceType.LOCAL_AUDIO -> {
                    videoManager.loadVideoUri(deckIndex, null)
                    val uriStr = track.mediaUri
                    if (!uriStr.isNullOrBlank()) {
                        val decoded = AudioAnalyzer.analyzeLocalUri(appContext, Uri.parse(uriStr))
                        dspEngine.loadMonoPcmTrack(deckIndex, track, decoded.pcmMono, decoded.sampleRate)
                    }
                }
                TrackSourceType.LOCAL_VIDEO -> {
                    val uriStr = track.mediaUri
                    if (!uriStr.isNullOrBlank()) {
                        videoManager.loadVideoUri(deckIndex, uriStr)
                        val decoded = AudioAnalyzer.analyzeLocalUri(appContext, Uri.parse(uriStr))
                        dspEngine.loadMonoPcmTrack(deckIndex, track, decoded.pcmMono, decoded.sampleRate)
                    }
                }
            }

            if (incrementStats && track.id.isNotBlank()) {
                repository.incrementPlayCount(track.id)
            }
        }
    }

    fun importLocalMedia(uri: Uri, targetDeckIndex: Int, isVideo: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isAnalyzingImport = true, importStatusMessage = "Decoding & analyzing audio/video...")
            }
            try {
                try {
                    appContext.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }

                val displayName = resolveDisplayName(uri)
                val cleanTitle = displayName.substringBeforeLast('.').ifBlank { "Imported Track" }.take(100)
                val mime = appContext.contentResolver.getType(uri) ?: ""
                val detectedVideo = isVideo || mime.startsWith("video/")

                val analysis = AudioAnalyzer.analyzeLocalUri(appContext, uri)
                val newTrack = CloudTrack(
                    title = cleanTitle,
                    artist = if (detectedVideo) "Local Video Deck" else "Local Audio Import",
                    genre = if (detectedVideo) "Music Video" else "Imported",
                    sourceType = if (detectedVideo) TrackSourceType.LOCAL_VIDEO.name else TrackSourceType.LOCAL_AUDIO.name,
                    mediaUri = uri.toString(),
                    artworkKey = if (detectedVideo) "cover_2" else "cover_1",
                    vjPreset = VjPreset.NEON_PULSE_GRID.name,
                    durationMs = analysis.durationMs,
                    bpm = analysis.bpm,
                    musicalKey = analysis.musicalKey,
                    camelotCode = analysis.camelotCode,
                    beatGridOffsetMs = analysis.beatGridOffsetMs,
                    autoGainDb = analysis.autoGainDb,
                    waveformBands = analysis.waveformBands,
                    hotCues = listOf(
                        HotCuePoint(0L, analysis.beatGridOffsetMs, "CUE 1", "#00E5FF")
                    )
                )

                val addRes = repository.addTrack(newTrack)
                val savedTrack = if (addRes.isSuccess) {
                    newTrack.copy(id = addRes.getOrThrow())
                } else {
                    newTrack
                }

                // Load directly with already decoded PCM so we don't decode twice
                val frames = AudioAnalyzer.decodeWaveformFrames(savedTrack.waveformBands)
                _uiState.update { state ->
                    val list = state.decks.toMutableList()
                    list[targetDeckIndex] = list[targetDeckIndex].copy(
                        track = savedTrack,
                        waveformFrames = frames,
                        durationMs = savedTrack.durationMs,
                        effectiveBpm = savedTrack.bpm,
                        positionMs = 0L,
                        isPlaying = false
                    )
                    state.copy(
                        decks = list,
                        isAnalyzingImport = false,
                        importStatusMessage = "Analyzed ${savedTrack.title}: ${savedTrack.bpm} BPM • ${savedTrack.camelotCode} (${savedTrack.musicalKey})",
                        activeTab = WorkspaceTab.CONSOLE
                    )
                }
                if (detectedVideo) {
                    videoManager.loadVideoUri(targetDeckIndex, uri.toString())
                } else {
                    videoManager.loadVideoUri(targetDeckIndex, null)
                }
                dspEngine.loadMonoPcmTrack(targetDeckIndex, savedTrack, analysis.pcmMono, analysis.sampleRate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAnalyzingImport = false,
                        importStatusMessage = "Import failed: ${e.localizedMessage ?: "Unsupported format"}"
                    )
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        return try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: uri.lastPathSegment ?: "Imported Track"
        } catch (_: Exception) {
            uri.lastPathSegment ?: "Imported Track"
        }
    }

    // Transport & Platter
    fun togglePlay(deckIndex: Int) {
        val nowPlaying = dspEngine.togglePlay(deckIndex)
        if (nowPlaying && _uiState.value.isRecording) {
            val title = _uiState.value.decks[deckIndex].track?.title
            if (!title.isNullOrBlank() && !_uiState.value.recordedTrackTitles.contains(title)) {
                _uiState.update { it.copy(recordedTrackTitles = it.recordedTrackTitles + title) }
            }
        }
    }

    fun triggerCue(deckIndex: Int) = dspEngine.triggerCue(deckIndex)
    fun triggerVinylBrake(deckIndex: Int) = dspEngine.triggerVinylBrake(deckIndex)
    fun seekToMs(deckIndex: Int, positionMs: Long) = dspEngine.seekToMs(deckIndex, positionMs)
    fun setScratch(deckIndex: Int, active: Boolean, velocity: Float = 0f) = dspEngine.setScratch(deckIndex, active, velocity)
    fun setPitchBend(deckIndex: Int, offset: Double) = dspEngine.setPitchBend(deckIndex, offset)

    fun setPitchPercent(deckIndex: Int, percent: Double) {
        val ratio = (1.0 + percent / 100.0).coerceIn(0.5, 2.0)
        dspEngine.setPitchRatio(deckIndex, ratio)
    }

    fun cyclePitchRange(deckIndex: Int) {
        val ranges = listOf(6, 10, 16, 50)
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            val cur = list[deckIndex].pitchRangePercent
            val next = ranges[(ranges.indexOf(cur) + 1) % ranges.size]
            list[deckIndex] = list[deckIndex].copy(pitchRangePercent = next)
            state.copy(decks = list)
        }
    }

    fun toggleSync(deckIndex: Int) {
        val synced = dspEngine.toggleSync(deckIndex)
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            list[deckIndex] = list[deckIndex].copy(syncEnabled = synced)
            state.copy(decks = list)
        }
    }

    fun setMasterDeck(deckIndex: Int) {
        dspEngine.masterDeckIndex = deckIndex
        _uiState.update { it.copy(masterDeckIndex = deckIndex) }
    }

    fun toggleSlipMode(deckIndex: Int) {
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            val next = !list[deckIndex].slipMode
            dspEngine.setChannelControls(deckIndex, slipMode = next)
            list[deckIndex] = list[deckIndex].copy(slipMode = next)
            state.copy(decks = list)
        }
    }

    fun toggleKeyLock(deckIndex: Int) {
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            val next = !list[deckIndex].keyLock
            dspEngine.setChannelControls(deckIndex, keyLock = next)
            list[deckIndex] = list[deckIndex].copy(keyLock = next)
            state.copy(decks = list)
        }
    }

    fun toggleQuantize() {
        val next = !_uiState.value.quantizeEnabled
        dspEngine.quantizeEnabled = next
        _uiState.update { it.copy(quantizeEnabled = next) }
    }

    fun adjustWaveformZoom(deckIndex: Int, delta: Float) {
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            val next = (list[deckIndex].waveformZoom + delta).coerceIn(0.6f, 4.0f)
            list[deckIndex] = list[deckIndex].copy(waveformZoom = next)
            state.copy(decks = list)
        }
    }

    // Channel Mixer: EQ, Stems, Filter, Gain, PFL, Volume
    fun setStripMode(deckIndex: Int, mode: ChannelStripMode) {
        dspEngine.setChannelControls(deckIndex, stripMode = mode)
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            list[deckIndex] = list[deckIndex].copy(stripMode = mode)
            state.copy(decks = list)
        }
    }

    fun setEq(deckIndex: Int, low: Float? = null, mid: Float? = null, high: Float? = null) {
        dspEngine.setChannelControls(deckIndex, eqLow = low, eqMid = mid, eqHigh = high)
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            val cur = list[deckIndex]
            list[deckIndex] = cur.copy(
                eqLow = low ?: cur.eqLow,
                eqMid = mid ?: cur.eqMid,
                eqHigh = high ?: cur.eqHigh
            )
            state.copy(decks = list)
        }
    }

    fun toggleEqKill(deckIndex: Int, band: Int) {
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            val cur = list[deckIndex]
            val updated = when (band) {
                0 -> cur.copy(killLow = !cur.killLow)
                1 -> cur.copy(killMid = !cur.killMid)
                else -> cur.copy(killHigh = !cur.killHigh)
            }
            dspEngine.setChannelControls(
                deckIndex,
                killLow = updated.killLow,
                killMid = updated.killMid,
                killHigh = updated.killHigh
            )
            list[deckIndex] = updated
            state.copy(decks = list)
        }
    }

    fun setStems(
        deckIndex: Int,
        vocal: Float? = null,
        drum: Float? = null,
        bass: Float? = null,
        harmonic: Float? = null
    ) {
        dspEngine.setChannelControls(
            deckIndex,
            stemVocal = vocal,
            stemDrum = drum,
            stemBass = bass,
            stemHarmonic = harmonic
        )
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            val cur = list[deckIndex]
            list[deckIndex] = cur.copy(
                stemVocal = vocal ?: cur.stemVocal,
                stemDrum = drum ?: cur.stemDrum,
                stemBass = bass ?: cur.stemBass,
                stemHarmonic = harmonic ?: cur.stemHarmonic
            )
            state.copy(decks = list)
        }
    }

    fun soloStem(deckIndex: Int, stemIdx: Int) {
        val cur = _uiState.value.decks[deckIndex]
        val alreadySolo = when (stemIdx) {
            0 -> cur.stemVocal > 0.5f && cur.stemDrum == 0f && cur.stemBass == 0f && cur.stemHarmonic == 0f
            1 -> cur.stemDrum > 0.5f && cur.stemVocal == 0f && cur.stemBass == 0f && cur.stemHarmonic == 0f
            2 -> cur.stemBass > 0.5f && cur.stemVocal == 0f && cur.stemDrum == 0f && cur.stemHarmonic == 0f
            else -> cur.stemHarmonic > 0.5f && cur.stemVocal == 0f && cur.stemDrum == 0f && cur.stemBass == 0f
        }
        if (alreadySolo) {
            setStems(deckIndex, 1f, 1f, 1f, 1f)
        } else {
            setStems(
                deckIndex,
                vocal = if (stemIdx == 0) 1.15f else 0f,
                drum = if (stemIdx == 1) 1.15f else 0f,
                bass = if (stemIdx == 2) 1.15f else 0f,
                harmonic = if (stemIdx == 3) 1.15f else 0f
            )
        }
    }

    fun setFilter(deckIndex: Int, filterValue: Float) {
        dspEngine.setChannelControls(deckIndex, filterValue = filterValue)
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            list[deckIndex] = list[deckIndex].copy(filterValue = filterValue)
            state.copy(decks = list)
        }
    }

    fun setChannelVolume(deckIndex: Int, volume: Float) {
        dspEngine.setChannelControls(deckIndex, volume = volume)
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            list[deckIndex] = list[deckIndex].copy(volumeFader = volume)
            state.copy(decks = list)
        }
    }

    fun setChannelGain(deckIndex: Int, gain: Float) {
        dspEngine.setChannelControls(deckIndex, gainTrim = gain)
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            list[deckIndex] = list[deckIndex].copy(gainTrim = gain)
            state.copy(decks = list)
        }
    }

    fun togglePflCue(deckIndex: Int) {
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            val next = !list[deckIndex].pflCue
            dspEngine.setChannelControls(deckIndex, pflCue = next)
            list[deckIndex] = list[deckIndex].copy(pflCue = next)
            state.copy(decks = list)
        }
    }

    fun cycleCrossfaderAssign(deckIndex: Int) {
        val order = CrossfaderAssign.entries
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            val cur = list[deckIndex].crossfaderAssign
            val next = order[(order.indexOf(cur) + 1) % order.size]
            dspEngine.setChannelControls(deckIndex, assign = next)
            list[deckIndex] = list[deckIndex].copy(crossfaderAssign = next)
            state.copy(decks = list)
        }
    }

    fun setCrossfader(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        dspEngine.crossfader = clamped
        _uiState.update { state ->
            val vs = if (state.videoStage.linkToAudioCrossfader) {
                state.videoStage.copy(videoCrossfader = clamped)
            } else state.videoStage
            state.copy(crossfader = clamped, videoStage = vs)
        }
    }

    fun cycleCrossfaderCurve() {
        val curves = CrossfaderCurve.entries
        val next = curves[(curves.indexOf(_uiState.value.crossfaderCurve) + 1) % curves.size]
        dspEngine.crossfaderCurve = next
        _uiState.update { it.copy(crossfaderCurve = next) }
    }

    fun setMasterGain(gain: Float) {
        dspEngine.masterGain = gain.coerceIn(0f, 1.5f)
        _uiState.update { it.copy(masterGain = gain.coerceIn(0f, 1.5f)) }
    }

    fun setHeadphoneMix(mix: Float) {
        dspEngine.headphoneMix = mix.coerceIn(0f, 1f)
        _uiState.update { it.copy(headphoneMix = mix.coerceIn(0f, 1f)) }
    }

    fun toggleSplitCue() {
        val next = !_uiState.value.splitCue
        dspEngine.splitCue = next
        _uiState.update { it.copy(splitCue = next) }
    }

    // Performance Pads & FX
    fun setPadMode(deckIndex: Int, mode: PadMode) {
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            list[deckIndex] = list[deckIndex].copy(padMode = mode)
            state.copy(decks = list)
        }
    }

    fun triggerOrSetHotCue(deckIndex: Int, padIdx: Int) {
        val track = _uiState.value.decks[deckIndex].track ?: return
        val existing = track.hotCues.firstOrNull { it.index.toInt() == padIdx }
        if (existing != null) {
            dspEngine.jumpHotCue(deckIndex, existing)
        } else {
            val posMs = dspEngine.getPositionMs(deckIndex)
            val newCue = HotCuePoint(
                index = padIdx.toLong(),
                positionMs = posMs,
                label = "CUE ${padIdx + 1}",
                colorHex = CUE_COLORS[padIdx % CUE_COLORS.size]
            )
            val updatedCues = (track.hotCues + newCue).sortedBy { it.index }.take(8)
            updateDeckTrackCues(deckIndex, track, updatedCues, track.savedLoops)
        }
    }

    fun deleteHotCue(deckIndex: Int, padIdx: Int) {
        val track = _uiState.value.decks[deckIndex].track ?: return
        val updatedCues = track.hotCues.filterNot { it.index.toInt() == padIdx }
        updateDeckTrackCues(deckIndex, track, updatedCues, track.savedLoops)
    }

    fun saveCurrentLoop(deckIndex: Int) {
        val d = _uiState.value.decks[deckIndex]
        val track = d.track ?: return
        if (!d.loopActive) return
        val idx = (track.savedLoops.maxOfOrNull { it.index } ?: -1L) + 1L
        if (idx >= 8L) return
        val newLoop = SavedLoop(
            index = idx,
            startMs = d.loopStartMs,
            endMs = d.loopEndMs,
            beats = d.loopBeats.toLong().coerceAtLeast(1L),
            label = "${d.loopBeats}B LOOP"
        )
        updateDeckTrackCues(deckIndex, track, track.hotCues, (track.savedLoops + newLoop).take(8))
    }

    private fun updateDeckTrackCues(
        deckIndex: Int,
        track: CloudTrack,
        hotCues: List<HotCuePoint>,
        savedLoops: List<SavedLoop>
    ) {
        val updatedTrack = track.copy(hotCues = hotCues, savedLoops = savedLoops)
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            list[deckIndex] = list[deckIndex].copy(track = updatedTrack)
            state.copy(decks = list)
        }
        if (track.id.isNotBlank()) {
            viewModelScope.launch {
                repository.updateTrackCuesAndLoops(track.id, hotCues, savedLoops)
            }
        }
    }

    fun toggleAutoLoop(deckIndex: Int, beats: Double) = dspEngine.toggleAutoLoop(deckIndex, beats)
    fun shiftLoop(deckIndex: Int, beatsDelta: Double) = dspEngine.shiftLoop(deckIndex, beatsDelta)
    fun clearLoop(deckIndex: Int) = dspEngine.clearLoop(deckIndex)
    fun beatJump(deckIndex: Int, beats: Double) = dspEngine.beatJump(deckIndex, beats)

    fun setDeckFx(deckIndex: Int, fxType: AudioFxType, wet: Float? = null, x: Float? = null, y: Float? = null) {
        _uiState.update { state ->
            val list = state.decks.toMutableList()
            val cur = list[deckIndex]
            val nextWet = wet ?: if (fxType == AudioFxType.NONE) 0f else (if (cur.fxWet < 0.05f) 0.55f else cur.fxWet)
            val nextX = x ?: cur.fxParamX
            val nextY = y ?: cur.fxParamY
            dspEngine.setDeckFx(deckIndex, fxType, nextWet, nextX, nextY)
            list[deckIndex] = cur.copy(fxType = fxType, fxWet = nextWet, fxParamX = nextX, fxParamY = nextY)
            state.copy(decks = list)
        }
    }

    // Sampler & Sequencer
    fun triggerSamplerPad(index: Int) = dspEngine.triggerSamplerPad(index)

    fun toggleSequencer() {
        val next = !_uiState.value.sequencerEnabled
        dspEngine.sequencerEnabled = next
        _uiState.update { it.copy(sequencerEnabled = next) }
    }

    fun toggleSequencerStep(row: Int, step: Int) {
        val active = dspEngine.toggleSequencerStep(row, step)
        _uiState.update { state ->
            val grid = state.sequencerGrid.mapIndexed { r, cols ->
                if (r == row) cols.mapIndexed { c, v -> if (c == step) active else v } else cols
            }
            state.copy(sequencerGrid = grid)
        }
    }

    // Video Mixing Controls
    fun setVideoCrossfader(value: Float) {
        val v = value.coerceIn(0f, 1f)
        _uiState.update {
            it.copy(videoStage = it.videoStage.copy(videoCrossfader = v))
        }
    }

    fun toggleVideoLinkToAudio() {
        _uiState.update {
            val linked = !it.videoStage.linkToAudioCrossfader
            it.copy(
                videoStage = it.videoStage.copy(
                    linkToAudioCrossfader = linked,
                    videoCrossfader = if (linked) it.crossfader else it.videoStage.videoCrossfader
                )
            )
        }
    }

    fun setVideoTransition(mode: VideoTransitionMode) {
        _uiState.update { it.copy(videoStage = it.videoStage.copy(transitionMode = mode)) }
    }

    fun setVideoFx(isLeft: Boolean, fx: VideoFxMode) {
        _uiState.update {
            val vs = if (isLeft) it.videoStage.copy(videoFxLeft = fx) else it.videoStage.copy(videoFxRight = fx)
            it.copy(videoStage = vs)
        }
    }

    fun setVideoOverlay(show: Boolean, text: String? = null) {
        _uiState.update {
            it.copy(
                videoStage = it.videoStage.copy(
                    showOverlayTitle = show,
                    overlayText = text?.take(36) ?: it.videoStage.overlayText
                )
            )
        }
    }

    // Live Mix Recording
    fun toggleRecording() {
        if (!_uiState.value.isRecording) {
            val dir = File(appContext.filesDir, "recordings")
            val started = dspEngine.startRecording(dir)
            if (started) {
                val activeTitles = _uiState.value.decks
                    .filter { it.isPlaying && it.track != null }
                    .mapNotNull { it.track?.title }
                _uiState.update {
                    it.copy(
                        isRecording = true,
                        recordedTrackTitles = activeTitles,
                        userBannerMessage = "Recording live mix in 16-bit/44.1kHz WAV..."
                    )
                }
            }
        } else {
            val durationMs = _uiState.value.recordingDurationMs
            val titles = _uiState.value.recordedTrackTitles.ifEmpty { listOf("Live Studio Session") }
            val avgBpm = _uiState.value.masterBpm
            val file = dspEngine.stopRecording()
            _uiState.update {
                it.copy(
                    isRecording = false,
                    userBannerMessage = "Saved mix WAV to studio mix history"
                )
            }
            viewModelScope.launch {
                val mix = RecordedMix(
                    title = "DeckFlow Set • ${titles.first()}",
                    durationMs = durationMs.coerceAtLeast(1000L),
                    averageBpm = avgBpm,
                    trackTitles = titles,
                    localWavPath = file?.absolutePath
                )
                repository.saveRecordedMix(mix)
            }
        }
    }

    // Automix Engine
    fun addTrackToAutomixQueue(trackId: String) {
        _uiState.update { state ->
            if (state.automixQueueTrackIds.contains(trackId)) state
            else state.copy(automixQueueTrackIds = state.automixQueueTrackIds + trackId)
        }
    }

    fun removeFromAutomixQueue(trackId: String) {
        _uiState.update { state ->
            state.copy(automixQueueTrackIds = state.automixQueueTrackIds - trackId)
        }
    }

    fun setAutomixStyle(style: AutomixStyle) {
        _uiState.update { it.copy(automixStyle = style) }
    }

    fun setAutomixBars(bars: Int) {
        _uiState.update { it.copy(automixTransitionBars = bars) }
    }

    fun toggleAutomix() {
        if (_uiState.value.automixRunning) {
            automixJob?.cancel()
            automixJob = null
            _uiState.update {
                it.copy(automixRunning = false, automixStatusText = "Automix paused")
            }
            return
        }
        val tracks = (tracksState.value as? UiState.Success)?.data ?: return
        val queueIds = _uiState.value.automixQueueTrackIds.ifEmpty { tracks.map { it.id } }
        if (queueIds.size < 2) {
            _uiState.update { it.copy(automixStatusText = "Need at least 2 tracks in queue for Automix") }
            return
        }
        _uiState.update {
            it.copy(
                automixRunning = true,
                automixQueueTrackIds = queueIds,
                automixStatusText = "Automix active — beat-matching next transition"
            )
        }
        automixJob = viewModelScope.launch {
            var queueIdx = 0
            automixActiveDeck = 0
            val firstTrack = tracks.firstOrNull { it.id == queueIds[0] } ?: tracks[0]
            if (_uiState.value.decks[0].track?.id != firstTrack.id) {
                loadTrackOnDeck(0, firstTrack)
                delay(250)
            }
            setCrossfader(0f)
            dspEngine.setPlaying(0, true)

            while (isActive && _uiState.value.automixRunning) {
                queueIdx = (queueIdx + 1) % queueIds.size
                val nextId = queueIds[queueIdx]
                val nextTrack = tracks.firstOrNull { it.id == nextId }
                if (nextTrack == null) {
                    delay(1000)
                    continue
                }
                val incomingDeck = if (automixActiveDeck == 0) 1 else 0
                val outgoingDeck = automixActiveDeck
                loadTrackOnDeck(incomingDeck, nextTrack)
                delay(300)

                // Wait for phrase or short preview window (14s) before automated beat-matched transition
                _uiState.update {
                    it.copy(automixStatusText = "Playing D${outgoingDeck + 1} • Next up on D${incomingDeck + 1}: ${nextTrack.title}")
                }
                delay(12_000L)
                if (!isActive || !_uiState.value.automixRunning) break

                // Beat-match incoming deck to outgoing master deck
                setMasterDeck(outgoingDeck)
                dspEngine.syncDeckToMaster(incomingDeck)
                if (_uiState.value.automixStyle == AutomixStyle.NEURAL_DROP) {
                    setStripMode(incomingDeck, ChannelStripMode.STEMS)
                    setStems(incomingDeck, vocal = 1f, drum = 0.2f, bass = 0f, harmonic = 1f)
                } else if (_uiState.value.automixStyle == AutomixStyle.EQ_SWAP) {
                    setEq(incomingDeck, low = 0.1f, mid = 0.9f, high = 0.9f)
                } else if (_uiState.value.automixStyle == AutomixStyle.FILTER_SWEEP) {
                    setFilter(incomingDeck, -0.65f)
                }
                dspEngine.setPlaying(incomingDeck, true)

                val bars = _uiState.value.automixTransitionBars
                val bpm = _uiState.value.masterBpm.coerceAtLeast(80.0)
                val transMs = ((bars * 4 * 60_000.0) / bpm).toLong().coerceIn(4000L, 18_000L)
                val steps = 40
                val stepDelay = transMs / steps

                _uiState.update {
                    it.copy(automixStatusText = "Transitioning (${_uiState.value.automixStyle.label}) -> ${nextTrack.title}")
                }

                for (s in 1..steps) {
                    if (!isActive || !_uiState.value.automixRunning) break
                    val p = s.toFloat() / steps
                    val xf = if (incomingDeck == 1) p else (1f - p)
                    setCrossfader(xf)

                    when (_uiState.value.automixStyle) {
                        AutomixStyle.NEURAL_DROP -> {
                            setStems(incomingDeck, vocal = 1f, drum = p, bass = if (p > 0.5f) 1f else 0f, harmonic = 1f)
                            setStems(outgoingDeck, vocal = 1f - p, drum = 1f - p * 0.5f, bass = if (p > 0.5f) 0f else 1f, harmonic = 1f - p)
                        }
                        AutomixStyle.EQ_SWAP -> {
                            setEq(incomingDeck, low = if (p > 0.5f) 1f else 0.1f, mid = 0.7f + 0.3f * p, high = 1f)
                            setEq(outgoingDeck, low = if (p > 0.5f) 0.1f else 1f, mid = 1f - 0.5f * p, high = 1f - 0.3f * p)
                        }
                        AutomixStyle.FILTER_SWEEP -> {
                            setFilter(incomingDeck, -0.65f * (1f - p))
                            setFilter(outgoingDeck, 0.75f * p)
                        }
                        AutomixStyle.SMOOTH_FADE -> Unit
                    }
                    delay(stepDelay)
                }

                // Reset outgoing deck controls and pause it cleanly
                dspEngine.setPlaying(outgoingDeck, false)
                setEq(outgoingDeck, 1f, 1f, 1f)
                setStems(outgoingDeck, 1f, 1f, 1f, 1f)
                setFilter(outgoingDeck, 0f)
                setEq(incomingDeck, 1f, 1f, 1f)
                setStems(incomingDeck, 1f, 1f, 1f, 1f)
                setFilter(incomingDeck, 0f)
                automixActiveDeck = incomingDeck
                setMasterDeck(incomingDeck)
            }
        }
    }

    // Cloud Playlists & Track Management
    fun createPlaylist(name: String, description: String, trackIds: List<String>, automix: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val res = repository.createPlaylist(name, description, trackIds, automix)
            if (res.isFailure) {
                _uiState.update { it.copy(userBannerMessage = "Could not create crate: ${res.exceptionOrNull()?.message}") }
            }
        }
    }

    fun addTrackToPlaylist(playlist: CloudPlaylist, trackId: String) {
        if (playlist.trackIds.contains(trackId)) return
        viewModelScope.launch {
            repository.updatePlaylistTracks(playlist.id, playlist.trackIds + trackId, playlist.automixEnabled)
        }
    }

    fun deleteTrack(trackId: String) {
        viewModelScope.launch {
            repository.deleteTrack(trackId)
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
        }
    }

    fun deleteMix(mixId: String) {
        viewModelScope.launch {
            repository.deleteMix(mixId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        automixJob?.cancel()
        dspEngine.stop()
        videoManager.releaseAll()
    }
}
