package com.example.audio

import com.example.data.model.CloudPlaylist
import com.example.data.model.CloudTrack
import com.example.data.model.HotCuePoint
import com.example.data.model.SavedLoop
import com.example.data.model.TrackSourceType
import com.example.data.model.VjPreset
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Generates genuine multi-stem PCM audio buffers (44.1 kHz stereo interleaved or per-stem mono/stereo)
 * for starter multi-genre tracks and 16-pad sampler / 4x4 looper banks so Neural Mix stem sliders,
 * 3-band EQ, resonant LP/HP filters, beat sync, and scratching operate on real audio DSP buffers.
 */
object StarterTrackGenerator {
    const val SAMPLE_RATE = 44100

    data class MultiStemAudio(
        val sampleRate: Int,
        val frameCount: Int,
        val vocals: FloatArray,
        val drums: FloatArray,
        val bass: FloatArray,
        val harmonics: FloatArray
    ) {
        fun mixDownMono(): FloatArray {
            val out = FloatArray(frameCount)
            for (i in 0 until frameCount) {
                out[i] = (vocals[i] + drums[i] + bass[i] + harmonics[i]).coerceIn(-1f, 1f)
            }
            return out
        }
    }

    data class StarterTrackSpec(
        val assetId: String,
        val title: String,
        val artist: String,
        val genre: String,
        val bpm: Double,
        val musicalKey: String,
        val camelotCode: String,
        val artworkKey: String,
        val vjPreset: VjPreset,
        val bars: Int,
        val rootMidi: Int,
        val patternStyle: PatternStyle
    )

    enum class PatternStyle {
        TECHNO_DRIVE,
        DEEP_HOUSE,
        MELODIC_AFRO,
        DRUM_AND_BASS,
        TRAP_808,
        DUB_CHORD
    }

    val starterSpecs: List<StarterTrackSpec> = listOf(
        StarterTrackSpec(
            assetId = "stem_neon_horizon",
            title = "Neon Horizon",
            artist = "Kora & Pulse",
            genre = "Melodic Techno",
            bpm = 126.0,
            musicalKey = "A minor",
            camelotCode = "8A",
            artworkKey = "cover_1",
            vjPreset = VjPreset.CYBER_TUNNEL,
            bars = 16,
            rootMidi = 45, // A2
            patternStyle = PatternStyle.TECHNO_DRIVE
        ),
        StarterTrackSpec(
            assetId = "stem_velvet_tide",
            title = "Velvet Tide",
            artist = "Solstice Collective",
            genre = "Deep House",
            bpm = 124.0,
            musicalKey = "C major",
            camelotCode = "8B",
            artworkKey = "cover_2",
            vjPreset = VjPreset.LIQUID_PRISM,
            bars = 16,
            rootMidi = 48, // C3
            patternStyle = PatternStyle.DEEP_HOUSE
        ),
        StarterTrackSpec(
            assetId = "stem_solar_flare",
            title = "Solar Flare",
            artist = "Vespera",
            genre = "Afro-Tech",
            bpm = 122.0,
            musicalKey = "E minor",
            camelotCode = "9A",
            artworkKey = "cover_1",
            vjPreset = VjPreset.NEON_PULSE_GRID,
            bars = 16,
            rootMidi = 40, // E2
            patternStyle = PatternStyle.MELODIC_AFRO
        ),
        StarterTrackSpec(
            assetId = "stem_hyperdrive_vip",
            title = "Hyperdrive VIP",
            artist = "SubZero Unit",
            genre = "Drum & Bass",
            bpm = 172.0,
            musicalKey = "F# minor",
            camelotCode = "11A",
            artworkKey = "cover_2",
            vjPreset = VjPreset.LASER_MATRIX,
            bars = 24,
            rootMidi = 42, // F#2
            patternStyle = PatternStyle.DRUM_AND_BASS
        ),
        StarterTrackSpec(
            assetId = "stem_obsidian_808",
            title = "Obsidian 808",
            artist = "Nocturne",
            genre = "Trap / Bass",
            bpm = 140.0,
            musicalKey = "D minor",
            camelotCode = "7A",
            artworkKey = "cover_2",
            vjPreset = VjPreset.VINYL_STROBE,
            bars = 16,
            rootMidi = 38, // D2
            patternStyle = PatternStyle.TRAP_808
        ),
        StarterTrackSpec(
            assetId = "stem_azure_echo",
            title = "Azure Echo",
            artist = "Aether Labs",
            genre = "Dub Techno",
            bpm = 128.0,
            musicalKey = "G minor",
            camelotCode = "6A",
            artworkKey = "cover_1",
            vjPreset = VjPreset.WAVE_HORIZON,
            bars = 16,
            rootMidi = 43, // G2
            patternStyle = PatternStyle.DUB_CHORD
        )
    )

