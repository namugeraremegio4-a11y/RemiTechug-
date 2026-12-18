package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.HardwareBezel
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.LoopGold
import com.example.ui.theme.ObsidianDeck
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.WaveBassRed
import com.example.ui.theme.WaveHighCyan
import com.example.ui.theme.WaveMidAmber
import com.example.ui.theme.deckAccentColor
import com.example.ui.viewmodel.DeckUiState
import kotlin.math.abs

/**
 * Parallel stacked dual-deck RGB spectral waveforms with beatgrid lines, loop brackets,
 * hot cue markers, and touch-to-scrub overview bars.
 */
@Composable
fun ParallelWaveformStack(
    leftDeck: DeckUiState,
    rightDeck: DeckUiState,
    onSeek: (deckIndex: Int, positionMs: Long) -> Unit,
    onZoom: (deckIndex: Int, delta: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianVoid)
            .border(1.dp, HardwareBezel)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        StackedDeckWaveRow(
            deck = leftDeck,
            accentColor = deckAccentColor(leftDeck.deckIndex),
            onSeek = { onSeek(leftDeck.deckIndex, it) },
            onZoom = { onZoom(leftDeck.deckIndex, it) }
        )
        StackedDeckWaveRow(
            deck = rightDeck,
            accentColor = deckAccentColor(rightDeck.deckIndex),
            onSeek = { onSeek(rightDeck.deckIndex, it) },
            onZoom = { onZoom(rightDeck.deckIndex, it) }
        )
    }
}

