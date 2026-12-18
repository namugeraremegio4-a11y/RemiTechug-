package com.example.ui.screens

import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.TrackSourceType
import com.example.data.model.VjPreset
import com.example.ui.components.HardwarePillButton
import com.example.ui.components.HorizontalCrossfader
import com.example.ui.theme.Deck1Cyan
import com.example.ui.theme.Deck2Coral
import com.example.ui.theme.Deck3Violet
import com.example.ui.theme.Deck4Lime
import com.example.ui.theme.HardwareBezel
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LoopGold
import com.example.ui.theme.ObsidianDeck
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SyncActiveGreen
import com.example.ui.theme.deckAccentColor
import com.example.ui.viewmodel.ConsoleUiState
import com.example.ui.viewmodel.DeckBank
import com.example.ui.viewmodel.DeckUiState
import com.example.video.VideoDeckSyncManager
import com.example.video.VideoFxMode
import com.example.video.VideoTransitionMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VideoStageScreen(
    uiState: ConsoleUiState,
    videoManager: VideoDeckSyncManager,
    onVideoCrossfaderChange: (Float) -> Unit,
    onToggleLinkAudio: () -> Unit,
    onSelectTransition: (VideoTransitionMode) -> Unit,
    onSelectVideoFx: (isLeft: Boolean, VideoFxMode) -> Unit,
    onOverlayChange: (show: Boolean, text: String?) -> Unit,
    onTogglePlay: (Int) -> Unit,
    onSync: (Int) -> Unit,
    onImportVideo: (Int) -> Unit
) {
    val leftDeckIdx = if (uiState.activeBank == DeckBank.AB) 0 else 2
    val rightDeckIdx = leftDeckIdx + 1
    val leftDeck = uiState.decks[leftDeckIdx]
    val rightDeck = uiState.decks[rightDeckIdx]
    val stage = uiState.videoStage
    val leftColor = deckAccentColor(leftDeckIdx)
    val rightColor = deckAccentColor(rightDeckIdx)
    val xf = stage.videoCrossfader.coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Master Live Video Output Stage (16:9)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianVoid)
                .border(1.5.dp, HardwareBezel, RoundedCornerShape(12.dp))
                .clipToBounds()
        ) {
            val leftAlpha: Float
            val rightAlpha: Float
            val rightScale: Float
            val rightOffsetFrac: Float

            when (stage.transitionMode) {
                VideoTransitionMode.CROSSFADE -> {
                    leftAlpha = 1f - xf
                    rightAlpha = xf
                    rightScale = 1f
                    rightOffsetFrac = 0f
                }
                VideoTransitionMode.WIPE_HORIZONTAL -> {
                    leftAlpha = 1f
                    rightAlpha = 1f
                    rightScale = 1f
                    rightOffsetFrac = 1f - xf
                }
                VideoTransitionMode.LUMA_KEY -> {
                    leftAlpha = (1f - xf * 0.7f).coerceIn(0f, 1f)
                    rightAlpha = (xf * 1.15f).coerceIn(0f, 1f)
                    rightScale = 1f
                    rightOffsetFrac = 0f
                }
                VideoTransitionMode.SPLIT_SCREEN -> {
                    leftAlpha = 1f
                    rightAlpha = 1f
                    rightScale = 1f
                    rightOffsetFrac = 0.5f
                }
                VideoTransitionMode.ZOOM_PULSE -> {
                    leftAlpha = 1f - xf
                    rightAlpha = xf
                    rightScale = 0.75f + 0.25f * xf
                    rightOffsetFrac = 0f
                }
                VideoTransitionMode.STROBE_CUT -> {
                    val strobeFlip = ((uiState.masterBeatPhase * 4f).toInt() % 2 == 0)
                    if (xf in 0.25f..0.75f) {
                        leftAlpha = if (strobeFlip) 1f else 0f
                        rightAlpha = if (strobeFlip) 0f else 1f
                    } else {
                        leftAlpha = if (xf < 0.5f) 1f else 0f
                        rightAlpha = if (xf >= 0.5f) 1f else 0f
                    }
                    rightScale = 1f
                    rightOffsetFrac = 0f
                }
            }

            // Left Video Layer
            DeckVideoLayer(
                deck = leftDeck,
                videoManager = videoManager,
                fxMode = stage.videoFxLeft,
                accentColor = leftColor,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(leftAlpha)
            )

            // Right Video Layer with Transition Transform
            DeckVideoLayer(
                deck = rightDeck,
                videoManager = videoManager,
                fxMode = stage.videoFxRight,
                accentColor = rightColor,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = rightAlpha
                        scaleX = rightScale
                        scaleY = rightScale
                        translationX = size.width * rightOffsetFrac
                    }
            )

            // Overlay Text Watermark
            if (stage.showOverlayTitle && stage.overlayText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianVoid.copy(alpha = 0.72f))
                        .border(1.dp, Deck1Cyan.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stage.overlayText,
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary
                    )
                }
            }

            // Live Channel Indicator
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(ObsidianVoid.copy(alpha = 0.75f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "VJ OUT • ${stage.transitionMode.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = SyncActiveGreen
                )
            }
        }

        // Video Crossfader + Link Toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianDeck)
                .border(1.dp, HardwareBezel, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "VIDEO CROSSFADER",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (stage.linkToAudioCrossfader) Deck1Cyan.copy(alpha = 0.2f) else ObsidianPanel)
                        .border(
                            1.dp,
                            if (stage.linkToAudioCrossfader) Deck1Cyan else HardwareBezel,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable(onClick = onToggleLinkAudio)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (stage.linkToAudioCrossfader) Icons.Default.Link else Icons.Default.LinkOff,
                        contentDescription = "Link Video Crossfader to Audio",
                        tint = if (stage.linkToAudioCrossfader) Deck1Cyan else InkMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "LINK AUDIO XF",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (stage.linkToAudioCrossfader) Deck1Cyan else InkMuted
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("D${leftDeckIdx + 1}", style = MaterialTheme.typography.labelSmall, color = leftColor)
                HorizontalCrossfader(
                    value = xf,
                    leftColor = leftColor,
                    rightColor = rightColor,
                    onValueChange = onVideoCrossfaderChange,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .testTag("video_crossfader")
                )
                Text("D${rightDeckIdx + 1}", style = MaterialTheme.typography.labelSmall, color = rightColor)
            }

            // Transition Modes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VideoTransitionMode.entries.forEach { mode ->
                    HardwarePillButton(
                        text = mode.label.uppercase(),
                        active = stage.transitionMode == mode,
                        accentColor = Deck2Coral,
                        onClick = { onSelectTransition(mode) }
                    )
                }
            }
        }

        // Dual Deck Video Transport & FX Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VideoDeckControlCard(
                deck = leftDeck,
                accent = leftColor,
                selectedFx = stage.videoFxLeft,
                onSelectFx = { onSelectVideoFx(true, it) },
                onTogglePlay = { onTogglePlay(leftDeckIdx) },
                onSync = { onSync(leftDeckIdx) },
                onImportVideo = { onImportVideo(leftDeckIdx) },
                modifier = Modifier.weight(1f)
            )
            VideoDeckControlCard(
                deck = rightDeck,
                accent = rightColor,
                selectedFx = stage.videoFxRight,
                onSelectFx = { onSelectVideoFx(false, it) },
                onTogglePlay = { onTogglePlay(rightDeckIdx) },
                onSync = { onSync(rightDeckIdx) },
                onImportVideo = { onImportVideo(rightDeckIdx) },
                modifier = Modifier.weight(1f)
            )
        }

        // Custom Overlay Text
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianDeck)
                .border(1.dp, HardwareBezel, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = stage.overlayText,
                onValueChange = { onOverlayChange(stage.showOverlayTitle, it) },
                label = { Text("Stage Overlay Text") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Deck1Cyan,
                    unfocusedBorderColor = HardwareBezel,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            HardwarePillButton(
                text = if (stage.showOverlayTitle) "ON" else "OFF",
                active = stage.showOverlayTitle,
                accentColor = SyncActiveGreen,
                onClick = { onOverlayChange(!stage.showOverlayTitle, stage.overlayText) }
            )
        }
    }
}