    private val stemCache = HashMap<String, MultiStemAudio>()

    fun getOrGenerateStems(assetId: String): MultiStemAudio {
        stemCache[assetId]?.let { return it }
        val spec = starterSpecs.firstOrNull { it.assetId == assetId } ?: starterSpecs.first()
        val generated = synthesizeMultiStem(spec)
        stemCache[assetId] = generated
        return generated
    }

    fun buildStarterTracksAndPlaylists(
        waveformEncoder: (FloatArray, Int) -> String
    ): Pair<List<CloudTrack>, List<CloudPlaylist>> {
        val tracks = starterSpecs.mapIndexed { idx, spec ->
            val stems = getOrGenerateStems(spec.assetId)
            val mixed = stems.mixDownMono()
            val durationMs = ((stems.frameCount.toDouble() / stems.sampleRate) * 1000.0).toLong()
            val beatMs = (60_000.0 / spec.bpm).toLong()
            val cues = listOf(
                HotCuePoint(0L, 0L, "INTRO", "#00E5FF"),
                HotCuePoint(1L, beatMs * 16L, "GROOVE", "#00E676"),
                HotCuePoint(2L, beatMs * 32L, "DROP", "#FF5E3A"),
                HotCuePoint(3L, (durationMs - beatMs * 16L).coerceAtLeast(beatMs * 4L), "OUTRO", "#B388FF")
            )
            val loops = listOf(
                SavedLoop(0L, beatMs * 16L, beatMs * 24L, 8L, "8B BUILD"),
                SavedLoop(1L, beatMs * 32L, beatMs * 48L, 16L, "16B PEAK")
            )
            CloudTrack(
                id = spec.assetId,
                title = spec.title,
                artist = spec.artist,
                genre = spec.genre,
                sourceType = TrackSourceType.BUILTIN_STEM.name,
                builtinAssetId = spec.assetId,
                artworkKey = spec.artworkKey,
                vjPreset = spec.vjPreset.name,
                durationMs = durationMs,
                bpm = spec.bpm,
                musicalKey = spec.musicalKey,
                camelotCode = spec.camelotCode,
                beatGridOffsetMs = 0L,
                autoGainDb = -1.0,
                waveformBands = waveformEncoder(mixed, stems.sampleRate),
                hotCues = cues,
                savedLoops = loops,
                playCount = (idx % 3).toLong()
            )
        }

        val playlists = listOf(
            CloudPlaylist(
                id = "crate_club_peak",
                name = "Club Peak Hour",
                description = "High-energy 124–128 BPM Techno & House with Neural Mix stems",
                trackIds = listOf("stem_neon_horizon", "stem_velvet_tide", "stem_azure_echo", "stem_solar_flare"),
                automixEnabled = true
            ),
            CloudPlaylist(
                id = "crate_bass_fx",
                name = "Bass & Halftime",
                description = "140–172 BPM Drum & Bass and 808 weapons",
                trackIds = listOf("stem_hyperdrive_vip", "stem_obsidian_808"),
                automixEnabled = false
            )
        )
        return tracks to playlists
    }

