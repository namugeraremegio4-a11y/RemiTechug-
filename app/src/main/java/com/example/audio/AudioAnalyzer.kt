package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-quality on-device DSP audio analyzer:
 * - Decodes local audio/video tracks via MediaExtractor + MediaCodec into mono PCM floats
 * - Estimates BPM using spectral/energy onset flux + comb-filter autocorrelation
 * - Finds downbeat phase offset for beatgrid alignment
 * - Computes 12-bin chromagram + Krumhansl-Schmuckler key profiles -> Musical Key & Camelot Code
 * - Extracts 3-band spectral waveform (Bass / Mid / High) for RGB DJ waveforms
 * - Computes integrated RMS / LUFS gain trim for Auto-Gain
 */
object AudioAnalyzer {

    data class AnalysisResult(
        val durationMs: Long,
        val bpm: Double,
        val musicalKey: String,
        val camelotCode: String,
        val beatGridOffsetMs: Long,
        val autoGainDb: Double,
        val waveformBands: String,
        val pcmMono: FloatArray,
        val sampleRate: Int
    )

    data class WaveformFrame(
        val low: Float,
        val mid: Float,
        val high: Float
    )

    private val CAMELOT_MAJOR = arrayOf(
        "C major" to "8B", "Db major" to "3B", "D major" to "10B", "Eb major" to "5B",
        "E major" to "12B", "F major" to "7B", "F# major" to "2B", "G major" to "9B",
        "Ab major" to "4B", "A major" to "11B", "Bb major" to "6B", "B major" to "1B"
    )

    private val CAMELOT_MINOR = arrayOf(
        "C minor" to "5A", "C# minor" to "12A", "D minor" to "7A", "Eb minor" to "2A",
        "E minor" to "9A", "F minor" to "4A", "F# minor" to "11A", "G minor" to "6A",
        "G# minor" to "1A", "A minor" to "8A", "Bb minor" to "3A", "B minor" to "10A"
    )

