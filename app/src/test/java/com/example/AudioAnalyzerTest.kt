package com.example

import com.example.audio.AudioAnalyzer
import com.example.audio.StarterTrackGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class AudioAnalyzerTest {

    @Test
    fun camelotHarmonicMatching_coversExactAdjacentAndRelativeKeys() {
        assertTrue(AudioAnalyzer.isHarmonicMatch("8A", "8A"))
        assertTrue(AudioAnalyzer.isHarmonicMatch("8A", "9A"))
        assertTrue(AudioAnalyzer.isHarmonicMatch("8A", "7A"))
        assertTrue(AudioAnalyzer.isHarmonicMatch("8A", "8B"))
        assertTrue(AudioAnalyzer.isHarmonicMatch("12A", "1A"))
        assertFalse(AudioAnalyzer.isHarmonicMatch("8A", "10A"))
        assertFalse(AudioAnalyzer.isHarmonicMatch("8A", "9B"))
    }

    @Test
    fun waveformEncodingRoundtrip_preservesThreeSpectralBands() {
        val sr = 44100
        val pcm = FloatArray(sr * 2) { i ->
            val t = i.toDouble() / sr
            (0.6 * sin(2 * PI * 70.0 * t) + 0.3 * sin(2 * PI * 800.0 * t) + 0.2 * sin(2 * PI * 5000.0 * t)).toFloat()
        }
        val encoded = AudioAnalyzer.encodeThreeBandWaveform(pcm, sr, bins = 120)
        assertEquals(120 * 6, encoded.length)
        val decoded = AudioAnalyzer.decodeWaveformFrames(encoded)
        assertEquals(120, decoded.size)
        assertTrue(decoded.any { it.low > 0.2f })
        assertTrue(decoded.any { it.high > 0.05f })
    }

    @Test
    fun analyzePcm_estimatesBeatTempoAndKey() {
        val sr = 22050
        val targetBpm = 128.0
        val beatSamples = (sr * 60.0 / targetBpm).toInt()
        val totalSamples = sr * 12
        val pcm = FloatArray(totalSamples)
        for (i in 0 until totalSamples) {
            val posInBeat = i % beatSamples
            val tBeat = posInBeat.toDouble() / sr
            val kick = if (tBeat < 0.14) {
                val f = 55.0 + 110.0 * exp(-tBeat * 30.0)
                sin(2 * PI * f * tBeat) * exp(-tBeat * 12.0) * 0.9
            } else 0.0
            val pad = 0.12 * sin(2 * PI * 220.0 * (i.toDouble() / sr)) // A3
            pcm[i] = (kick + pad).toFloat().coerceIn(-1f, 1f)
        }
        val result = AudioAnalyzer.analyzePcm(pcm, sr)
        assertTrue("Expected BPM near 128, got ${result.bpm}", result.bpm in 125.0..131.0)
        assertTrue(result.waveformBands.isNotEmpty())
        assertTrue(result.camelotCode.isNotBlank())
    }

    @Test
    fun starterTracks_generateValidStemsAndPlaylists() {
        val (tracks, playlists) = StarterTrackGenerator.buildStarterTracksAndPlaylists { pcm, sr ->
            AudioAnalyzer.encodeThreeBandWaveform(pcm, sr)
        }
        assertEquals(6, tracks.size)
        assertEquals(2, playlists.size)
        assertTrue(tracks.all { it.waveformBands.length == 240 * 6 })
    }
}
