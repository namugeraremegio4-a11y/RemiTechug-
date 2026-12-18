package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AudioAnalyzer
import com.example.audio.AudioDspEngine
import com.example.audio.CrossfaderAssign
import com.example.audio.CrossfaderCurve
import com.example.ui.components.AutoLoopBar
import com.example.ui.components.SegmentedVuMeter
import com.example.ui.components.formatShortMs
import com.example.ui.theme.Deck1Cyan
import com.example.ui.theme.Deck2Coral
import com.example.ui.theme.HardwareBezel
import com.example.ui.theme.HardwareSubtle
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LoopGold
import com.example.ui.theme.ObsidianDeck
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SyncActiveGreen
import com.example.ui.theme.TelemetryStyle
import com.example.ui.theme.WaveBassRed
import com.example.ui.theme.WaveHighCyan
import com.example.ui.theme.WaveMidAmber
import com.example.ui.theme.deckAccentColor
import com.example.ui.viewmodel.ConsoleUiState
import com.example.ui.viewmodel.DeckUiState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Responsive 2x2 Quad-Deck performance grid displaying all 4 decks simultaneously
 * with track title, spectral waveform (or styled placeholder), play/pause/cue/sync controls,
 * and a horizontal crossfader slider adjusting live volume levels between deck pairs.
 */
