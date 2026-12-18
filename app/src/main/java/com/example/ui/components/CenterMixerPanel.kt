package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.ChannelStripMode
import com.example.audio.CrossfaderAssign
import com.example.audio.CrossfaderCurve
import com.example.ui.theme.CueBlue
import com.example.ui.theme.Deck1Cyan
import com.example.ui.theme.Deck2Coral
import com.example.ui.theme.Deck3Violet
import com.example.ui.theme.Deck4Lime
import com.example.ui.theme.HardwareBezel
import com.example.ui.theme.HardwareSubtle
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LoopGold
import com.example.ui.theme.ObsidianDeck
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.deckAccentColor
import com.example.ui.viewmodel.ConsoleUiState
import com.example.ui.viewmodel.DeckUiState

@Composable
fun CenterMixerPanel(
    leftDeck: DeckUiState,
    rightDeck: DeckUiState,
    uiState: ConsoleUiState,
    onSetStripMode: (Int, ChannelStripMode) -> Unit,
    onSetEq: (Int, Float?, Float?, Float?) -> Unit,
    onToggleEqKill: (Int, Int) -> Unit,
    onSetStems: (Int, Float?, Float?, Float?, Float?) -> Unit,
    onSoloStem: (Int, Int) -> Unit,
    onSetFilter: (Int, Float) -> Unit,
    onSetGain: (Int, Float) -> Unit,
    onSetVolume: (Int, Float) -> Unit,
    onTogglePfl: (Int) -> Unit,
    onCycleXfAssign: (Int) -> Unit,
    onCrossfaderChange: (Float) -> Unit,
    onCycleCurve: () -> Unit,
    onHeadphoneMixChange: (Float) -> Unit,
    onToggleSplitCue: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activePair by remember(uiState.activeBank) {
        mutableIntStateOf(if (leftDeck.deckIndex >= 2) 1 else 0)
    }

    val d1Index = if (activePair == 0) 0 else 2
    val d2Index = d1Index + 1
    val d1 = uiState.decks.getOrNull(d1Index) ?: leftDeck
    val d2 = uiState.decks.getOrNull(d2Index) ?: rightDeck
    val accent1 = deckAccentColor(d1.deckIndex)
    val accent2 = deckAccentColor(d2.deckIndex)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianDeck)
            .border(1.dp, HardwareBezel, RoundedCornerShape(10.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Channel Pair Selector Header (CH 1•2 vs CH 3•4) for 4-Deck Control
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "4-CHANNEL MIXER",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = InkSecondary
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianVoid)
                    .border(1.dp, HardwareBezel, RoundedCornerShape(6.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                HardwarePillButton(
                    text = "CH 1•2",
                    active = activePair == 0,
                    accentColor = Deck1Cyan,
                    onClick = { activePair = 0 }
                )
                HardwarePillButton(
                    text = "CH 3•4",
                    active = activePair == 1,
                    accentColor = Deck3Violet,
                    onClick = { activePair = 1 }
                )
            }
        }

        // Two Side-by-Side Channel Strips (3-Band EQ & Neural Mix Stems for each deck)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChannelStrip(
                deck = d1,
                accent = accent1,
                onSetStripMode = { onSetStripMode(d1.deckIndex, it) },
                onSetEq = { l, m, h -> onSetEq(d1.deckIndex, l, m, h) },
                onToggleEqKill = { onToggleEqKill(d1.deckIndex, it) },
                onSetStems = { v, d, b, h -> onSetStems(d1.deckIndex, v, d, b, h) },
                onSoloStem = { onSoloStem(d1.deckIndex, it) },
                onSetFilter = { onSetFilter(d1.deckIndex, it) },
                onSetGain = { onSetGain(d1.deckIndex, it) },
                onSetVolume = { onSetVolume(d1.deckIndex, it) },
                onTogglePfl = { onTogglePfl(d1.deckIndex) },
                onCycleXfAssign = { onCycleXfAssign(d1.deckIndex) },
                modifier = Modifier.weight(1f)
            )
            ChannelStrip(
                deck = d2,
                accent = accent2,
                onSetStripMode = { onSetStripMode(d2.deckIndex, it) },
                onSetEq = { l, m, h -> onSetEq(d2.deckIndex, l, m, h) },
                onToggleEqKill = { onToggleEqKill(d2.deckIndex, it) },
                onSetStems = { v, d, b, h -> onSetStems(d2.deckIndex, v, d, b, h) },
                onSoloStem = { onSoloStem(d2.deckIndex, it) },
                onSetFilter = { onSetFilter(d2.deckIndex, it) },
                onSetGain = { onSetGain(d2.deckIndex, it) },
                onSetVolume = { onSetVolume(d2.deckIndex, it) },
                onTogglePfl = { onTogglePfl(d2.deckIndex) },
                onCycleXfAssign = { onCycleXfAssign(d2.deckIndex) },
                modifier = Modifier.weight(1f)
            )
        }

        // Headphone Cue Mix + Crossfader Curve + Crossfader Rail
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianPanel)
                .border(1.dp, HardwareBezel, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = "Headphone Cue Mix",
                        tint = CueBlue,
                        modifier = Modifier.size(14.dp)
                    )
                    RotaryKnob(
                        label = "CUE/MST",
                        value = uiState.headphoneMix,
                        valueRange = 0f..1f,
                        defaultValue = 0.5f,
                        accentColor = CueBlue,
                        isBipolar = false,
                        size = 34.dp,
                        onValueChange = onHeadphoneMixChange
                    )
                    HardwarePillButton(
                        text = "SPLIT",
                        active = uiState.splitCue,
                        accentColor = CueBlue,
                        onClick = onToggleSplitCue
                    )
                }

                HardwarePillButton(
                    text = when (uiState.crossfaderCurve) {
                        CrossfaderCurve.SMOOTH -> "CRV: LIN"
                        CrossfaderCurve.SHARP_CUT -> "CRV: CUT"
                        CrossfaderCurve.CONSTANT_POWER -> "CRV: PWR"
                    },
                    active = false,
                    accentColor = Deck1Cyan,
                    onClick = onCycleCurve
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "A",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent1
                )
                HorizontalCrossfader(
                    value = uiState.crossfader,
                    leftColor = accent1,
                    rightColor = accent2,
                    onValueChange = onCrossfaderChange,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                        .testTag("main_crossfader")
                )
                Text(
                    text = "B",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent2
                )
            }
        }
    }
}

