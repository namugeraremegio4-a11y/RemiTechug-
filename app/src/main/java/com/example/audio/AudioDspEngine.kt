package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.model.CloudTrack
import com.example.data.model.HotCuePoint
import com.example.data.model.SavedLoop
import com.example.data.model.TrackSourceType
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

enum class CrossfaderAssign { A, THRU, B }
enum class CrossfaderCurve { SMOOTH, SHARP_CUT, CONSTANT_POWER }
enum class ChannelStripMode { EQ, STEMS }
enum class AudioFxType { NONE, ECHO, REVERB, FLANGER, BITCRUSH, GATE_ROLL }

data class DeckDspTelemetry(
    val deckIndex: Int,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val effectiveBpm: Double = 126.0,
    val pitchPercent: Double = 0.0,
    val vuLevel: Float = 0f,
    val loopActive: Boolean = false,
    val loopStartMs: Long = 0L,
    val loopEndMs: Long = 0L,
    val loopBeats: Double = 4.0,
    val beatPhase: Float = 0f
)

data class MasterTelemetry(
    val leftVu: Float = 0f,
    val rightVu: Float = 0f,
    val masterBpm: Double = 126.0,
    val masterBeatPhase: Float = 0f,
    val isRecording: Boolean = false,
    val recordingDurationMs: Long = 0L
)

/**
 * Low-latency 4-Deck + 16-Pad Sampler + 4-Track Sequencer PCM Audio Mixing Engine.
 * Runs a dedicated high-priority audio synthesis/DSP thread feeding AudioTrack (44.1 kHz stereo).
 */
class AudioDspEngine {
    companion object {
        const val SAMPLE_RATE = 44100
        const val DECK_COUNT = 4
        private const val BUFFER_FRAMES = 512

        fun computeCrossfaderGains(xf: Float, curve: CrossfaderCurve): Pair<Float, Float> {
            val clamped = xf.coerceIn(0f, 1f)
            return when (curve) {
                CrossfaderCurve.SMOOTH -> (1f - clamped) to clamped
                CrossfaderCurve.SHARP_CUT -> {
                    val gA = if (clamped < 0.9f) 1f else (1f - clamped) * 10f
                    val gB = if (clamped > 0.1f) 1f else clamped * 10f
                    gA.coerceIn(0f, 1f) to gB.coerceIn(0f, 1f)
                }
                CrossfaderCurve.CONSTANT_POWER -> {
                    val angle = clamped * (PI / 2.0)
                    cos(angle).toFloat() to sin(angle).toFloat()
                }
            }
        }
    }

    internal class DeckChannel(val index: Int) {
        @Volatile var track: CloudTrack? = null
        @Volatile var hasMultiStem: Boolean = false
        @Volatile var monoPcm: FloatArray = FloatArray(0)
        @Volatile var stemVocals: FloatArray = FloatArray(0)
        @Volatile var stemDrums: FloatArray = FloatArray(0)
        @Volatile var stemBass: FloatArray = FloatArray(0)
        @Volatile var stemHarmonics: FloatArray = FloatArray(0)
        @Volatile var frameCount: Int = 0
        @Volatile var sourceSampleRate: Int = SAMPLE_RATE

        @Volatile var isPlaying: Boolean = false
        @Volatile var slipMode: Boolean = false
        @Volatile var keyLock: Boolean = true
        @Volatile var syncEnabled: Boolean = false
        @Volatile var pflCue: Boolean = false
        @Volatile var crossfaderAssign: CrossfaderAssign =
            if (index % 2 == 0) CrossfaderAssign.A else CrossfaderAssign.B

        // Playback cursor in fractional source samples
        @Volatile var cursor: Double = 0.0
        @Volatile var slipCursor: Double = 0.0
        @Volatile var scratchVelocity: Float = 0f
        @Volatile var isScratching: Boolean = false
        @Volatile var vinylBrakeFactor: Float = 1f
        @Volatile var isBraking: Boolean = false
        @Volatile var pitchRatio: Double = 1.0 // 0.5..2.0
        @Volatile var pitchBendOffset: Double = 0.0

        // Mixer channel parameters
        @Volatile var gainTrim: Float = 1f
        @Volatile var volumeFader: Float = if (index < 2) 0.85f else 0.75f
        @Volatile var eqLow: Float = 1f // 0..2
        @Volatile var eqMid: Float = 1f
        @Volatile var eqHigh: Float = 1f
        @Volatile var killLow: Boolean = false
        @Volatile var killMid: Boolean = false
        @Volatile var killHigh: Boolean = false

        // Neural Mix 4-Stem controls (0..1.5)
        @Volatile var stemVocalGain: Float = 1f
        @Volatile var stemDrumGain: Float = 1f
        @Volatile var stemBassGain: Float = 1f
        @Volatile var stemHarmonicGain: Float = 1f
        @Volatile var channelStripMode: ChannelStripMode = ChannelStripMode.EQ

        // Bipolar LP/HP filter: -1.0 (LPF) .. 0.0 (Bypass) .. +1.0 (HPF)
        @Volatile var filterValue: Float = 0f