@Composable
private fun StackedDeckWaveRow(
    deck: DeckUiState,
    accentColor: Color,
    onSeek: (Long) -> Unit,
    onZoom: (Float) -> Unit
) {
    val frames = deck.waveformFrames
    val duration = deck.durationMs.coerceAtLeast(1L)
    val progress = (deck.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    var widthPx by remember { mutableFloatStateOf(1f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianDeck)
            .border(1.dp, HardwareBezel, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        // Track micro header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = "D${deck.deckIndex + 1}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = deck.track?.title ?: "No Track Loaded",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${formatShortMs(deck.positionMs)} / ${formatShortMs(duration)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = InkMuted
                )
                Text(
                    text = "−",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = InkMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onZoom(-0.4f) }
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
                Text(
                    text = "+",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = InkMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onZoom(0.4f) }
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Zoomed scrolling spectral beatgrid waveform
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ObsidianVoid)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(duration, deck.waveformZoom) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (zoom != 1f) {
                            val delta = (zoom - 1f) * 2.0f
                            onZoom(delta)
                        } else if (pan.x != 0f) {
                            val visibleWindowMs = (duration / deck.waveformZoom).toLong().coerceAtLeast(2000L)
                            val deltaMs = -(pan.x / widthPx) * visibleWindowMs
                            onSeek((deck.positionMs + deltaMs.toLong()).coerceIn(0L, duration))
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val midY = h / 2f
                val playheadX = w * 0.28f

                // Window span in track fraction
                val windowFrac = (1f / deck.waveformZoom).coerceIn(0.15f, 1f)
                val startFrac = progress - windowFrac * 0.28f
                val endFrac = startFrac + windowFrac

                // Beatgrid bars
                val bpm = deck.track?.bpm ?: 126.0
                val beatMs = 60_000.0 / bpm.coerceAtLeast(40.0)
                val offsetMs = deck.track?.beatGridOffsetMs ?: 0L
                val startMs = (startFrac * duration).toLong()
                val endMs = (endFrac * duration).toLong()
                var beatIdx = ((startMs - offsetMs) / beatMs).toLong()
                while (true) {
                    val bMs = offsetMs + (beatIdx * beatMs).toLong()
                    if (bMs > endMs) break
                    val bFrac = bMs.toFloat() / duration
                    val bx = ((bFrac - startFrac) / windowFrac) * w
                    if (bx in 0f..w) {
                        val isDownbeat = abs(beatIdx % 4L) == 0L
                        drawLine(
                            color = if (isDownbeat) accentColor.copy(alpha = 0.45f) else HardwareBezel.copy(alpha = 0.65f),
                            start = Offset(bx, 0f),
                            end = Offset(bx, h),
                            strokeWidth = if (isDownbeat) 1.5.dp.toPx() else 0.8.dp.toPx()
                        )
                    }
                    beatIdx++
                    if (beatIdx > 2000) break
                }

                // Loop bracket region
                if (deck.loopActive && deck.loopEndMs > deck.loopStartMs) {
                    val lStartFrac = deck.loopStartMs.toFloat() / duration
                    val lEndFrac = deck.loopEndMs.toFloat() / duration
                    val x1 = ((lStartFrac - startFrac) / windowFrac) * w
                    val x2 = ((lEndFrac - startFrac) / windowFrac) * w
                    drawRect(
                        color = LoopGold.copy(alpha = 0.22f),
                        topLeft = Offset(x1.coerceIn(0f, w), 0f),
                        size = Size((x2 - x1).coerceAtLeast(2f), h)
                    )
                }

                // Spectral 3-band RGB bars
                if (frames.isNotEmpty()) {
                    val bars = 110
                    val barStep = w / bars
                    for (i in 0 until bars) {
                        val frac = startFrac + (i.toFloat() / bars) * windowFrac
                        if (frac < 0f || frac > 1f) continue
                        val fIdx = (frac * (frames.size - 1)).toInt().coerceIn(0, frames.size - 1)
                        val frame = frames[fIdx]
                        val x = i * barStep
                        val bassH = frame.low * midY * 0.95f
                        val midH = frame.mid * midY * 0.85f
                        val highH = frame.high * midY * 0.75f

                        drawLine(
                            color = WaveBassRed,
                            start = Offset(x, midY - bassH),
                            end = Offset(x, midY + bassH),
                            strokeWidth = (barStep * 0.78f).coerceAtLeast(1.5f)
                        )
                        drawLine(
                            color = WaveMidAmber.copy(alpha = 0.85f),
                            start = Offset(x, midY - midH),
                            end = Offset(x, midY + midH),
                            strokeWidth = (barStep * 0.55f).coerceAtLeast(1f)
                        )
                        drawLine(
                            color = WaveHighCyan.copy(alpha = 0.8f),
                            start = Offset(x, midY - highH),
                            end = Offset(x, midY + highH),
                            strokeWidth = (barStep * 0.35f).coerceAtLeast(0.8f)
                        )
                    }
                }

                // Hot cue flags
                deck.track?.hotCues?.forEach { cue ->
                    val cFrac = cue.positionMs.toFloat() / duration
                    val cx = ((cFrac - startFrac) / windowFrac) * w
                    if (cx in 0f..w) {
                        val cColor = parseCueColor(cue.colorHex, accentColor)
                        drawLine(
                            color = cColor,
                            start = Offset(cx, 0f),
                            end = Offset(cx, h),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }

                // Playhead needle
                drawLine(
                    color = InkPrimary,
                    start = Offset(playheadX, 0f),
                    end = Offset(playheadX, h),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Full-track clickable overview bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ObsidianVoid)
                .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(duration) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                        onSeek((frac * duration).toLong())
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (frames.isNotEmpty()) {
                    val step = w / frames.size
                    for (i in frames.indices step 2) {
                        val f = frames[i]
                        val amp = ((f.low + f.mid + f.high) / 2.2f).coerceIn(0.08f, 1f)
                        val x = i * step
                        val barH = amp * h
                        val played = (i.toFloat() / frames.size) <= progress
                        drawLine(
                            color = if (played) accentColor else accentColor.copy(alpha = 0.35f),
                            start = Offset(x, (h - barH) / 2f),
                            end = Offset(x, (h + barH) / 2f),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                }
                // Playhead needle
                val px = progress * w
                drawLine(
                    color = InkPrimary,
                    start = Offset(px, 0f),
                    end = Offset(px, h),
                    strokeWidth = 1.8.dp.toPx()
                )
            }
        }
    }
}

fun parseCueColor(hex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