@Composable
private fun VideoDeckControlCard(
    deck: DeckUiState,
    accent: Color,
    selectedFx: VideoFxMode,
    onSelectFx: (VideoFxMode) -> Unit,
    onTogglePlay: () -> Unit,
    onSync: () -> Unit,
    onImportVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianDeck)
            .border(1.dp, HardwareBezel, RoundedCornerShape(10.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "D${deck.deckIndex + 1} VIDEO",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            HardwarePillButton(
                text = "+ MP4",
                active = deck.track?.resolvedSourceType() == TrackSourceType.LOCAL_VIDEO,
                accentColor = accent,
                onClick = onImportVideo
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (deck.isPlaying) SyncActiveGreen.copy(alpha = 0.22f) else ObsidianPanel)
                    .border(1.dp, if (deck.isPlaying) SyncActiveGreen else HardwareBezel, RoundedCornerShape(6.dp))
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (deck.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play Video Deck",
                    tint = if (deck.isPlaying) SyncActiveGreen else InkPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            HardwarePillButton(
                text = "SYNC",
                active = deck.syncEnabled,
                accentColor = accent,
                onClick = onSync,
                modifier = Modifier.height(34.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            VideoFxMode.entries.forEach { fx ->
                HardwarePillButton(
                    text = fx.label,
                    active = selectedFx == fx && fx != VideoFxMode.NONE,
                    accentColor = accent,
                    onClick = { onSelectFx(fx) }
                )
            }
        }
    }
}

@Composable
private fun DeckVideoLayer(
    deck: DeckUiState,
    videoManager: VideoDeckSyncManager,
    fxMode: VideoFxMode,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isRealVideo = deck.track?.resolvedSourceType() == TrackSourceType.LOCAL_VIDEO && !deck.track.mediaUri.isNullOrBlank()
    Box(modifier = modifier) {
        if (isRealVideo) {
            val player = videoManager.getOrCreatePlayer(deck.deckIndex)
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        player.setVideoTextureView(this)
                    }
                },
                update = { textureView ->
                    player.setVideoTextureView(textureView)
                },
                modifier = Modifier.fillMaxSize()
            )
            DisposableEffect(deck.deckIndex) {
                onDispose {
                    player.clearVideoSurface()
                }
            }
        } else {
            // Procedural BPM-synced VJ Loop Visual
            val preset = deck.track?.resolvedVjPreset() ?: VjPreset.CYBER_TUNNEL
            val phase = deck.beatPhase
            val timeSec = deck.positionMs / 1000f
            val vu = deck.vuLevel

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawVjPreset(preset, timeSec, phase, vu, accentColor)
            }
        }

        // Video FX Shader/Canvas Overlay
        if (fxMode != VideoFxMode.NONE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawVideoFxOverlay(fxMode, deck.beatPhase, deck.vuLevel, accentColor)
            }
        }
    }
}