    fun generateSamplerPads(): List<Pair<String, FloatArray>> {
        val sr = SAMPLE_RATE
        fun synthOneShot(lenSec: Double, gen: (Double) -> Float): FloatArray {
            val n = (sr * lenSec).toInt()
            return FloatArray(n) { i -> gen(i.toDouble() / sr).coerceIn(-1f, 1f) }
        }
        return listOf(
            "KICK 909" to synthOneShot(0.35) { t ->
                val f = 52.0 + 130.0 * exp(-t * 28.0)
                (sin(2 * PI * f * t) * exp(-t * 8.0) * 0.95).toFloat()
            },
            "CLAP" to synthOneShot(0.28) { t ->
                val n = ((sin(t * 9123.0) * 43758.5) % 1.0)
                val burst = if (t < 0.04) sin(t * 260.0) else 1.0
                (n * burst * exp(-t * 15.0) * 0.75).toFloat()
            },
            "CH HAT" to synthOneShot(0.12) { t ->
                val n = ((sin(t * 17321.0) * 19384.2) % 1.0)
                val sq = if (sin(2 * PI * 6200.0 * t) > 0) 1.0 else -1.0
                ((n * 0.7 + sq * 0.3) * exp(-t * 32.0) * 0.6).toFloat()
            },
            "OH HAT" to synthOneShot(0.45) { t ->
                val n = ((sin(t * 14121.0) * 19384.2) % 1.0)
                (n * exp(-t * 6.5) * 0.55).toFloat()
            },
            "SNARE" to synthOneShot(0.26) { t ->
                val body = sin(2 * PI * 185.0 * t) * exp(-t * 18.0)
                val wire = ((sin(t * 11213.0) * 43758.5) % 1.0) * exp(-t * 12.0)
                ((body * 0.55 + wire * 0.65) * 0.85).toFloat()
            },
            "SUB DROP" to synthOneShot(1.2) { t ->
                val f = 110.0 * exp(-t * 1.4) + 32.0
                (sin(2 * PI * f * t) * exp(-t * 2.2) * 0.9).toFloat()
            },
            "RISER" to synthOneShot(1.6) { t ->
                val f = 220.0 + t * 880.0
                val env = (t / 1.6).coerceIn(0.0, 1.0)
                (tanh(sin(2 * PI * f * t) * 1.8) * env * 0.5).toFloat()
            },
            "AIR HORN" to synthOneShot(0.85) { t ->
                val s1 = sin(2 * PI * 440.0 * t) + 0.5 * sin(2 * PI * 880.0 * t)
                val s2 = sin(2 * PI * 554.37 * t) + 0.4 * sin(2 * PI * 1108.7 * t)
                (tanh((s1 + s2) * 0.9) * exp(-t * 1.5) * 0.65).toFloat()
            },
            "CHORD STAB" to synthOneShot(0.55) { t ->
                val env = exp(-t * 6.0)
                val c = sin(2 * PI * 261.63 * t) + sin(2 * PI * 311.13 * t) + sin(2 * PI * 392.0 * t) + sin(2 * PI * 466.16 * t)
                (tanh(c * 0.5) * env * 0.7).toFloat()
            },
            "VOX YEAH" to synthOneShot(0.42) { t ->
                val f0 = 240.0 - 45.0 * t
                val form1 = sin(2 * PI * 720.0 * t) * 0.5
                val form2 = sin(2 * PI * 1350.0 * t) * 0.3
                ((sin(2 * PI * f0 * t) * 0.6 + form1 + form2) * exp(-t * 5.0) * 0.7).toFloat()
            },
            "LASER ZAP" to synthOneShot(0.32) { t ->
                val f = 1800.0 * exp(-t * 12.0) + 120.0
                (sin(2 * PI * f * t) * exp(-t * 7.0) * 0.75).toFloat()
            },
            "RIMSHOT" to synthOneShot(0.14) { t ->
                ((sin(2 * PI * 460.0 * t) + sin(2 * PI * 1120.0 * t) * 0.6) * exp(-t * 28.0) * 0.7).toFloat()
            },
            "808 BOOM" to synthOneShot(0.95) { t ->
                val f = 46.0 + 75.0 * exp(-t * 30.0)
                (tanh(sin(2 * PI * f * t) * 1.6) * exp(-t * 2.5) * 0.9).toFloat()
            },
            "ACID SQUELCH" to synthOneShot(0.45) { t ->
                val f = 110.0
                val mod = sin(2 * PI * (420.0 + 900.0 * exp(-t * 7.0)) * t)
                (tanh((sin(2 * PI * f * t) + mod * 0.6) * 2.0) * exp(-t * 4.5) * 0.65).toFloat()
            },
            "CYMBAL CRASH" to synthOneShot(1.3) { t ->
                val n = ((sin(t * 21343.0) * 43758.5) % 1.0)
                (n * exp(-t * 2.6) * 0.55).toFloat()
            },
            "SIREN" to synthOneShot(1.1) { t ->
                val lfo = 680.0 + 260.0 * sin(2 * PI * 4.5 * t)
                (sin(2 * PI * lfo * t) * exp(-t * 1.2) * 0.55).toFloat()
            }
        )
    }

