package com.example.video

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.abs

enum class VideoTransitionMode(val label: String) {
    CROSSFADE("Fade"),
    WIPE_HORIZONTAL("Wipe"),
    LUMA_KEY("Luma"),
    SPLIT_SCREEN("Split"),
    ZOOM_PULSE("Zoom"),
    STROBE_CUT("Strobe")
}

enum class VideoFxMode(val label: String) {
    NONE("Clean"),
    RGB_SPLIT("RGB Split"),
    KALEIDOSCOPE("Kaleido"),
    MIRROR("Mirror"),
    GLITCH("Glitch"),
    PIXELATE("Grid FX"),
    BLOOM("Bloom")
}

data class VideoStageState(
    val videoCrossfader: Float = 0.5f, // 0 = Left Deck (1/3), 1 = Right Deck (2/4)
    val linkToAudioCrossfader: Boolean = true,
    val transitionMode: VideoTransitionMode = VideoTransitionMode.CROSSFADE,
    val videoFxLeft: VideoFxMode = VideoFxMode.NONE,
    val videoFxRight: VideoFxMode = VideoFxMode.NONE,
    val showOverlayTitle: Boolean = true,
    val overlayText: String = "DECKFLOW LIVE VJ"
)

/**
 * Manages muted Media3 ExoPlayer instances for local MP4/MOV video tracks on decks,
 * synchronizing play/pause, rate, and seek timestamps with the master AudioDspEngine.
 */
class VideoDeckSyncManager(context: Context) {
    private val appContext = context.applicationContext
    private val players = arrayOfNulls<ExoPlayer>(4)
    private val boundUris = arrayOfNulls<String>(4)

    fun getOrCreatePlayer(deckIndex: Int): ExoPlayer {
        players[deckIndex]?.let { return it }
        val player = ExoPlayer.Builder(appContext).build().apply {
            volume = 0f // Audio comes exclusively through AudioDspEngine for DSP/EQ/Stem/Sync accuracy
            repeatMode = Player.REPEAT_MODE_ALL
        }
        players[deckIndex] = player
        return player
    }

    fun loadVideoUri(deckIndex: Int, uriString: String?) {
        if (deckIndex !in 0..3) return
        if (uriString.isNullOrBlank()) {
            boundUris[deckIndex] = null
            players[deckIndex]?.stop()
            players[deckIndex]?.clearMediaItems()
            return
        }
        if (boundUris[deckIndex] == uriString) return
        boundUris[deckIndex] = uriString
        val player = getOrCreatePlayer(deckIndex)
        player.setMediaItem(MediaItem.fromUri(Uri.parse(uriString)))
        player.prepare()
        player.playWhenReady = false
    }

    fun syncWithAudioDeck(deckIndex: Int, isPlaying: Boolean, positionMs: Long, speed: Float) {
        val player = players.getOrNull(deckIndex) ?: return
        if (boundUris[deckIndex] == null) return
        if (player.playWhenReady != isPlaying) {
            player.playWhenReady = isPlaying
        }
        val clampedSpeed = speed.coerceIn(0.5f, 2.0f)
        if (abs(player.playbackParameters.speed - clampedSpeed) > 0.02f) {
            player.playbackParameters = PlaybackParameters(clampedSpeed)
        }
        val drift = abs(player.currentPosition - positionMs)
        if (drift > 220L && player.duration > 0) {
            player.seekTo(positionMs.coerceIn(0L, player.duration))
        }
    }

    fun releaseAll() {
        for (i in players.indices) {
            players[i]?.release()
            players[i] = null
            boundUris[i] = null
        }
    }
}