        // Loop state (in source frames)
        @Volatile var loopActive: Boolean = false
        @Volatile var loopStartFrame: Double = 0.0
        @Volatile var loopEndFrame: Double = 0.0
        @Volatile var loopBeats: Double = 4.0

        // Real-time FX state
        @Volatile var fxType: AudioFxType = AudioFxType.NONE
        @Volatile var fxWet: Float = 0f // 0..1
        @Volatile var fxParamX: Float = 0.5f // 0..1 (rate/time/freq)
        @Volatile var fxParamY: Float = 0.5f // 0..1 (feedback/resonance)

        // DSP filter state variables (per channel)
        var lpCrossover = 0f
        var hpPrevIn = 0f
        var hpPrevOut = 0f
        var svfLow = 0f
        var svfBand = 0f
        var svfHigh = 0f
        var echoDelayBuf = FloatArray(SAMPLE_RATE) // 1s circular echo buffer
        var echoWriteIdx = 0
        var flangerBuf = FloatArray(2048)
        var flangerIdx = 0
        var flangerLfoPhase = 0.0
        var gatePhase = 0.0
        var bitcrushHold = 0f
        var bitcrushCount = 0
        var vuRms = 0f
    }

    private data class ActiveOneShot(
        val samples: FloatArray,
        var pos: Int = 0,
        val gain: Float = 0.9f
    )

    private val decks = Array(DECK_COUNT) { DeckChannel(it) }
    private val activeOneShots = ArrayList<ActiveOneShot>(16)
    private val oneShotLock = Any()
    private val samplerBank: List<Pair<String, FloatArray>> = StarterTrackGenerator.generateSamplerPads()

    // Master bus controls
    @Volatile var crossfader: Float = 0.5f // 0 = A, 1 = B
    @Volatile var crossfaderCurve: CrossfaderCurve = CrossfaderCurve.CONSTANT_POWER
    @Volatile var masterGain: Float = 0.9f
    @Volatile var headphoneMix: Float = 0.5f // 0 = Cue, 1 = Master
    @Volatile var splitCue: Boolean = false
    @Volatile var masterDeckIndex: Int = 0
    @Volatile var quantizeEnabled: Boolean = true

    // Master telemetry
    @Volatile private var masterLeftVu: Float = 0f
    @Volatile private var masterRightVu: Float = 0f

    // Sequencer / Looper state (4 rows x 8 steps synced to Master BPM)
    val sequencerGrid = Array(4) { BooleanArray(8) }
    @Volatile var sequencerEnabled: Boolean = false
    @Volatile var currentSequencerStep: Int = 0
    private var sequencerAccumSamples: Double = 0.0

    // Live WAV Recorder
    private val isRecordingFlag = AtomicBoolean(false)
    private var wavOutStream: BufferedOutputStream? = null
    private var wavFile: File? = null
    private var wavDataBytes: Long = 0L
    @Volatile var lastRecordedFilePath: String? = null

    private var audioThread: Thread? = null
    private val running = AtomicBoolean(false)

    fun start() {
        if (running.compareAndSet(false, true)) {
            audioThread = Thread({ runAudioLoop() }, "DeckFlow-DSP").apply {
                priority = Thread.MAX_PRIORITY
                isDaemon = true
                start()
            }
        }
    }

    fun stop() {
        running.set(false)
        stopRecording()
        audioThread?.join(400)
        audioThread = null
    }

    fun loadBuiltinTrack(deckIndex: Int, track: CloudTrack, stems: StarterTrackGenerator.MultiStemAudio) {
        val d = decks.getOrNull(deckIndex) ?: return
        d.isPlaying = false
        d.track = track
        d.stemVocals = stems.vocals
        d.stemDrums = stems.drums
        d.stemBass = stems.bass
        d.stemHarmonics = stems.harmonics
        d.monoPcm = FloatArray(0)
        d.hasMultiStem = true
        d.sourceSampleRate = stems.sampleRate
        d.frameCount = stems.frameCount
        d.cursor = 0.0
        d.slipCursor = 0.0
        d.loopActive = false
        d.pitchRatio = 1.0
        d.vinylBrakeFactor = 1f
        d.isBraking = false
        d.gainTrim = dbToLinear(track.autoGainDb.toFloat())
    }

    fun loadMonoPcmTrack(deckIndex: Int, track: CloudTrack, pcm: FloatArray, sampleRate: Int) {
        val d = decks.getOrNull(deckIndex) ?: return
        d.isPlaying = false
        d.track = track
        d.monoPcm = pcm
        d.hasMultiStem = false
        d.sourceSampleRate = sampleRate.coerceAtLeast(8000)
        d.frameCount = pcm.size
        d.cursor = 0.0
        d.slipCursor = 0.0
        d.loopActive = false
        d.pitchRatio = 1.0
        d.vinylBrakeFactor = 1f
        d.isBraking = false
        d.gainTrim = dbToLinear(track.autoGainDb.toFloat())
    }

    fun setPlaying(deckIndex: Int, playing: Boolean) {
        val d = decks.getOrNull(deckIndex) ?: return
        if (d.frameCount == 0) return
        if (playing) {
            d.vinylBrakeFactor = 1f
            d.isBraking = false
            if (d.syncEnabled) alignDeckPhaseToMaster(deckIndex)
        }
        d.isPlaying = playing
    }