    private fun midiToHz(midi: Int): Double = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)

    private fun synthesizeMultiStem(spec: StarterTrackSpec): MultiStemAudio {
        val sr = SAMPLE_RATE
        val secPerBeat = 60.0 / spec.bpm
        val secPerStep = secPerBeat / 4.0 // 16th note
        val totalSteps = spec.bars * 16
        val frameCount = (totalSteps * secPerStep * sr).toInt()

        val vocals = FloatArray(frameCount)
        val drums = FloatArray(frameCount)
        val bass = FloatArray(frameCount)
        val harmonics = FloatArray(frameCount)

        val minorScale = intArrayOf(0, 2, 3, 5, 7, 8, 10, 12)
        val majorScale = intArrayOf(0, 2, 4, 5, 7, 9, 11, 12)
        val scale = if (spec.musicalKey.contains("major", ignoreCase = true)) majorScale else minorScale

        val stepSamples = (secPerStep * sr).toInt().coerceAtLeast(1)

        for (step in 0 until totalSteps) {
            val stepInBar = step % 16
            val bar = step / 16
            val startIdx = step * stepSamples
            val endIdx = minOf(frameCount, startIdx + (sr * 0.55).toInt())

            // 1. DRUMS STEM
            val hasKick = when (spec.patternStyle) {
                PatternStyle.DRUM_AND_BASS -> stepInBar == 0 || stepInBar == 10
                PatternStyle.TRAP_808 -> stepInBar == 0 || stepInBar == 6 || stepInBar == 10
                else -> stepInBar % 4 == 0
            }
            val hasSnare = when (spec.patternStyle) {
                PatternStyle.DRUM_AND_BASS -> stepInBar == 4 || stepInBar == 12
                PatternStyle.TRAP_808 -> stepInBar == 8
                else -> stepInBar == 4 || stepInBar == 12
            }
            val hasHat = when (spec.patternStyle) {
                PatternStyle.TECHNO_DRIVE -> stepInBar % 2 == 1
                PatternStyle.TRAP_808 -> true
                else -> stepInBar % 2 == 0 || stepInBar % 4 == 2
            }

            if (hasKick) {
                val kickEnd = minOf(frameCount, startIdx + (sr * 0.28).toInt())
                for (i in startIdx until kickEnd) {
                    val t = (i - startIdx).toDouble() / sr
                    val freq = 48.0 + 115.0 * exp(-t * 32.0)
                    drums[i] += (sin(2 * PI * freq * t) * exp(-t * 9.5) * 0.58).toFloat()
                }
            }
            if (hasSnare && bar >= 1) {
                val snEnd = minOf(frameCount, startIdx + (sr * 0.18).toInt())
                for (i in startIdx until snEnd) {
                    val t = (i - startIdx).toDouble() / sr
                    val noise = ((sin((i * 12.9898) + 78.233) * 43758.5453) % 1.0)
                    val tone = sin(2 * PI * 195.0 * t) * exp(-t * 24.0)
                    drums[i] += ((noise * 0.32 + tone * 0.24) * exp(-t * 14.0)).toFloat()
                }
            }
            if (hasHat) {
                val hatEnd = minOf(frameCount, startIdx + (sr * 0.065).toInt())
                for (i in startIdx until hatEnd) {
                    val t = (i - startIdx).toDouble() / sr
                    val noise = ((sin((i * 91.345) + 17.13) * 19384.5) % 1.0)
                    val amp = if (stepInBar % 4 == 2) 0.20 else 0.11
                    drums[i] += (noise * exp(-t * 38.0) * amp).toFloat()
                }
            }

            // 2. BASS STEM
            val bassActive = when (spec.patternStyle) {
                PatternStyle.TECHNO_DRIVE -> stepInBar % 4 == 2 || stepInBar % 4 == 3
                PatternStyle.DEEP_HOUSE -> stepInBar == 0 || stepInBar == 3 || stepInBar == 6 || stepInBar == 10
                PatternStyle.DRUM_AND_BASS -> stepInBar == 0 || stepInBar == 6 || stepInBar == 10
                PatternStyle.TRAP_808 -> stepInBar == 0 || stepInBar == 10
                else -> stepInBar % 4 == 0 || stepInBar == 11
            }
            if (bassActive) {
                val chordDegree = when (bar % 4) {
                    0 -> 0
                    1 -> 3
                    2 -> 4
                    else -> 2
                }
                val bassHz = midiToHz(spec.rootMidi + scale[chordDegree])
                val bassEnd = minOf(frameCount, startIdx + (stepSamples * 1.4).toInt())
                for (i in startIdx until bassEnd) {
                    val t = (i - startIdx).toDouble() / sr
                    val sub = sin(2 * PI * bassHz * t)
                    val grit = sin(2 * PI * bassHz * 2.0 * t) * 0.28
                    bass[i] += (tanh((sub + grit) * 1.3) * exp(-t * 5.2) * 0.42).toFloat()
                }
            }

            // 3. HARMONICS / CHORD STABS STEM
            if (stepInBar == 0 || stepInBar == 6 || stepInBar == 12) {
                val chordRoot = spec.rootMidi + 12 + scale[(bar % 4) * 2 % scale.size]
                val notes = intArrayOf(chordRoot, chordRoot + scale[2], chordRoot + scale[4])
                val chordEnd = minOf(frameCount, startIdx + (sr * 0.42).toInt())
                for (i in startIdx until chordEnd) {
                    val t = (i - startIdx).toDouble() / sr
                    var sum = 0.0
                    for (n in notes) {
                        val hz = midiToHz(n)
                        sum += sin(2 * PI * hz * t) + 0.35 * sin(2 * PI * hz * 2.0 * t)
                    }
                    harmonics[i] += (sum * 0.12 * exp(-t * 4.5)).toFloat()
                }
            }

            // 4. VOCAL / LEAD SYNTH HOOK STEM (enters on bar 2+)
            if (bar >= 2 && (stepInBar == 0 || stepInBar == 3 || stepInBar == 8 || stepInBar == 11 || stepInBar == 14)) {
                val degree = (step + bar) % scale.size
                val leadHz = midiToHz(spec.rootMidi + 24 + scale[degree])
                val leadEnd = minOf(frameCount, startIdx + (sr * 0.24).toInt())
                for (i in startIdx until leadEnd) {
                    val t = (i - startIdx).toDouble() / sr
                    val formant1 = sin(2 * PI * leadHz * t)
                    val formant2 = sin(2 * PI * (leadHz * 1.5) * t) * 0.45
                    val vibrato = sin(2 * PI * 5.5 * t) * 0.015
                    vocals[i] += ((formant1 + formant2) * (1.0 + vibrato) * exp(-t * 7.5) * 0.25).toFloat()
                }
            }
        }

        // Normalize gently
        for (i in 0 until frameCount) {
            drums[i] = drums[i].coerceIn(-0.95f, 0.95f)
            bass[i] = bass[i].coerceIn(-0.95f, 0.95f)
            harmonics[i] = harmonics[i].coerceIn(-0.95f, 0.95f)
            vocals[i] = vocals[i].coerceIn(-0.95f, 0.95f)
        }

        return MultiStemAudio(
            sampleRate = sr,
            frameCount = frameCount,
            vocals = vocals,
            drums = drums,
            bass = bass,
            harmonics = harmonics
        )
    }
}