@Composable
fun FourDeckGridScreen(
    uiState: ConsoleUiState,
    onTogglePlay: (Int) -> Unit,
    onCue: (Int) -> Unit,
    onSync: (Int) -> Unit,
    onSeek: (Int, Long) -> Unit,
    onCrossfaderChange: (Float) -> Unit,
    onOpenLibraryForDeck: (Int) -> Unit,
    onFocusDeckInConsole: (Int) -> Unit,
    onCycleXfAssign: (Int) -> Unit = {},
    onCycleCurve: () -> Unit = {},
    onToggleAutoLoop: (deckIndex: Int, beats: Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val (gainA, gainB) = AudioDspEngine.computeCrossfaderGains(
        uiState.crossfader,
        uiState.crossfaderCurve
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .testTag("quad_deck_grid")
    ) {
        val isWide = maxWidth >= 600.dp
        val isShortViewport = maxHeight < 450.dp
        val outerPadding = if (isWide) 12.dp else 8.dp
        val gridSpacing = if (isWide) 10.dp else 8.dp

        val d1 = uiState.decks[0]
        val d2 = uiState.decks[1]
        val d3 = uiState.decks[2]
        val d4 = uiState.decks[3]

        fun xfGainFor(deck: DeckUiState): Float = when (deck.crossfaderAssign) {
            CrossfaderAssign.A -> gainA
            CrossfaderAssign.B -> gainB
            CrossfaderAssign.THRU -> 1f
        }

        val pairADecksLabel = uiState.decks
            .filter { it.crossfaderAssign == CrossfaderAssign.A }
            .joinToString("•") { "D${it.deckIndex + 1}" }
            .ifEmpty { "NONE" }
        val pairBDecksLabel = uiState.decks
            .filter { it.crossfaderAssign == CrossfaderAssign.B }
            .joinToString("•") { "D${it.deckIndex + 1}" }
            .ifEmpty { "NONE" }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isShortViewport) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(outerPadding),
            verticalArrangement = Arrangement.spacedBy(gridSpacing)
        ) {
            // Row 1: Deck 1 (Top-Left, Pair A) & Deck 2 (Top-Right, Pair B)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isShortViewport) Modifier.height(242.dp) else Modifier.weight(1f)),
                horizontalArrangement = Arrangement.spacedBy(gridSpacing)
            ) {
                QuadDeckCard(
                    deck = d1,
                    isMaster = uiState.masterDeckIndex == 0,
                    isWide = isWide,
                    xfGain = xfGainFor(d1),
                    onTogglePlay = { onTogglePlay(0) },
                    onCue = { onCue(0) },
                    onSync = { onSync(0) },
                    onSeek = { onSeek(0, it) },
                    onLoadTrack = { onOpenLibraryForDeck(0) },
                    onFocusConsole = { onFocusDeckInConsole(0) },
                    onCycleXfAssign = { onCycleXfAssign(0) },
                    onToggleAutoLoop = { onToggleAutoLoop(0, it) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                QuadDeckCard(
                    deck = d2,
                    isMaster = uiState.masterDeckIndex == 1,
                    isWide = isWide,
                    xfGain = xfGainFor(d2),
                    onTogglePlay = { onTogglePlay(1) },
                    onCue = { onCue(1) },
                    onSync = { onSync(1) },
                    onSeek = { onSeek(1, it) },
                    onLoadTrack = { onOpenLibraryForDeck(1) },
                    onFocusConsole = { onFocusDeckInConsole(1) },
                    onCycleXfAssign = { onCycleXfAssign(1) },
                    onToggleAutoLoop = { onToggleAutoLoop(1, it) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            // Row 2: Deck 3 (Bottom-Left, Pair A) & Deck 4 (Bottom-Right, Pair B)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isShortViewport) Modifier.height(242.dp) else Modifier.weight(1f)),
                horizontalArrangement = Arrangement.spacedBy(gridSpacing)
            ) {
                QuadDeckCard(
                    deck = d3,
                    isMaster = uiState.masterDeckIndex == 2,
                    isWide = isWide,
                    xfGain = xfGainFor(d3),
                    onTogglePlay = { onTogglePlay(2) },
                    onCue = { onCue(2) },
                    onSync = { onSync(2) },
                    onSeek = { onSeek(2, it) },
                    onLoadTrack = { onOpenLibraryForDeck(2) },
                    onFocusConsole = { onFocusDeckInConsole(2) },
                    onCycleXfAssign = { onCycleXfAssign(2) },
                    onToggleAutoLoop = { onToggleAutoLoop(2, it) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                QuadDeckCard(
                    deck = d4,
                    isMaster = uiState.masterDeckIndex == 3,
                    isWide = isWide,
                    xfGain = xfGainFor(d4),
                    onTogglePlay = { onTogglePlay(3) },
                    onCue = { onCue(3) },
                    onSync = { onSync(3) },
                    onSeek = { onSeek(3, it) },
                    onLoadTrack = { onOpenLibraryForDeck(3) },
                    onFocusConsole = { onFocusDeckInConsole(3) },
                    onCycleXfAssign = { onCycleXfAssign(3) },
                    onToggleAutoLoop = { onToggleAutoLoop(3, it) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            // Horizontal Crossfader Slider Strip (Balances volume between Pair A & Pair B)
            QuadCrossfaderBar(
                crossfader = uiState.crossfader,
                curve = uiState.crossfaderCurve,
                gainA = gainA,
                gainB = gainB,
                pairALabel = pairADecksLabel,
                pairBLabel = pairBDecksLabel,
                isWide = isWide,
                onCrossfaderChange = onCrossfaderChange,
                onCycleCurve = onCycleCurve
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuadCrossfaderBar(
    crossfader: Float,
    curve: CrossfaderCurve,
    gainA: Float,
    gainB: Float,
    pairALabel: String,
    pairBLabel: String,
    isWide: Boolean,
    onCrossfaderChange: (Float) -> Unit,
    onCycleCurve: () -> Unit
) {
    val pctA = (gainA * 100f).roundToInt()
    val pctB = (gainB * 100f).roundToInt()
    val curveLabel = when (curve) {
        CrossfaderCurve.CONSTANT_POWER -> "PWR"
        CrossfaderCurve.SMOOTH -> "LIN"
        CrossfaderCurve.SHARP_CUT -> "CUT"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianDeck)
            .border(1.dp, HardwareBezel, RoundedCornerShape(12.dp))
            .padding(horizontal = if (isWide) 14.dp else 10.dp, vertical = 6.dp)
            .testTag("quad_crossfader_panel"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Top mini telemetry row: Pair A gain | Crossfader Title & Center Reset | Curve | Pair B gain
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Deck1Cyan.copy(alpha = 0.16f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "A ($pairALabel)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Deck1Cyan
                    )
                }
                Text(
                    text = "$pctA%",
                    style = TelemetryStyle.copy(fontSize = 11.sp),
                    color = if (pctA > 5) Deck1Cyan else InkMuted,
                    modifier = Modifier.testTag("quad_pair_a_gain")
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "50/50",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (abs(crossfader - 0.5f) < 0.02f) InkPrimary else InkSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(ObsidianVoid)
                        .border(1.dp, HardwareBezel, RoundedCornerShape(4.dp))
                        .clickable { onCrossfaderChange(0.5f) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("quad_crossfader_center")
                )
                Text(
                    text = curveLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LoopGold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(ObsidianVoid)
                        .border(1.dp, HardwareBezel, RoundedCornerShape(4.dp))
                        .clickable(onClick = onCycleCurve)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("quad_crossfader_curve")
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "$pctB%",
                    style = TelemetryStyle.copy(fontSize = 11.sp),
                    color = if (pctB > 5) Deck2Coral else InkMuted,
                    modifier = Modifier.testTag("quad_pair_b_gain")
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Deck2Coral.copy(alpha = 0.16f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "B ($pairBLabel)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Deck2Coral
                    )
                }
            }
        }

        // Material 3 Horizontal Crossfader Slider with DJ Hardware Track & Fader Cap Thumb
        Slider(
            value = crossfader.coerceIn(0f, 1f),
            onValueChange = { raw ->
                val snapped = if (abs(raw - 0.5f) < 0.025f) 0.5f else raw.coerceIn(0f, 1f)
                onCrossfaderChange(snapped)
            },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = InkPrimary,
                activeTrackColor = Deck1Cyan,
                inactiveTrackColor = Deck2Coral
            ),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(width = 24.dp, height = 34.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(ObsidianElevated)
                        .border(1.5.dp, HardwareBezel, RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(1.5.dp))
                            .background(InkPrimary)
                    )
                }
            },
            track = { sliderState ->
                val fraction = sliderState.value.coerceIn(0f, 1f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                ) {
                    val cy = size.height / 2f
                    val trackW = size.width
                    val slotH = 6.dp.toPx()

                    // Scale tick marks with prominent center notch
                    for (i in 0..10) {
                        val tx = (i / 10f) * trackW
                        val tickH = if (i == 5) 26.dp.toPx() else 14.dp.toPx()
                        drawLine(
                            color = if (i == 5) InkPrimary.copy(alpha = 0.65f) else HardwareSubtle,
                            start = Offset(tx, cy - tickH / 2f),
                            end = Offset(tx, cy + tickH / 2f),
                            strokeWidth = if (i == 5) 1.5.dp.toPx() else 1.dp.toPx()
                        )
                    }

                    // Recessed slot background
                    drawRoundRect(
                        color = ObsidianVoid,
                        topLeft = Offset(0f, cy - slotH / 2f),
                        size = Size(trackW, slotH),
                        cornerRadius = CornerRadius(slotH / 2f)
                    )

                    val splitX = fraction * trackW
                    // Pair A active fill (left)
                    drawRoundRect(
                        color = Deck1Cyan.copy(alpha = (1f - fraction) * 0.75f + 0.18f),
                        topLeft = Offset(0f, cy - slotH / 2f),
                        size = Size(splitX.coerceAtLeast(0f), slotH),
                        cornerRadius = CornerRadius(slotH / 2f)
                    )
                    // Pair B active fill (right)
                    drawRoundRect(
                        color = Deck2Coral.copy(alpha = fraction * 0.75f + 0.18f),
                        topLeft = Offset(splitX, cy - slotH / 2f),
                        size = Size((trackW - splitX).coerceAtLeast(0f), slotH),
                        cornerRadius = CornerRadius(slotH / 2f)
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .semantics {
                    contentDescription = "Deck pairs crossfader slider, Pair A $pctA percent, Pair B $pctB percent"
                }
                .testTag("quad_crossfader")
        )
    }
}

@Composable
private fun QuadDeckCard(
    deck: DeckUiState,
    isMaster: Boolean,
    isWide: Boolean,
    xfGain: Float,
    onTogglePlay: () -> Unit,
    onCue: () -> Unit,
    onSync: () -> Unit,
    onSeek: (Long) -> Unit,
    onLoadTrack: () -> Unit,
    onFocusConsole: () -> Unit,
    onCycleXfAssign: () -> Unit,
    onToggleAutoLoop: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = deckAccentColor(deck.deckIndex)
    val track = deck.track
    val effectiveVolume = (deck.volumeFader * xfGain).coerceIn(0f, 1f)
    val animatedVolume by animateFloatAsState(
        targetValue = effectiveVolume,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "deckEffectiveVolume"
    )
    val borderColor by animateColorAsState(
        targetValue = if (deck.isPlaying && xfGain > 0.05f) accent else HardwareBezel,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "deckBorder"
    )
    val pad = if (isWide) 12.dp else 8.dp
    val xfBadgeColor = when (deck.crossfaderAssign) {
        CrossfaderAssign.A -> Deck1Cyan
        CrossfaderAssign.B -> Deck2Coral
        CrossfaderAssign.THRU -> LoopGold
    }
    val xfBadgeText = when (deck.crossfaderAssign) {
        CrossfaderAssign.A -> "XF:A"
        CrossfaderAssign.B -> "XF:B"
        CrossfaderAssign.THRU -> "THRU"
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianDeck,
                        if (deck.isPlaying) {
                            accent.copy(alpha = 0.04f + 0.08f * xfGain)
                        } else {
                            ObsidianPanel.copy(alpha = 0.7f)
                        }
                    )
                )
            )
            .border(
                width = if (deck.isPlaying && xfGain > 0.05f) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(12.dp)
            )
            .alpha(if (xfGain < 0.03f) 0.72f else 1f)
            .padding(pad)
            .testTag("quad_deck_card_${deck.deckIndex}"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Header: Deck Badge + XF Pair Assign + BPM/Key + Action Icons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "D${deck.deckIndex + 1}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(xfBadgeColor.copy(alpha = 0.16f))
                        .border(1.dp, xfBadgeColor.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
                        .clickable(onClick = onCycleXfAssign)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                        .testTag("quad_xf_assign_${deck.deckIndex}")
                ) {
                    Text(
                        text = xfBadgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = xfBadgeColor
                    )
                }

                if (isMaster) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(LoopGold.copy(alpha = 0.2f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "MST",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LoopGold
                        )
                    }
                }

                Text(
                    text = String.format(Locale.US, "%.1f", deck.effectiveBpm),
                    style = TelemetryStyle.copy(fontSize = if (isWide) 13.sp else 11.sp),
                    color = InkPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (track != null && isWide) {
                    Text(
                        text = track.camelotCode,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = LoopGold
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianVoid)
                        .border(1.dp, HardwareBezel, RoundedCornerShape(6.dp))
                        .clickable(onClick = onLoadTrack)
                        .testTag("quad_load_deck_${deck.deckIndex}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = "Load Track to Deck ${deck.deckIndex + 1}",
                        tint = InkSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (isWide) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ObsidianVoid)
                            .border(1.dp, HardwareBezel, RoundedCornerShape(6.dp))
                            .clickable(onClick = onFocusConsole),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Open Deck ${deck.deckIndex + 1} in Pro Console",
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // 2. Track Title, Artist & Time Telemetry
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = track?.title ?: "Empty Deck",
                    style = if (isWide) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    color = if (track != null) InkPrimary else InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quad_title_deck_${deck.deckIndex}")
                )
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (deck.isPlaying) SyncActiveGreen else HardwareSubtle)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = track?.artist ?: "Tap folder to load audio/video",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${formatShortMs(deck.positionMs)}/${formatShortMs(deck.durationMs.coerceAtLeast(1L))}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = InkMuted
                )
            }
        }

        // 3. Waveform Placeholder / Live Spectral Waveform + Live Output Level Bar & VU Meter
        Column(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DeckGridWaveformBox(
                frames = deck.waveformFrames,
                positionMs = deck.positionMs,
                durationMs = deck.durationMs,
                isPlaying = deck.isPlaying,
                accentColor = accent,
                onSeek = onSeek,
                loopActive = deck.loopActive,
                loopStartMs = deck.loopStartMs,
                loopEndMs = deck.loopEndMs,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isWide) 58.dp else 40.dp)
                    .testTag("quad_waveform_deck_${deck.deckIndex}")
            )

            // Live crossfader-adjusted output level indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(ObsidianVoid)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction = animatedVolume.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(3.dp))
                            .background(xfBadgeColor)
                    )
                }
                Text(
                    text = "${(effectiveVolume * 100f).roundToInt()}%",
                    style = TelemetryStyle.copy(fontSize = 9.sp),
                    color = if (effectiveVolume > 0.05f) xfBadgeColor else InkMuted,
                    modifier = Modifier.testTag("quad_output_level_${deck.deckIndex}")
                )
            }

            SegmentedVuMeter(
                level = deck.vuLevel * effectiveVolume,
                segments = 12,
                isHorizontal = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
            )
        }

        // 4. Dedicated Automatic Looping Module (1/4, 1/2, 1, 2, 4, 8 beats)
        AutoLoopBar(
            loopActive = deck.loopActive,
            loopBeats = deck.loopBeats,
            accentColor = accent,
            onToggleAutoLoop = onToggleAutoLoop,
            deckIndex = deck.deckIndex,
            modifier = Modifier.fillMaxWidth()
        )

        // 5. Play/Pause & Quick Transport Controls (>= 48dp touch height)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1.45f)
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (deck.isPlaying) SyncActiveGreen.copy(alpha = 0.24f) else ObsidianElevated
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (deck.isPlaying) SyncActiveGreen else accent.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(9.dp)
                    )
                    .clickable(onClick = onTogglePlay)
                    .padding(horizontal = 8.dp)
                    .testTag("quad_play_deck_${deck.deckIndex}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (deck.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (deck.isPlaying) "Pause Deck ${deck.deckIndex + 1}" else "Play Deck ${deck.deckIndex + 1}",
                    tint = if (deck.isPlaying) SyncActiveGreen else InkPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = if (deck.isPlaying) "PAUSE" else "PLAY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (isWide) 11.sp else 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (deck.isPlaying) SyncActiveGreen else InkPrimary,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .weight(0.8f)
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(ObsidianVoid)
                    .border(1.dp, HardwareBezel, RoundedCornerShape(9.dp))
                    .clickable(onClick = onCue)
                    .testTag("quad_cue_deck_${deck.deckIndex}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "CUE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
            }

            Box(
                modifier = Modifier
                    .weight(0.8f)
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (deck.syncEnabled) accent.copy(alpha = 0.22f) else ObsidianVoid)
                    .border(
                        width = 1.dp,
                        color = if (deck.syncEnabled) accent else HardwareBezel,
                        shape = RoundedCornerShape(9.dp)
                    )
                    .clickable(onClick = onSync)
                    .testTag("quad_sync_deck_${deck.deckIndex}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SYNC",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (deck.syncEnabled) accent else InkSecondary
                )
            }
        }
    }
}

