package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.AudioFxType
import com.example.ui.theme.HardwareBezel
import com.example.ui.theme.HardwareSubtle
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LoopGold
import com.example.ui.theme.MeterAmber
import com.example.ui.theme.ObsidianDeck
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SyncActiveGreen
import com.example.ui.theme.TelemetryStyle
import com.example.ui.theme.deckAccentColor
import com.example.ui.viewmodel.DeckUiState
import com.example.ui.viewmodel.PadMode
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TurntableDeckPanel(
    deck: DeckUiState,
    isMasterDeck: Boolean,
    onTogglePlay: () -> Unit,
    onCue: () -> Unit,
    onSync: () -> Unit,
    onSetMaster: () -> Unit,
    onToggleSlip: () -> Unit,
    onBrake: () -> Unit,
    onToggleKeyLock: () -> Unit,
    onScratch: (active: Boolean, velocity: Float) -> Unit,
    onPitchPercentChange: (Double) -> Unit,
    onCyclePitchRange: () -> Unit,
    onPitchBend: (Double) -> Unit,
    onLoadFromLibrary: () -> Unit,
    onSelectPadMode: (PadMode) -> Unit,
    onHotCueTap: (Int) -> Unit,
    onHotCueClear: (Int) -> Unit,
    onAutoLoop: (Double) -> Unit,
    onShiftLoop: (Double) -> Unit,
    onClearLoop: () -> Unit,
    onSaveLoop: () -> Unit,
    onBeatJump: (Double) -> Unit,
    onSetFx: (AudioFxType, Float?, Float?, Float?) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = deckAccentColor(deck.deckIndex)
    val track = deck.track

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianDeck)
            .border(1.dp, if (deck.isPlaying) accent.copy(alpha = 0.55f) else HardwareBezel, RoundedCornerShape(10.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Deck Header: Deck ID, BPM, Key, Master, Load
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(accent.copy(alpha = 0.2f))
                        .border(1.dp, accent, RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "D${deck.deckIndex + 1}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                }
                Spacer(modifier = Modifier.width(5.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: "Empty Deck",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = String.format(Locale.US, "%.1f", deck.effectiveBpm),
                            style = TelemetryStyle.copy(fontSize = 11.sp),
                            color = accent
                        )
                        Text(
                            text = track?.camelotCode ?: "--",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = LoopGold
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                HardwarePillButton(
                    text = "MST",
                    active = isMasterDeck,
                    accentColor = MeterAmber,
                    onClick = onSetMaster
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianPanel)
                        .border(1.dp, HardwareBezel, RoundedCornerShape(6.dp))
                        .clickable(onClick = onLoadFromLibrary)
                        .testTag("load_deck_${deck.deckIndex}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = "Load Track to Deck ${deck.deckIndex + 1}",
                        tint = InkSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // Platter + Pitch Tempo Rail
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Interactive Vinyl Platter
            VinylPlatter(
                deck = deck,
                accent = accent,
                onScratch = onScratch,
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
            )

            // Tempo Fader + KeyLock + Pitch Range
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.width(42.dp)
            ) {
                HardwarePillButton(
                    text = "KEY",
                    active = deck.keyLock,
                    accentColor = accent,
                    onClick = onToggleKeyLock,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = String.format(Locale.US, "%+.1f%%", deck.pitchPercent),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (kotlin.math.abs(deck.pitchPercent) > 0.1) accent else InkMuted
                )
                val range = deck.pitchRangePercent.toDouble()
                val faderNorm = (((deck.pitchPercent / range) + 1.0) / 2.0).toFloat().coerceIn(0f, 1f)
                VerticalHardwareFader(
                    value = faderNorm,
                    accentColor = accent,
                    inverted = true,
                    onValueChange = { norm ->
                        val pct = (norm * 2.0 - 1.0) * range
                        onPitchPercentChange(pct)
                    },
                    modifier = Modifier.height(74.dp)
                )
                HardwarePillButton(
                    text = "±${deck.pitchRangePercent}%",
                    active = false,
                    accentColor = accent,
                    onClick = onCyclePitchRange,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Secondary Deck Controls: SLIP, BRAKE, BEND-, BEND+
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            HardwarePillButton(
                text = "SLIP",
                active = deck.slipMode,
                accentColor = accent,
                onClick = onToggleSlip,
                modifier = Modifier.weight(1f)
            )
            HardwarePillButton(
                text = "BRK",
                active = false,
                accentColor = accent,
                onClick = onBrake,
                modifier = Modifier.weight(1f)
            )
            HardwarePillButton(
                text = "−",
                active = false,
                accentColor = accent,
                onClick = { onPitchBend(-0.025) },
                modifier = Modifier.weight(0.75f)
            )
            HardwarePillButton(
                text = "+",
                active = false,
                accentColor = accent,
                onClick = { onPitchBend(0.025) },
                modifier = Modifier.weight(0.75f)
            )
        }

        // Transport Row: PLAY/PAUSE, CUE, SYNC
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1.2f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (deck.isPlaying) SyncActiveGreen.copy(alpha = 0.24f) else ObsidianPanel)
                    .border(
                        1.5.dp,
                        if (deck.isPlaying) SyncActiveGreen else HardwareBezel,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable(onClick = onTogglePlay)
                    .testTag("play_deck_${deck.deckIndex}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (deck.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (deck.isPlaying) "Pause Deck ${deck.deckIndex + 1}" else "Play Deck ${deck.deckIndex + 1}",
                    tint = if (deck.isPlaying) SyncActiveGreen else InkPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianPanel)
                    .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onCue)
                    .testTag("cue_deck_${deck.deckIndex}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "CUE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (deck.syncEnabled) accent.copy(alpha = 0.22f) else ObsidianPanel)
                    .border(1.dp, if (deck.syncEnabled) accent else HardwareBezel, RoundedCornerShape(8.dp))
                    .clickable(onClick = onSync)
                    .testTag("sync_deck_${deck.deckIndex}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SYNC",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (deck.syncEnabled) accent else InkSecondary
                )
            }
        }

        // Dedicated Automatic Looping Module (1/4, 1/2, 1, 2, 4, 8 beats)
        AutoLoopBar(
            loopActive = deck.loopActive,
            loopBeats = deck.loopBeats,
            accentColor = accent,
            onToggleAutoLoop = onAutoLoop,
            deckIndex = deck.deckIndex,
            modifier = Modifier.fillMaxWidth()
        )

        // Performance Pads Mode Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            PadMode.entries.forEach { mode ->
                val sel = deck.padMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (sel) accent.copy(alpha = 0.2f) else ObsidianVoid)
                        .border(1.dp, if (sel) accent else HardwareBezel, RoundedCornerShape(5.dp))
                        .clickable { onSelectPadMode(mode) }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = if (sel) accent else InkMuted
                    )
                }
            }
        }

        // 8-Pad Performance Grid
        when (deck.padMode) {
            PadMode.HOT_CUE -> {
                val cues = track?.hotCues ?: emptyList()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (row in 0..1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 0..3) {
                                val padIdx = row * 4 + col
                                val existing = cues.firstOrNull { it.index.toInt() == padIdx }
                                val padColor = if (existing != null) parseCueColor(existing.colorHex, accent) else HardwareBezel
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (existing != null) padColor.copy(alpha = 0.25f) else ObsidianVoid)
                                        .border(1.dp, padColor, RoundedCornerShape(5.dp))
                                        .combinedClickable(
                                            onClick = { onHotCueTap(padIdx) },
                                            onLongClick = { onHotCueClear(padIdx) }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (existing != null) "C${padIdx + 1}" else "+${padIdx + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = if (existing != null) padColor else InkMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PadMode.AUTO_LOOP -> {
                val sizes = listOf(0.25, 0.5, 1.0, 2.0, 4.0, 8.0, 16.0, 32.0)
                val labels = listOf("1/4", "1/2", "1", "2", "4", "8", "16", "32")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (row in 0..1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 0..3) {
                                val idx = row * 4 + col
                                val active = deck.loopActive && kotlin.math.abs(deck.loopBeats - sizes[idx]) < 0.01
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(26.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (active) LoopGold.copy(alpha = 0.25f) else ObsidianVoid)
                                        .border(1.dp, if (active) LoopGold else HardwareBezel, RoundedCornerShape(5.dp))
                                        .clickable { onAutoLoop(sizes[idx]) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = labels[idx],
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = if (active) LoopGold else InkSecondary
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HardwarePillButton("<", false, LoopGold, { onShiftLoop(-1.0) }, Modifier.weight(1f))
                        HardwarePillButton(">", false, LoopGold, { onShiftLoop(1.0) }, Modifier.weight(1f))
                        HardwarePillButton("SAVE", false, accent, onSaveLoop, Modifier.weight(1f))
                        HardwarePillButton("EXIT", deck.loopActive, LoopGold, onClearLoop, Modifier.weight(1f))
                    }
                }
            }

            PadMode.BEAT_JUMP -> {
                val jumps = listOf(-8.0, -4.0, -2.0, -1.0, 1.0, 2.0, 4.0, 8.0)
                val jLabels = listOf("-8", "-4", "-2", "-1", "+1", "+2", "+4", "+8")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (row in 0..1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 0..3) {
                                val idx = row * 4 + col
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(ObsidianVoid)
                                        .border(1.dp, HardwareBezel, RoundedCornerShape(5.dp))
                                        .clickable { onBeatJump(jumps[idx]) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = jLabels[idx],
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PadMode.FX_PAD -> {
                val fxChoices = listOf(
                    AudioFxType.ECHO to "ECHO",
                    AudioFxType.REVERB to "VERB",
                    AudioFxType.FLANGER to "FLNG",
                    AudioFxType.BITCRUSH to "CRUSH",
                    AudioFxType.GATE_ROLL to "GATE",
                    AudioFxType.NONE to "OFF"
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        fxChoices.forEach { (type, lbl) ->
                            val active = deck.fxType == type && (type != AudioFxType.NONE)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (active) accent.copy(alpha = 0.25f) else ObsidianVoid)
                                    .border(1.dp, if (active) accent else HardwareBezel, RoundedCornerShape(4.dp))
                                    .clickable { onSetFx(type, null, null, null) }
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                    color = if (active) accent else InkMuted
                                )
                            }
                        }
                    }

                    // 2D XY FX Pad
                    var padW by remember { mutableFloatStateOf(1f) }
                    var padH by remember { mutableFloatStateOf(1f) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ObsidianVoid)
                            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .onSizeChanged {
                                padW = it.width.toFloat().coerceAtLeast(1f)
                                padH = it.height.toFloat().coerceAtLeast(1f)
                            }
                            .pointerInput(deck.fxType) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val x = (change.position.x / padW).coerceIn(0f, 1f)
                                    val y = 1f - (change.position.y / padH).coerceIn(0f, 1f)
                                    val activeFx = if (deck.fxType == AudioFxType.NONE) AudioFxType.ECHO else deck.fxType
                                    onSetFx(activeFx, 0.25f + y * 0.7f, x, y)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = deck.fxParamX * size.width
                            val cy = (1f - deck.fxParamY) * size.height
                            drawLine(HardwareSubtle, Offset(cx, 0f), Offset(cx, size.height), 1.dp.toPx())
                            drawLine(HardwareSubtle, Offset(0f, cy), Offset(size.width, cy), 1.dp.toPx())
                            drawCircle(accent, radius = 6.dp.toPx(), center = Offset(cx, cy))
                        }
                        if (deck.fxType == AudioFxType.NONE) {
                            Text(
                                text = "XY FX TOUCHPAD",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = InkMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VinylPlatter(
    deck: DeckUiState,
    accent: Color,
    onScratch: (active: Boolean, velocity: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val coverRes = if (deck.track?.artworkKey == "cover_2") {
        R.drawable.img_vinyl_cover_2_1795787490025
    } else {
        R.drawable.img_vinyl_cover_1_1795787490222
    }
    // 33.3 RPM = 1 rotation per 1.8s = 200 degrees per second
    val rotationDeg = ((deck.positionMs / 1000.0) * 200.0 % 360.0).toFloat()
    var centerOffset by remember { mutableFloatStateOf(0f) }
    var lastAngle by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .onSizeChanged { centerOffset = it.width / 2f }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        lastAngle = atan2(offset.y - centerOffset, offset.x - centerOffset)
                        onScratch(true, 0f)
                    },
                    onDragEnd = { onScratch(false, 0f) },
                    onDragCancel = { onScratch(false, 0f) },
                    onDrag = { change, _ ->
                        change.consume()
                        val angle = atan2(change.position.y - centerOffset, change.position.x - centerOffset)
                        var delta = angle - lastAngle
                        if (delta > PI) delta -= (2 * PI).toFloat()
                        if (delta < -PI) delta += (2 * PI).toFloat()
                        lastAngle = angle
                        val velocity = (delta * 8.5f).coerceIn(-3.5f, 3.5f)
                        onScratch(true, velocity)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)

            // Outer strobe rim
            drawCircle(
                color = ObsidianVoid,
                radius = r,
                center = c
            )
            drawCircle(
                color = if (deck.isPlaying) accent else HardwareBezel,
                radius = r - 2.dp.toPx(),
                center = c,
                style = Stroke(width = 2.5.dp.toPx())
            )

            // Vinyl grooves
            for (g in 1..4) {
                drawCircle(
                    color = ObsidianElevated,
                    radius = r * (0.9f - g * 0.1f),
                    center = c,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Rotating cue needle marker
            rotate(degrees = rotationDeg, pivot = c) {
                drawLine(
                    color = accent,
                    start = Offset(c.x, c.y - r * 0.44f),
                    end = Offset(c.x, c.y - r * 0.92f),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Progress arc
            val dur = deck.durationMs.coerceAtLeast(1L)
            val sweep = (deck.positionMs.toFloat() / dur) * 360f
            drawArc(
                color = accent.copy(alpha = 0.6f),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }

        // Center spinning label artwork
        Box(
            modifier = Modifier
                .fillMaxSize(0.42f)
                .clip(CircleShape)
                .border(1.5.dp, accent.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = coverRes),
                contentDescription = "Deck ${deck.deckIndex + 1} Vinyl Label",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Spindle hole
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(ObsidianVoid)
                    .border(1.dp, InkPrimary, CircleShape)
            )
        }
    }
}