    fun togglePlay(deckIndex: Int): Boolean {
        val d = decks.getOrNull(deckIndex) ?: return false
        setPlaying(deckIndex, !d.isPlaying)
        return d.isPlaying
    }

    fun triggerCue(deckIndex: Int) {
        val d = decks.getOrNull(deckIndex) ?: return
        val cueMs = d.track?.hotCues?.firstOrNull()?.positionMs ?: 0L
        d.cursor = msToFrames(d, cueMs).toDouble()
        d.slipCursor = d.cursor
        d.isPlaying = false
    }

    fun triggerVinylBrake(deckIndex: Int) {
        val d = decks.getOrNull(deckIndex) ?: return
        if (d.isPlaying) {
            d.isBraking = true
        }
    }

    fun seekToMs(deckIndex: Int, positionMs: Long) {
        val d = decks.getOrNull(deckIndex) ?: return
        if (d.frameCount <= 0) return
        val frame = msToFrames(d, positionMs).coerceIn(0, d.frameCount - 1)
        d.cursor = frame.toDouble()
        if (!d.slipMode) d.slipCursor = d.cursor
    }

    fun jumpHotCue(deckIndex: Int, cue: HotCuePoint) {
        val d = decks.getOrNull(deckIndex) ?: return
        if (d.frameCount <= 0) return
        var targetMs = cue.positionMs
        if (quantizeEnabled && d.isPlaying) {
            targetMs = quantizeMsToBeatGrid(d, targetMs)
        }
        d.cursor = msToFrames(d, targetMs).coerceIn(0, d.frameCount - 1).toDouble()
        if (!d.isPlaying) setPlaying(deckIndex, true)
    }

    fun beatJump(deckIndex: Int, beats: Double) {
        val d = decks.getOrNull(deckIndex) ?: return
        val bpm = d.track?.bpm ?: 126.0
        val deltaMs = (beats * (60_000.0 / bpm)).toLong()
        val curMs = getPositionMs(deckIndex)
        val nextMs = (curMs + deltaMs).coerceIn(0L, getDurationMs(deckIndex))
        seekToMs(deckIndex, nextMs)
    }

    fun toggleAutoLoop(deckIndex: Int, beats: Double) {
        val d = decks.getOrNull(deckIndex) ?: return
        if (d.frameCount <= 0) return
        if (d.loopActive && abs(d.loopBeats - beats) < 0.01) {
            d.loopActive = false
            return
        }
        val bpm = d.track?.bpm ?: 126.0
        val beatFrames = (60.0 / bpm) * d.sourceSampleRate
        val loopLenFrames = (beatFrames * beats).coerceAtLeast(512.0)
        val start = if (quantizeEnabled) {
            val offsetFrames = ((d.track?.beatGridOffsetMs ?: 0L) / 1000.0) * d.sourceSampleRate
            val beatIdx = ((d.cursor - offsetFrames) / beatFrames).toLong()
            (offsetFrames + beatIdx * beatFrames).coerceAtLeast(0.0)
        } else {
            d.cursor
        }
        d.loopStartFrame = start.coerceIn(0.0, (d.frameCount - loopLenFrames).coerceAtLeast(0.0))
        d.loopEndFrame = (d.loopStartFrame + loopLenFrames).coerceAtMost(d.frameCount.toDouble())
        d.loopBeats = beats
        d.loopActive = true
    }

    fun shiftLoop(deckIndex: Int, beatsDelta: Double) {
        val d = decks.getOrNull(deckIndex) ?: return
        if (!d.loopActive || d.frameCount <= 0) return
        val bpm = d.track?.bpm ?: 126.0
        val shiftFrames = (60.0 / bpm) * d.sourceSampleRate * beatsDelta
        val len = d.loopEndFrame - d.loopStartFrame
        val newStart = (d.loopStartFrame + shiftFrames).coerceIn(0.0, (d.frameCount - len).coerceAtLeast(0.0))
        d.loopStartFrame = newStart
        d.loopEndFrame = newStart + len
    }

    fun clearLoop(deckIndex: Int) {
        decks.getOrNull(deckIndex)?.loopActive = false
    }

    fun activateSavedLoop(deckIndex: Int, loop: SavedLoop) {
        val d = decks.getOrNull(deckIndex) ?: return
        if (d.frameCount <= 0) return
        d.loopStartFrame = msToFrames(d, loop.startMs).toDouble()
        d.loopEndFrame = msToFrames(d, loop.endMs).toDouble().coerceAtLeast(d.loopStartFrame + 512.0)
        d.loopBeats = loop.beats.toDouble()
        d.loopActive = true
        d.cursor = d.loopStartFrame
    }

    fun setScratch(deckIndex: Int, active: Boolean, velocity: Float = 0f) {
        val d = decks.getOrNull(deckIndex) ?: return
        if (active && !d.isScratching) {
            d.slipCursor = d.cursor
        } else if (!active && d.isScratching && d.slipMode) {
            d.cursor = d.slipCursor.coerceIn(0.0, (d.frameCount - 1).coerceAtLeast(0).toDouble())
        }
        d.isScratching = active
        d.scratchVelocity = velocity.coerceIn(-4f, 4f)
    }