    private val KRUMHANSL_MAJOR = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
    private val KRUMHANSL_MINOR = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)

    fun isHarmonicMatch(camelotA: String, camelotB: String): Boolean {
        if (camelotA.length < 2 || camelotB.length < 2) return false
        val numA = camelotA.dropLast(1).toIntOrNull() ?: return false
        val modeA = camelotA.last()
        val numB = camelotB.dropLast(1).toIntOrNull() ?: return false
        val modeB = camelotB.last()
        if (numA == numB && modeA == modeB) return true // Identical
        if (numA == numB && modeA != modeB) return true // Relative Major/Minor
        val diff = ((numA - numB + 12) % 12)
        return modeA == modeB && (diff == 1 || diff == 11) // +/- 1 hour on Camelot wheel
    }

    suspend fun analyzeLocalUri(context: Context, uri: Uri): AnalysisResult = withContext(Dispatchers.Default) {
        val decoded = decodeUriToMonoPcm(context, uri)
        analyzePcm(decoded.first, decoded.second)
    }

    fun analyzePcm(pcm: FloatArray, sampleRate: Int): AnalysisResult {
        val safeRate = sampleRate.coerceAtLeast(8000)
        val durationMs = ((pcm.size.toDouble() / safeRate) * 1000.0).toLong().coerceAtLeast(1000L)

        // 1. LUFS / RMS Auto-Gain
        var sumSq = 0.0
        for (s in pcm) sumSq += s * s
        val rms = sqrt(sumSq / pcm.size.coerceAtLeast(1))
        val rmsDb = if (rms > 1e-6) 20.0 * log10(rms) else -36.0
        val autoGainDb = (-14.0 - rmsDb).coerceIn(-12.0, 12.0)

        // 2. BPM + Downbeat via spectral-weighted onset envelope
        val (bpm, offsetMs) = estimateBpmAndOffset(pcm, safeRate)

        // 3. Key Detection via 12-bin chromagram
        val (musicalKey, camelot) = estimateKey(pcm, safeRate)

        // 4. 3-Band Spectral Waveform encoding
        val waveform = encodeThreeBandWaveform(pcm, safeRate)

        return AnalysisResult(
            durationMs = durationMs,
            bpm = bpm,
            musicalKey = musicalKey,
            camelotCode = camelot,
            beatGridOffsetMs = offsetMs,
            autoGainDb = autoGainDb,
            waveformBands = waveform,
            pcmMono = pcm,
            sampleRate = safeRate
        )
    }

    fun encodeThreeBandWaveform(pcm: FloatArray, sampleRate: Int, bins: Int = 240): String {
        if (pcm.isEmpty()) return ""
        val samplesPerBin = (pcm.size / bins).coerceAtLeast(1)
        val sb = StringBuilder(bins * 6)
        // Simple 2-pole crossover separation per bin for fast, crisp RGB waveform bands
        var lpState = 0f
        var hpPrevIn = 0f
        var hpPrevOut = 0f
        val lpAlpha = (2f * PI.toFloat() * 250f / sampleRate).coerceIn(0.01f, 0.5f)
        val hpAlpha = 0.86f

        for (b in 0 until bins) {
            val start = b * samplesPerBin
            val end = minOf(pcm.size, start + samplesPerBin)
            var peakLow = 0f
            var peakMid = 0f
            var peakHigh = 0f
            for (i in start until end) {
                val x = pcm[i]
                lpState += lpAlpha * (x - lpState)
                val high = hpAlpha * (hpPrevOut + x - hpPrevIn)
                hpPrevIn = x
                hpPrevOut = high
                val mid = x - lpState - high
                peakLow = max(peakLow, abs(lpState))
                peakMid = max(peakMid, abs(mid))
                peakHigh = max(peakHigh, abs(high))
            }
            val lHex = (peakLow.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
            val mHex = (peakMid.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
            val hHex = (peakHigh.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
            sb.append(lHex.toString(16).padStart(2, '0'))
            sb.append(mHex.toString(16).padStart(2, '0'))
            sb.append(hHex.toString(16).padStart(2, '0'))
        }
        return sb.toString()
    }

    fun decodeWaveformFrames(encoded: String): List<WaveformFrame> {
        if (encoded.length < 6) return emptyList()
        val count = encoded.length / 6
        val list = ArrayList<WaveformFrame>(count)
        for (i in 0 until count) {
            val idx = i * 6
            val l = encoded.substring(idx, idx + 2).toIntOrNull(16) ?: 0
            val m = encoded.substring(idx + 2, idx + 4).toIntOrNull(16) ?: 0
            val h = encoded.substring(idx + 4, idx + 6).toIntOrNull(16) ?: 0
            list.add(WaveformFrame(l / 255f, m / 255f, h / 255f))
        }
        return list
    }

    private fun estimateBpmAndOffset(pcm: FloatArray, sampleRate: Int): Pair<Double, Long> {
        // Compute ~100 Hz onset energy envelope over first 45 seconds
        val maxSamples = minOf(pcm.size, sampleRate * 45)
        val hop = (sampleRate / 100).coerceAtLeast(1)
        val envLen = maxSamples / hop
        if (envLen < 120) return 124.0 to 0L

        val energy = FloatArray(envLen)
        var lp = 0f
        val alpha = 0.08f
        for (frame in 0 until envLen) {
            val s0 = frame * hop
            var sum = 0f
            for (k in 0 until hop) {
                val x = pcm[s0 + k]
                lp += alpha * (x - lp)
                // Weight low-end punch + transient energy
                val weighted = abs(lp) * 1.6f + abs(x - lp) * 0.5f
                sum += weighted
            }
            energy[frame] = sum / hop
        }

        // Half-wave rectified onset flux
        val onset = FloatArray(envLen)
        for (i in 1 until envLen) {
            onset[i] = max(0f, energy[i] - energy[i - 1])
        }

        // Autocorrelation across 70..180 BPM
        val envRate = sampleRate.toDouble() / hop
        var bestBpm = 124.0
        var bestScore = -1.0
        var bpmCandidate = 72.0
        while (bpmCandidate <= 178.0) {
            val lag = (envRate * 60.0 / bpmCandidate).roundToInt()
            if (lag in 15 until envLen / 2) {
                var corr = 0.0
                for (i in 0 until envLen - lag) {
                    corr += onset[i] * onset[i + lag]
                }
                // Slight prior towards DJ tempo range 115..138 BPM
                val prior = if (bpmCandidate in 115.0..138.0) 1.12 else 1.0
                val weightedScore = corr * prior
                if (weightedScore > bestScore) {
                    bestScore = weightedScore
                    bestBpm = bpmCandidate
                }
            }
            bpmCandidate += 0.5
        }

        // Fold extreme half/double times into practical DJ range 85..175 BPM
        while (bestBpm < 85.0) bestBpm *= 2.0
        while (bestBpm > 175.0) bestBpm /= 2.0

        // Find strongest beatgrid phase offset within 1 beat period
        val beatSamples = (envRate * 60.0 / bestBpm).roundToInt().coerceAtLeast(1)
        var bestPhase = 0
        var bestPhaseEnergy = -1f
        for (p in 0 until minOf(beatSamples, envLen)) {
            var e = 0f
            var idx = p
            while (idx < envLen) {
                e += onset[idx]
                idx += beatSamples
            }
            if (e > bestPhaseEnergy) {
                bestPhaseEnergy = e
                bestPhase = p
            }
        }
        val offsetMs = ((bestPhase * hop).toDouble() / sampleRate * 1000.0).toLong().coerceIn(0L, 4000L)
        return ((bestBpm * 10.0).roundToInt() / 10.0) to offsetMs
    }

    private fun estimateKey(pcm: FloatArray, sampleRate: Int): Pair<String, String> {
        val chroma = DoubleArray(12)
        val analyzeLen = minOf(pcm.size, sampleRate * 20)
        if (analyzeLen < 2048) return "A minor" to "8A"

        // Goertzel energy across octaves 3..5 (C3..B5) for 12 pitch classes
        val windowSize = 2048
        val step = 4096
        var pos = 0
        while (pos + windowSize < analyzeLen) {
            for (pc in 0 until 12) {
                for (octave in 3..4) {
                    val midi = 12 * (octave + 1) + pc
                    val freq = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
                    val k = (0.5 + windowSize * freq / sampleRate).toInt()
                    val omega = 2.0 * PI * k / windowSize
                    val coeff = 2.0 * cos(omega)
                    var q1 = 0.0
                    var q2 = 0.0
                    for (n in 0 until windowSize) {
                        val q0 = coeff * q1 - q2 + pcm[pos + n]
                        q2 = q1
                        q1 = q0
                    }
                    val magSq = q1 * q1 + q2 * q2 - q1 * q2 * coeff
                    chroma[pc] += max(0.0, magSq)
                }
            }
            pos += step
        }

        // Correlate against Krumhansl profiles
        var bestScore = Double.NEGATIVE_INFINITY
        var bestKey = CAMELOT_MINOR[9] // A minor default
        for (shift in 0 until 12) {
            var majScore = 0.0
            var minScore = 0.0
            for (i in 0 until 12) {
                val c = chroma[(i + shift) % 12]
                majScore += c * KRUMHANSL_MAJOR[i]
                minScore += c * KRUMHANSL_MINOR[i]
            }
            if (majScore > bestScore) {
                bestScore = majScore
                bestKey = CAMELOT_MAJOR[shift]
            }
            if (minScore > bestScore) {
                bestScore = minScore
                bestKey = CAMELOT_MINOR[shift]
            }
        }
        return bestKey
    }

    private fun decodeUriToMonoPcm(context: Context, uri: Uri): Pair<FloatArray, Int> {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex == -1 || format == null) {
                return FloatArray(StarterTrackGenerator.SAMPLE_RATE * 10) to StarterTrackGenerator.SAMPLE_RATE
            }
            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return FloatArray(44100) to 44100
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            val maxDecodeFrames = sampleRate * 180 // Cap at 3 mins in memory for safe mobile RAM footprint
            val outSamples = ArrayList<Float>(minOf(maxDecodeFrames, sampleRate * 60))
            var sawInputEos = false
            var sawOutputEos = false

            while (!sawOutputEos && outSamples.size < maxDecodeFrames) {
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)
                        if (buf != null) {
                            val size = extractor.readSampleData(buf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 5000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val ch = channels.coerceAtLeast(1)
                        while (shortBuf.remaining() >= ch && outSamples.size < maxDecodeFrames) {
                            var monoSum = 0f
                            for (c in 0 until ch) {
                                monoSum += shortBuf.get() / 32768f
                            }
                            outSamples.add((monoSum / ch).coerceIn(-1f, 1f))
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEos = true
                    }
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val newFmt = codec.outputFormat
                    sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                }
            }
            codec.stop()
            codec.release()

            return if (outSamples.isEmpty()) {
                FloatArray(sampleRate * 5) to sampleRate
            } else {
                outSamples.toFloatArray() to sampleRate
            }
        } catch (_: Exception) {
            return FloatArray(StarterTrackGenerator.SAMPLE_RATE * 5) to StarterTrackGenerator.SAMPLE_RATE
        } finally {
            extractor.release()
        }
    }
}