private fun DrawScope.drawVjPreset(
    preset: VjPreset,
    timeSec: Float,
    beatPhase: Float,
    vu: Float,
    accent: Color
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val pulse = (1f - beatPhase).coerceIn(0f, 1f)

    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.25f + pulse * 0.25f), ObsidianVoid),
            center = Offset(cx, cy),
            radius = w * 0.75f
        )
    )

    when (preset) {
        VjPreset.CYBER_TUNNEL -> {
            for (i in 0..8) {
                val progress = ((i / 9f + timeSec * 0.4f) % 1f)
                val r = progress * (w * 0.55f)
                drawCircle(
                    color = accent.copy(alpha = (1f - progress) * (0.4f + pulse * 0.5f)),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        VjPreset.NEON_PULSE_GRID -> {
            val cols = 10
            val rows = 6
            for (c in 0..cols) {
                val x = (c.toFloat() / cols) * w
                drawLine(accent.copy(alpha = 0.25f + pulse * 0.35f), Offset(x, 0f), Offset(x, h), 1.dp.toPx())
            }
            for (r in 0..rows) {
                val y = ((r.toFloat() / rows + timeSec * 0.2f) % 1f) * h
                drawLine(Deck3Violet.copy(alpha = 0.3f + pulse * 0.4f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
            }
        }
        VjPreset.LIQUID_PRISM -> {
            rotate(degrees = timeSec * 28f, pivot = Offset(cx, cy)) {
                for (k in 0..5) {
                    val ang = k * (PI / 3.0)
                    val px = cx + cos(ang).toFloat() * (w * 0.18f * (0.8f + pulse * 0.5f))
                    val py = cy + sin(ang).toFloat() * (h * 0.22f * (0.8f + pulse * 0.5f))
                    drawCircle(
                        color = if (k % 2 == 0) accent.copy(alpha = 0.38f) else Deck2Coral.copy(alpha = 0.35f),
                        radius = (34.dp.toPx() + vu * 30.dp.toPx()),
                        center = Offset(px, py)
                    )
                }
            }
        }
        VjPreset.LASER_MATRIX -> {
            for (i in -3..3) {
                val targetX = cx + i * (w * 0.14f) + sin(timeSec * 3f + i) * 40f
                drawLine(
                    color = if (i % 2 == 0) accent else Deck4Lime,
                    start = Offset(cx, 0f),
                    end = Offset(targetX, h),
                    strokeWidth = (1.5.dp.toPx() + pulse * 2.dp.toPx())
                )
            }
        }
        VjPreset.VINYL_STROBE -> {
            val bars = 24
            for (i in 0 until bars) {
                val ang = i * (360f / bars) + timeSec * 45f
                rotate(ang, Offset(cx, cy)) {
                    drawRect(
                        color = if (i % 2 == 0) accent.copy(alpha = 0.2f + pulse * 0.5f) else Color.Transparent,
                        topLeft = Offset(cx, cy),
                        size = Size(w * 0.6f, 6.dp.toPx())
                    )
                }
            }
        }
        VjPreset.WAVE_HORIZON -> {
            val steps = 40
            for (i in 0 until steps) {
                val x = (i.toFloat() / steps) * w
                val amp = sin(i * 0.35f + timeSec * 4f) * (24.dp.toPx() + pulse * 36.dp.toPx())
                drawCircle(
                    color = accent.copy(alpha = 0.7f),
                    radius = 3.dp.toPx(),
                    center = Offset(x, cy + amp)
                )
            }
        }
    }
}

private fun DrawScope.drawVideoFxOverlay(
    fx: VideoFxMode,
    beatPhase: Float,
    vu: Float,
    accent: Color
) {
    val w = size.width
    val h = size.height
    when (fx) {
        VideoFxMode.RGB_SPLIT -> {
            drawRect(Color.Red.copy(alpha = 0.14f), topLeft = Offset(-6f, 0f), size = size)
            drawRect(Color.Cyan.copy(alpha = 0.14f), topLeft = Offset(6f, 0f), size = size)
        }
        VideoFxMode.KALEIDOSCOPE -> {
            for (i in 0..5) {
                rotate(i * 60f, Offset(w / 2f, h / 2f)) {
                    drawLine(accent.copy(alpha = 0.45f), Offset(w / 2f, h / 2f), Offset(w, 0f), 1.5.dp.toPx())
                }
            }
        }
        VideoFxMode.MIRROR -> {
            drawLine(InkPrimary.copy(alpha = 0.5f), Offset(w / 2f, 0f), Offset(w / 2f, h), 1.5.dp.toPx())
        }
        VideoFxMode.GLITCH -> {
            if (beatPhase < 0.3f) {
                val barY = h * (beatPhase * 2.8f).coerceIn(0f, 0.9f)
                drawRect(accent.copy(alpha = 0.38f), Offset(0f, barY), Size(w, 10.dp.toPx()))
            }
        }
        VideoFxMode.PIXELATE -> {
            val step = 18.dp.toPx()
            var x = 0f
            while (x < w) {
                drawLine(ObsidianVoid.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, h), 1.dp.toPx())
                x += step
            }
        }
        VideoFxMode.BLOOM -> {
            drawRect(accent.copy(alpha = (0.12f + vu * 0.25f).coerceIn(0f, 0.4f)))
        }
        VideoFxMode.NONE -> Unit
    }
}