    fun setPitchRatio(deckIndex: Int, ratio: Double) {
        decks.getOrNull(deckIndex)?.pitchRatio = ratio.coerceIn(0.5, 2.0)
    }

    fun setPitchBend(deckIndex: Int, bendOffset: Double) {
        decks.getOrNull(deckIndex)?.pitchBendOffset = bendOffset.coerceIn(-0.08, 0.08)
    }

    fun toggleSync(deckIndex: Int): Boolean {
        val d = decks.getOrNull(deckIndex) ?: return false
        d.syncEnabled = !d.syncEnabled
        if (d.syncEnabled) {
            syncDeckToMaster(deckIndex)
        }
        return d.syncEnabled
    }

    fun syncDeckToMaster(deckIndex: Int) {
        val d = decks.getOrNull(deckIndex) ?: return
        val masterIdx = if (masterDeckIndex == deckIndex) {
            decks.indices.firstOrNull { it != deckIndex && decks[it].isPlaying } ?: masterDeckIndex
        } else masterDeckIndex
        val master = decks.getOrNull(masterIdx) ?: return
        if (master === d) return

        val masterTrackBpm = master.track?.bpm ?: 126.0
        val effectiveMasterBpm = masterTrackBpm * master.pitchRatio
        val deckTrackBpm = d.track?.bpm ?: 126.0
        if (deckTrackBpm > 1.0) {
            var targetRatio = effectiveMasterBpm / deckTrackBpm
            // Respect half/double time if tracks differ by ~2x
            if (targetRatio > 1.65) targetRatio /= 2.0
            if (targetRatio < 0.6) targetRatio *= 2.0
            d.pitchRatio = targetRatio.coerceIn(0.5, 2.0)
        }
        alignDeckPhaseToMaster(deckIndex)
    }

    private fun alignDeckPhaseToMaster(deckIndex: Int) {
        val d = decks.getOrNull(deckIndex) ?: return
        val master = decks.getOrNull(masterDeckIndex) ?: return
        if (master === d || d.frameCount <= 0 || master.frameCount <= 0) return

        val mBpm = (master.track?.bpm ?: 126.0)
        val mBeatFrames = (60.0 / mBpm) * master.sourceSampleRate
        val mOffset = ((master.track?.beatGridOffsetMs ?: 0L) / 1000.0) * master.sourceSampleRate
        val mPhase = (((master.cursor - mOffset) % mBeatFrames) + mBeatFrames) % mBeatFrames / mBeatFrames

        val dBpm = (d.track?.bpm ?: 126.0)
        val dBeatFrames = (60.0 / dBpm) * d.sourceSampleRate
        val dOffset = ((d.track?.beatGridOffsetMs ?: 0L) / 1000.0) * d.sourceSampleRate
        val dBeatIdx = ((d.cursor - dOffset) / dBeatFrames).toLong()
        val aligned = dOffset + (dBeatIdx + mPhase) * dBeatFrames
        d.cursor = aligned.coerceIn(0.0, (d.frameCount - 1).toDouble())
    }

    fun setChannelControls(
        deckIndex: Int,
        volume: Float? = null,
        gainTrim: Float? = null,
        eqLow: Float? = null,
        eqMid: Float? = null,
        eqHigh: Float? = null,
        killLow: Boolean? = null,
        killMid: Boolean? = null,
        killHigh: Boolean? = null,
        stemVocal: Float? = null,
        stemDrum: Float? = null,
        stemBass: Float? = null,
        stemHarmonic: Float? = null,
        filterValue: Float? = null,
        stripMode: ChannelStripMode? = null,
        pflCue: Boolean? = null,
        slipMode: Boolean? = null,
        keyLock: Boolean? = null,
        assign: CrossfaderAssign? = null
    ) {
        val d = decks.getOrNull(deckIndex) ?: return
        volume?.let { d.volumeFader = it.coerceIn(0f, 1f) }
        gainTrim?.let { d.gainTrim = it.coerceIn(0.25f, 2.5f) }
        eqLow?.let { d.eqLow = it.coerceIn(0f, 2f) }
        eqMid?.let { d.eqMid = it.coerceIn(0f, 2f) }
        eqHigh?.let { d.eqHigh = it.coerceIn(0f, 2f) }
        killLow?.let { d.killLow = it }
        killMid?.let { d.killMid = it }
        killHigh?.let { d.killHigh = it }
        stemVocal?.let { d.stemVocalGain = it.coerceIn(0f, 1.5f) }
        stemDrum?.let { d.stemDrumGain = it.coerceIn(0f, 1.5f) }
        stemBass?.let { d.stemBassGain = it.coerceIn(0f, 1.5f) }
        stemHarmonic?.let { d.stemHarmonicGain = it.coerceIn(0f, 1.5f) }
        filterValue?.let { d.filterValue = it.coerceIn(-1f, 1f) }
        stripMode?.let { d.channelStripMode = it }
        pflCue?.let { d.pflCue = it }
        slipMode?.let { d.slipMode = it }
        keyLock?.let { d.keyLock = it }
        assign?.let { d.crossfaderAssign = it }
    }