@Composable
private fun DeckGridWaveformBox(
    frames: List<AudioAnalyzer.WaveformFrame>,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    accentColor: Color,
    onSeek: (Long) -> Unit,
    loopActive: Boolean = false,
    loopStartMs: Long = 0L,
    loopEndMs: Long = 0L,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    var widthPx by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianVoid)
            .border(1.dp, if (loopActive) LoopGold.copy(alpha = 0.5f) else HardwareBezel, RoundedCornerShape(8.dp))
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(safeDuration) {
                detectTapGestures { offset ->
                    val frac = (offset.x / widthPx).coerceIn(0f, 1f)
                    onSeek((frac * safeDuration).toLong())
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val midY = h / 2f

            drawLine(
                color = HardwareSubtle.copy(alpha = 0.65f),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1.dp.toPx()
            )

            // Loop region overlay when loop is active
            if (loopActive && loopEndMs > loopStartMs) {
                val lStartFrac = (loopStartMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                val lEndFrac = (loopEndMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                val lx = lStartFrac * w
                val lw = ((lEndFrac - lStartFrac) * w).coerceAtLeast(2.dp.toPx())
                drawRect(
                    color = LoopGold.copy(alpha = 0.22f),
                    topLeft = Offset(lx, 0f),
                    size = Size(lw, h)
                )
                drawLine(
                    color = LoopGold,
                    start = Offset(lx, 0f),
                    end = Offset(lx, h),
                    strokeWidth = 2.dp.toPx()
                )
                drawLine(
                    color = LoopGold,
                    start = Offset(lx + lw, 0f),
                    end = Offset(lx + lw, h),
                    strokeWidth = 2.dp.toPx()
                )
            }

            if (frames.isNotEmpty()) {
                val barCount = 56
                val step = w / barCount
                val barW = (step * 0.65f).coerceAtLeast(1.5f)
                for (i in 0 until barCount) {
                    val idx = ((i.toFloat() / barCount) * frames.size).toInt().coerceIn(0, frames.size - 1)
                    val frame = frames[idx]
                    val x = i * step + (step - barW) / 2f
                    val isPlayed = (i.toFloat() / barCount) <= progress

                    val bassH = (frame.low * midY * 0.92f).coerceAtLeast(2.dp.toPx())
                    val midH = (frame.mid * midY * 0.78f).coerceAtLeast(1.5.dp.toPx())
                    val highH = (frame.high * midY * 0.65f).coerceAtLeast(1.dp.toPx())

                    val alphaBoost = if (isPlayed) 1f else 0.45f
                    drawRoundRect(
                        color = WaveBassRed.copy(alpha = alphaBoost),
                        topLeft = Offset(x, midY - bassH),
                        size = Size(barW, bassH * 2f),
                        cornerRadius = CornerRadius(1.dp.toPx())
                    )
                    drawRoundRect(
                        color = WaveMidAmber.copy(alpha = 0.85f * alphaBoost),
                        topLeft = Offset(x, midY - midH),
                        size = Size(barW, midH * 2f),
                        cornerRadius = CornerRadius(1.dp.toPx())
                    )
                    drawRoundRect(
                        color = WaveHighCyan.copy(alpha = 0.75f * alphaBoost),
                        topLeft = Offset(x, midY - highH),
                        size = Size(barW, highH * 2f),
                        cornerRadius = CornerRadius(1.dp.toPx())
                    )
                }

                val playX = progress * w
                drawLine(
                    color = InkPrimary,
                    start = Offset(playX, 0f),
                    end = Offset(playX, h),
                    strokeWidth = 2.dp.toPx()
                )
            } else {
                val placeholderBars = 40
                val step = w / placeholderBars
                val barW = (step * 0.52f).coerceAtLeast(1.5f)
                for (i in 0 until placeholderBars) {
                    val env = 0.25f + 0.55f * abs(sin(i * 0.42f))
                    val barH = midY * env * 0.8f
                    drawRoundRect(
                        color = accentColor.copy(alpha = if (isPlaying) 0.35f else 0.22f),
                        topLeft = Offset(i * step + (step - barW) / 2f, midY - barH),
                        size = Size(barW, barH * 2f),
                        cornerRadius = CornerRadius(1.dp.toPx())
                    )
                }
            }
        }

        if (frames.isEmpty()) {
            Text(
                text = "WAVEFORM",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.2.sp),
                color = InkMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ObsidianVoid.copy(alpha = 0.78f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