@Composable
private fun ChannelStrip(
    deck: DeckUiState,
    accent: Color,
    onSetStripMode: (ChannelStripMode) -> Unit,
    onSetEq: (Float?, Float?, Float?) -> Unit,
    onToggleEqKill: (Int) -> Unit,
    onSetStems: (Float?, Float?, Float?, Float?) -> Unit,
    onSoloStem: (Int) -> Unit,
    onSetFilter: (Float) -> Unit,
    onSetGain: (Float) -> Unit,
    onSetVolume: (Float) -> Unit,
    onTogglePfl: () -> Unit,
    onCycleXfAssign: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianPanel)
            .border(1.dp, HardwareBezel, RoundedCornerShape(8.dp))
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Channel Header + Switchable EQ | STEMS toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "CH ${deck.deckIndex + 1}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(ObsidianVoid)
                    .border(1.dp, HardwareBezel, RoundedCornerShape(5.dp))
                    .padding(1.dp)
            ) {
                val isEq = deck.stripMode == ChannelStripMode.EQ
                Text(
                    text = "EQ",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = if (isEq) InkPrimary else InkMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isEq) accent.copy(alpha = 0.28f) else Color.Transparent)
                        .clickable { onSetStripMode(ChannelStripMode.EQ) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("mode_eq_${deck.deckIndex}")
                )
                Text(
                    text = "STEMS",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = if (!isEq) InkPrimary else InkMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (!isEq) accent.copy(alpha = 0.28f) else Color.Transparent)
                        .clickable { onSetStripMode(ChannelStripMode.STEMS) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("mode_stems_${deck.deckIndex}")
                )
            }
        }

        // Gain + Resonant LP/HP Filter Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RotaryKnob(
                label = "GAIN",
                value = deck.gainTrim,
                valueRange = 0.25f..2.25f,
                defaultValue = 1f,
                accentColor = InkSecondary,
                isBipolar = false,
                size = 36.dp,
                onValueChange = onSetGain
            )
            RotaryKnob(
                label = if (deck.filterValue < -0.05f) "LPF" else if (deck.filterValue > 0.05f) "HPF" else "FLT",
                value = deck.filterValue,
                valueRange = -1f..1f,
                defaultValue = 0f,
                accentColor = LoopGold,
                isBipolar = true,
                size = 38.dp,
                onValueChange = onSetFilter
            )
        }

        // Switchable 3-Band EQ vs Neural Mix 4-Stem Controls
        if (deck.stripMode == ChannelStripMode.EQ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RotaryKnob(
                    label = "HI",
                    value = deck.eqHigh,
                    valueRange = 0f..2f,
                    defaultValue = 1f,
                    accentColor = accent,
                    isKilled = deck.killHigh,
                    size = 38.dp,
                    onValueChange = { onSetEq(null, null, it) },
                    onKillClick = { onToggleEqKill(2) }
                )
                RotaryKnob(
                    label = "MID",
                    value = deck.eqMid,
                    valueRange = 0f..2f,
                    defaultValue = 1f,
                    accentColor = accent,
                    isKilled = deck.killMid,
                    size = 38.dp,
                    onValueChange = { onSetEq(null, it, null) },
                    onKillClick = { onToggleEqKill(1) }
                )
                RotaryKnob(
                    label = "LOW",
                    value = deck.eqLow,
                    valueRange = 0f..2f,
                    defaultValue = 1f,
                    accentColor = accent,
                    isKilled = deck.killLow,
                    size = 38.dp,
                    onValueChange = { onSetEq(it, null, null) },
                    onKillClick = { onToggleEqKill(0) }
                )
            }
        } else {
            // Neural Mix 4-Stem Isolation Grid
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StemKnobWithSolo("VOX", deck.stemVocal, Deck1Cyan, { onSetStems(it, null, null, null) }, { onSoloStem(0) })
                    StemKnobWithSolo("DRM", deck.stemDrum, Deck2Coral, { onSetStems(null, it, null, null) }, { onSoloStem(1) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StemKnobWithSolo("BASS", deck.stemBass, Deck3Violet, { onSetStems(null, null, it, null) }, { onSoloStem(2) })
                    StemKnobWithSolo("HARM", deck.stemHarmonic, Deck4Lime, { onSetStems(null, null, null, it) }, { onSoloStem(3) })
                }
            }
        }

        // PFL Cue + XF Assign + Channel Fader + LED VU Meter
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (deck.pflCue) CueBlue.copy(alpha = 0.25f) else ObsidianVoid)
                        .border(1.dp, if (deck.pflCue) CueBlue else HardwareBezel, RoundedCornerShape(6.dp))
                        .clickable(onClick = onTogglePfl),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = "PFL Cue Channel ${deck.deckIndex + 1}",
                        tint = if (deck.pflCue) CueBlue else InkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(ObsidianVoid)
                        .border(1.dp, HardwareBezel, RoundedCornerShape(5.dp))
                        .clickable(onClick = onCycleXfAssign)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("xf_assign_${deck.deckIndex}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (deck.crossfaderAssign) {
                            CrossfaderAssign.A -> "XF:A"
                            CrossfaderAssign.B -> "XF:B"
                            CrossfaderAssign.THRU -> "THRU"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = when (deck.crossfaderAssign) {
                            CrossfaderAssign.A -> Deck1Cyan
                            CrossfaderAssign.B -> Deck2Coral
                            CrossfaderAssign.THRU -> LoopGold
                        }
                    )
                }
            }

            VerticalHardwareFader(
                value = deck.volumeFader,
                accentColor = accent,
                onValueChange = onSetVolume,
                modifier = Modifier
                    .width(36.dp)
                    .height(96.dp)
            )

            SegmentedVuMeter(
                level = deck.vuLevel * deck.volumeFader,
                segments = 10,
                isHorizontal = false,
                modifier = Modifier
                    .width(10.dp)
                    .height(96.dp)
            )
        }
    }
}

@Composable
private fun StemKnobWithSolo(
    label: String,
    value: Float,
    accent: Color,
    onValueChange: (Float) -> Unit,
    onSolo: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            RotaryKnob(
                label = label,
                value = value,
                valueRange = 0f..1.5f,
                defaultValue = 1f,
                accentColor = accent,
                size = 34.dp,
                onValueChange = onValueChange
            )
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (value > 0.05f) accent.copy(alpha = 0.25f) else ObsidianVoid)
                    .border(1.dp, if (value > 0.05f) accent else HardwareSubtle, RoundedCornerShape(3.dp))
                    .clickable(onClick = onSolo),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "S",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                    color = if (value > 0.05f) accent else InkMuted
                )
            }
        }
    }
}