    fun setDeckFx(deckIndex: Int, fxType: AudioFxType, wet: Float, paramX: Float, paramY: Float) {
        val d = decks.getOrNull(deckIndex) ?: return
        d.fxType = fxType
        d.fxWet = wet.coerceIn(0f, 1f)
        d.fxParamX = paramX.coerceIn(0f, 1f)
        d.fxParamY = paramY.coerceIn(0f, 1f)
    }

    fun triggerSamplerPad(padIndex: Int, gain: Float = 0.85f) {
        val pad = samplerBank.getOrNull(padIndex) ?: return
        synchronized(oneShotLock) {
            if (activeOneShots.size >= 16) activeOneShots.removeAt(0)
            activeOneShots.add(ActiveOneShot(pad.second, 0, gain))
        }
    }

    fun getSamplerPadLabels(): List<String> = samplerBank.map { it.first }

    fun toggleSequencerStep(row: Int, step: Int): Boolean {
        if (row !in 0..3 || step !in 0..7) return false
        sequencerGrid[row][step] = !sequencerGrid[row][step]
        return sequencerGrid[row][step]
    }

    fun startRecording(outputDir: File): Boolean {
        if (isRecordingFlag.get()) return false
        return try {
            outputDir.mkdirs()
            val file = File(outputDir, "deckflow_mix_${System.currentTimeMillis()}.wav")
            val fos = FileOutputStream(file)
            val bos = BufferedOutputStream(fos)
            // Write 44-byte placeholder WAV header
            bos.write(ByteArray(44))
            wavFile = file
            wavOutStream = bos
            wavDataBytes = 0L
            isRecordingFlag.set(true)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun stopRecording(): File? {
        if (!isRecordingFlag.compareAndSet(true, false)) return null
        val file = wavFile
        val bos = wavOutStream
        wavOutStream = null
        try {
            bos?.flush()
            bos?.close()
            if (file != null && file.exists()) {
                patchWavHeader(file, wavDataBytes)
                lastRecordedFilePath = file.absolutePath
            }
        } catch (_: Exception) {
        }
        return file
    }

    fun getDeckTelemetry(deckIndex: Int): DeckDspTelemetry {
        val d = decks.getOrNull(deckIndex) ?: return DeckDspTelemetry(deckIndex)
        val track = d.track
        val durMs = getDurationMs(deckIndex)
        val posMs = getPositionMs(deckIndex)
        val baseBpm = track?.bpm ?: 126.0
        val effectiveBpm = baseBpm * (d.pitchRatio + d.pitchBendOffset)
        val pitchPct = ((d.pitchRatio - 1.0) * 100.0)
        val beatDurMs = 60_000.0 / effectiveBpm.coerceAtLeast(40.0)
        val phase = (((posMs - (track?.beatGridOffsetMs ?: 0L)) % beatDurMs) / beatDurMs).toFloat().let {
            if (it < 0f) it + 1f else it
        }
        return DeckDspTelemetry(
            deckIndex = deckIndex,
            isPlaying = d.isPlaying,
            positionMs = posMs,
            durationMs = durMs,
            effectiveBpm = effectiveBpm,
            pitchPercent = pitchPct,
            vuLevel = d.vuRms.coerceIn(0f, 1f),
            loopActive = d.loopActive,
            loopStartMs = framesToMs(d, d.loopStartFrame),
            loopEndMs = framesToMs(d, d.loopEndFrame),
            loopBeats = d.loopBeats,
            beatPhase = phase
        )
    }

    fun getMasterTelemetry(): MasterTelemetry {
        val mDeck = decks.getOrNull(masterDeckIndex)
        val mBpm = (mDeck?.track?.bpm ?: 126.0) * (mDeck?.pitchRatio ?: 1.0)
        val recMs = if (isRecordingFlag.get()) {
            (wavDataBytes / (SAMPLE_RATE * 4L)) * 1000L
        } else 0L
        return MasterTelemetry(
            leftVu = masterLeftVu.coerceIn(0f, 1f),
            rightVu = masterRightVu.coerceIn(0f, 1f),
            masterBpm = mBpm,
            masterBeatPhase = getDeckTelemetry(masterDeckIndex).beatPhase,
            isRecording = isRecordingFlag.get(),
            recordingDurationMs = recMs
        )
    }

    fun getPositionMs(deckIndex: Int): Long {
        val d = decks.getOrNull(deckIndex) ?: return 0L
        return framesToMs(d, d.cursor)
    }

    fun getDurationMs(deckIndex: Int): Long {
        val d = decks.getOrNull(deckIndex) ?: return 0L
        return if (d.frameCount > 0) ((d.frameCount.toDouble() / d.sourceSampleRate) * 1000.0).toLong()
        else d.track?.durationMs ?: 0L
    }

    private fun msToFrames(d: DeckChannel, ms: Long): Int =
        ((ms / 1000.0) * d.sourceSampleRate).toInt()

    private fun framesToMs(d: DeckChannel, frames: Double): Long =
        ((frames / d.sourceSampleRate.coerceAtLeast(8000)) * 1000.0).toLong()

    private fun quantizeMsToBeatGrid(d: DeckChannel, targetMs: Long): Long {
        val bpm = d.track?.bpm ?: return targetMs
        val offset = d.track?.beatGridOffsetMs ?: 0L
        val beatMs = 60_000.0 / bpm
        val beatsFromOffset = kotlin.math.round((targetMs - offset) / beatMs)
        return (offset + beatsFromOffset * beatMs).toLong().coerceAtLeast(0L)
    }

    private fun dbToLinear(db: Float): Float = 10.0.pow(db / 20.0).toFloat().coerceIn(0.25f, 2.5f)

    private fun runAudioLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(BUFFER_FRAMES * 4)

        val audioTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            return
        }

        val pcmShorts = ShortArray(BUFFER_FRAMES * 2)
        val wavByteBuf = ByteArray(BUFFER_FRAMES * 4)

        try {
            audioTrack.play()
        } catch (_: Exception) {
            audioTrack.release()
            return
        }

        val deckSamples = FloatArray(DECK_COUNT)

        while (running.get()) {
            var sumL = 0f
            var sumR = 0f

            // Step sequencer clock synced to Master BPM
            if (sequencerEnabled) {
                val masterBpm = (decks[masterDeckIndex].track?.bpm ?: 126.0) * decks[masterDeckIndex].pitchRatio
                val stepSamples = (60.0 / (masterBpm * 2.0)) * SAMPLE_RATE // 8th-note steps
                sequencerAccumSamples += BUFFER_FRAMES
                if (sequencerAccumSamples >= stepSamples) {
                    sequencerAccumSamples -= stepSamples
                    currentSequencerStep = (currentSequencerStep + 1) % 8
                    val stepPadMap = intArrayOf(0, 1, 2, 8) // Kick, Clap, CH Hat, Chord Stab
                    for (row in 0..3) {
                        if (sequencerGrid[row][currentSequencerStep]) {
                            triggerSamplerPad(stepPadMap[row], 0.72f)
                        }
                    }
                }
            }

            val xf = crossfader.coerceIn(0f, 1f)
            val (gainA, gainB) = computeCrossfaderGains(xf, crossfaderCurve)

            for (frame in 0 until BUFFER_FRAMES) {
                var mainMixL = 0f
                var mainMixR = 0f
                var cueMix = 0f

                for (di in 0 until DECK_COUNT) {
                    val d = decks[di]
                    val raw = sampleDeckFrame(d)
                    val processed = processChannelDsp(d, raw)
                    deckSamples[di] = processed
                    d.vuRms = d.vuRms * 0.992f + abs(processed) * 0.008f

                    val xfGain = when (d.crossfaderAssign) {
                        CrossfaderAssign.A -> gainA
                        CrossfaderAssign.B -> gainB
                        CrossfaderAssign.THRU -> 1f
                    }
                    val postFader = processed * d.volumeFader * xfGain * d.gainTrim
                    mainMixL += postFader
                    mainMixR += postFader
                    if (d.pflCue) {
                        cueMix += processed * d.gainTrim * 0.8f
                    }
                }

                // Mix 16-pad Sampler & Sequencer one-shots
                var samplerSum = 0f
                synchronized(oneShotLock) {
                    val iter = activeOneShots.iterator()
                    while (iter.hasNext()) {
                        val s = iter.next()
                        if (s.pos < s.samples.size) {
                            samplerSum += s.samples[s.pos++] * s.gain
                        } else {
                            iter.remove()
                        }
                    }
                }
                mainMixL += samplerSum
                mainMixR += samplerSum

                // Headphone / Split Cue routing
                val outL: Float
                val outR: Float
                if (splitCue) {
                    outL = tanh((cueMix * 0.8f).toDouble()).toFloat() * masterGain
                    outR = tanh(((mainMixL + mainMixR) * 0.5f).toDouble()).toFloat() * masterGain
                } else {
                    val cueBlend = if (decks.any { it.pflCue }) (1f - headphoneMix) * 0.35f else 0f
                    val masterL = tanh((mainMixL * masterGain + cueMix * cueBlend).toDouble()).toFloat()
                    val masterR = tanh((mainMixR * masterGain + cueMix * cueBlend).toDouble()).toFloat()
                    outL = masterL
                    outR = masterR
                }

                sumL += outL * outL
                sumR += outR * outR

                val sL = (outL.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                val sR = (outR.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                pcmShorts[frame * 2] = sL
                pcmShorts[frame * 2 + 1] = sR

                if (isRecordingFlag.get()) {
                    val bi = frame * 4
                    wavByteBuf[bi] = (sL.toInt() and 0xFF).toByte()
                    wavByteBuf[bi + 1] = ((sL.toInt() shr 8) and 0xFF).toByte()
                    wavByteBuf[bi + 2] = (sR.toInt() and 0xFF).toByte()
                    wavByteBuf[bi + 3] = ((sR.toInt() shr 8) and 0xFF).toByte()
                }
            }

            masterLeftVu = masterLeftVu * 0.7f + sqrt(sumL / BUFFER_FRAMES) * 0.3f * 1.6f
            masterRightVu = masterRightVu * 0.7f + sqrt(sumR / BUFFER_FRAMES) * 0.3f * 1.6f

            audioTrack.write(pcmShorts, 0, pcmShorts.size)

            if (isRecordingFlag.get()) {
                try {
                    wavOutStream?.write(wavByteBuf, 0, wavByteBuf.size)
                    wavDataBytes += wavByteBuf.size
                } catch (_: Exception) {
                }
            }
        }

        try {
            audioTrack.stop()
        } catch (_: Exception) {
        }
        audioTrack.release()
    }

    private fun sampleDeckFrame(d: DeckChannel): Float {
        val count = d.frameCount
        if (count <= 1) return 0f
        if (!d.isPlaying && !d.isScratching) return 0f

        if (d.isBraking) {
            d.vinylBrakeFactor -= 0.00008f
            if (d.vinylBrakeFactor <= 0.02f) {
                d.vinylBrakeFactor = 1f
                d.isBraking = false
                d.isPlaying = false
                return 0f
            }
        }

        val rateRatio = d.sourceSampleRate.toDouble() / SAMPLE_RATE.toDouble()
        val effectiveRate = if (d.isScratching) {
            d.scratchVelocity.toDouble() * rateRatio
        } else {
            (d.pitchRatio + d.pitchBendOffset) * d.vinylBrakeFactor * rateRatio
        }

        // Advance slip cursor smoothly in background
        if (d.slipMode && d.isPlaying) {
            d.slipCursor += (d.pitchRatio + d.pitchBendOffset) * rateRatio
            if (d.slipCursor >= count) d.slipCursor -= count
        }

        val idx0 = d.cursor.toInt().coerceIn(0, count - 1)
        val idx1 = (idx0 + 1).coerceAtMost(count - 1)
        val frac = (d.cursor - idx0).toFloat().coerceIn(0f, 1f)

        val sample = if (d.hasMultiStem) {
            val v = lerp(d.stemVocals, idx0, idx1, frac) * d.stemVocalGain
            val dr = lerp(d.stemDrums, idx0, idx1, frac) * d.stemDrumGain
            val b = lerp(d.stemBass, idx0, idx1, frac) * d.stemBassGain
            val h = lerp(d.stemHarmonics, idx0, idx1, frac) * d.stemHarmonicGain
            if (d.channelStripMode == ChannelStripMode.STEMS) {
                v + dr + b + h
            } else {
                // Full mix when in classic EQ mode
                lerp(d.stemVocals, idx0, idx1, frac) +
                    lerp(d.stemDrums, idx0, idx1, frac) +
                    lerp(d.stemBass, idx0, idx1, frac) +
                    lerp(d.stemHarmonics, idx0, idx1, frac)
            }
        } else {
            lerp(d.monoPcm, idx0, idx1, frac)
        }

        var nextCursor = d.cursor + effectiveRate
        if (d.loopActive && d.loopEndFrame > d.loopStartFrame + 64.0) {
            if (nextCursor >= d.loopEndFrame) {
                nextCursor = d.loopStartFrame + (nextCursor - d.loopEndFrame)
            } else if (nextCursor < d.loopStartFrame && effectiveRate < 0) {
                nextCursor = d.loopEndFrame - (d.loopStartFrame - nextCursor)
            }
        } else {
            if (nextCursor >= count) {
                nextCursor = 0.0
                if (!d.isScratching) {
                    // Loop or stop cleanly at track end
                    d.isPlaying = false
                }
            } else if (nextCursor < 0.0) {
                nextCursor += count
            }
        }
        d.cursor = nextCursor
        return sample
    }

    private fun processChannelDsp(d: DeckChannel, x: Float): Float {
        if (x == 0f && d.fxType == AudioFxType.NONE) return 0f

        // 1. 3-band crossover split (Low < 260 Hz, Mid 260..3200 Hz, High > 3200 Hz)
        d.lpCrossover += 0.036f * (x - d.lpCrossover)
        val lowBand = d.lpCrossover
        val highBand = 0.72f * (d.hpPrevOut + x - d.hpPrevIn)
        d.hpPrevIn = x
        d.hpPrevOut = highBand
        val midBand = x - lowBand - highBand

        var shaped = if (d.channelStripMode == ChannelStripMode.EQ || !d.hasMultiStem) {
            if (d.channelStripMode == ChannelStripMode.STEMS && !d.hasMultiStem) {
                // Spectral Neural Mix approximation for imported mono/stereo files:
                // Bass = lowBand, Drums = transient punch (low+high), Harmonics = mid, Vocals = upper-mid
                val bassOut = lowBand * d.stemBassGain
                val drumOut = (lowBand * 0.35f + highBand * 0.7f) * d.stemDrumGain
                val harmOut = midBand * 0.55f * d.stemHarmonicGain
                val voxOut = midBand * 0.55f * d.stemVocalGain
                bassOut + drumOut + harmOut + voxOut
            } else {
                val l = if (d.killLow) 0f else lowBand * d.eqLow
                val m = if (d.killMid) 0f else midBand * d.eqMid
                val h = if (d.killHigh) 0f else highBand * d.eqHigh
                l + m + h
            }
        } else {
            x
        }

        // 2. Bipolar Resonant Chamberlin State-Variable Filter (LPF < 0 < HPF)
        val fv = d.filterValue
        if (abs(fv) > 0.03f) {
            val cutoffHz = if (fv < 0f) {
                // Sweep 14000 Hz down to 120 Hz
                14000f * (0.0085f.pow(-fv))
            } else {
                // Sweep 40 Hz up to 6800 Hz
                40f * (170f.pow(fv))
            }
            val f = (2f * sin(PI * min(cutoffHz.toDouble(), SAMPLE_RATE * 0.4) / SAMPLE_RATE)).toFloat()
            val q = 0.55f // subtle resonant club bite
            d.svfLow += f * d.svfBand
            d.svfHigh = shaped - d.svfLow - q * d.svfBand
            d.svfBand += f * d.svfHigh
            shaped = if (fv < 0f) d.svfLow else d.svfHigh
        }

        // 3. Real-Time Channel Audio FX Bus
        if (d.fxType != AudioFxType.NONE && d.fxWet > 0.01f) {
            val wet = d.fxWet
            val dry = 1f - wet * 0.4f
            val fxSample = when (d.fxType) {
                AudioFxType.ECHO -> {
                    val delaySamples = ((0.12f + d.fxParamX * 0.45f) * SAMPLE_RATE).toInt().coerceIn(200, d.echoDelayBuf.size - 1)
                    val readIdx = (d.echoWriteIdx - delaySamples + d.echoDelayBuf.size) % d.echoDelayBuf.size
                    val delayed = d.echoDelayBuf[readIdx]
                    val fb = (0.25f + d.fxParamY * 0.55f).coerceIn(0f, 0.85f)
                    d.echoDelayBuf[d.echoWriteIdx] = (shaped + delayed * fb).coerceIn(-1f, 1f)
                    d.echoWriteIdx = (d.echoWriteIdx + 1) % d.echoDelayBuf.size
                    delayed
                }
                AudioFxType.REVERB -> {
                    val tap1 = d.echoDelayBuf[(d.echoWriteIdx - 1543 + d.echoDelayBuf.size) % d.echoDelayBuf.size]
                    val tap2 = d.echoDelayBuf[(d.echoWriteIdx - 3191 + d.echoDelayBuf.size) % d.echoDelayBuf.size]
                    val tap3 = d.echoDelayBuf[(d.echoWriteIdx - 5413 + d.echoDelayBuf.size) % d.echoDelayBuf.size]
                    val rev = (tap1 + tap2 + tap3) * 0.33f
                    val fb = (0.3f + d.fxParamY * 0.5f).coerceIn(0f, 0.82f)
                    d.echoDelayBuf[d.echoWriteIdx] = (shaped + rev * fb).coerceIn(-1f, 1f)
                    d.echoWriteIdx = (d.echoWriteIdx + 1) % d.echoDelayBuf.size
                    rev
                }
                AudioFxType.FLANGER -> {
                    d.flangerLfoPhase += (0.3 + d.fxParamX * 3.5) / SAMPLE_RATE
                    if (d.flangerLfoPhase > 1.0) d.flangerLfoPhase -= 1.0
                    val delay = (40 + (0.5 + 0.5 * sin(2 * PI * d.flangerLfoPhase)) * 220).toInt()
                    val rIdx = (d.flangerIdx - delay + d.flangerBuf.size) % d.flangerBuf.size
                    val comb = d.flangerBuf[rIdx]
                    d.flangerBuf[d.flangerIdx] = (shaped + comb * (0.3f + d.fxParamY * 0.5f)).coerceIn(-1f, 1f)
                    d.flangerIdx = (d.flangerIdx + 1) % d.flangerBuf.size
                    comb
                }
                AudioFxType.BITCRUSH -> {
                    val holdN = (2 + (d.fxParamX * 20).toInt()).coerceAtLeast(1)
                    if (d.bitcrushCount++ >= holdN) {
                        d.bitcrushCount = 0
                        val levels = (4f + (1f - d.fxParamY) * 24f)
                        d.bitcrushHold = kotlin.math.round(shaped * levels) / levels
                    }
                    d.bitcrushHold
                }
                AudioFxType.GATE_ROLL -> {
                    val hz = 4.0 + d.fxParamX * 14.0
                    d.gatePhase += hz / SAMPLE_RATE
                    if (d.gatePhase > 1.0) d.gatePhase -= 1.0
                    val duty = 0.25 + d.fxParamY * 0.5
                    if (d.gatePhase < duty) shaped else 0f
                }
                AudioFxType.NONE -> 0f
            }
            shaped = shaped * dry + fxSample * wet
        }

        return shaped
    }

    private fun lerp(arr: FloatArray, i0: Int, i1: Int, frac: Float): Float {
        if (arr.isEmpty()) return 0f
        val a = arr[i0]
        val b = arr[i1]
        return a + (b - a) * frac
    }

    private fun patchWavHeader(file: File, totalAudioLen: Long) {
        val totalDataLen = totalAudioLen + 36
        val byteRate = SAMPLE_RATE * 2 * 16 / 8
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(totalDataLen.toInt())
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1.toShort()) // PCM
        header.putShort(2.toShort()) // Stereo
        header.putInt(SAMPLE_RATE)
        header.putInt(byteRate)
        header.putShort(4.toShort())
        header.putShort(16.toShort())
        header.put("data".toByteArray())
        header.putInt(totalAudioLen.toInt())

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(header.array())
        }
    }
}
