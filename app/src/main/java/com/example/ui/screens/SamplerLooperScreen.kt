package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.HardwarePillButton
import com.example.ui.theme.Deck1Cyan
import com.example.ui.theme.Deck2Coral
import com.example.ui.theme.Deck3Violet
import com.example.ui.theme.Deck4Lime
import com.example.ui.theme.HardwareBezel
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.ObsidianDeck
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SyncActiveGreen
import com.example.ui.viewmodel.ConsoleUiState

@Composable
fun SamplerLooperScreen(
    uiState: ConsoleUiState,
    onTriggerPad: (Int) -> Unit,
    onToggleSequencer: () -> Unit,
    onToggleSequencerStep: (row: Int, step: Int) -> Unit
) {
    val padColors = listOf(Deck1Cyan, Deck2Coral, Deck3Violet, Deck4Lime)
    var lastPad by remember { mutableIntStateOf(-1) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 16-Pad Velocity Sampler Matrix
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianDeck)
                .border(1.dp, HardwareBezel, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "16-PAD STUDIO SAMPLER",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary
                )
                Text(
                    text = "LOW-LATENCY PCM",
                    style = MaterialTheme.typography.labelSmall,
                    color = Deck1Cyan
                )
            }

            val labels = uiState.samplerPadLabels
            for (row in 0..3) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (col in 0..3) {
                        val idx = row * 4 + col
                        val color = padColors[row]
                        val isLast = lastPad == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isLast) color.copy(alpha = 0.28f) else ObsidianPanel)
                                .border(1.5.dp, color.copy(alpha = if (isLast) 1f else 0.55f), RoundedCornerShape(8.dp))
                                .clickable {
                                    lastPad = idx
                                    onTriggerPad(idx)
                                }
                                .padding(4.dp)
                                .testTag("sampler_pad_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = labels.getOrElse(idx) { "PAD ${idx + 1}" },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = InkPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // 4x8 BPM-Synced Remix Step Sequencer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianDeck)
                .border(1.dp, HardwareBezel, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "REMIX STEP SEQUENCER",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "Synced to Master Clock • ${String.format(java.util.Locale.US, "%.1f", uiState.masterBpm)} BPM",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
                HardwarePillButton(
                    text = if (uiState.sequencerEnabled) "RUNNING" else "START LOOP",
                    active = uiState.sequencerEnabled,
                    accentColor = SyncActiveGreen,
                    onClick = onToggleSequencer,
                    modifier = Modifier.testTag("toggle_sequencer_button")
                )
            }

            val rowNames = listOf("KICK", "CLAP", "HAT", "CHORD")
            for (row in 0..3) {
                val color = padColors[row]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = rowNames[row],
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = color,
                        modifier = Modifier.weight(1.3f)
                    )
                    for (step in 0..7) {
                        val active = uiState.sequencerGrid.getOrNull(row)?.getOrNull(step) == true
                        val isPlayhead = uiState.sequencerEnabled && uiState.currentSequencerStep == step
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(
                                    when {
                                        active && isPlayhead -> color
                                        active -> color.copy(alpha = 0.35f)
                                        isPlayhead -> ObsidianPanel
                                        else -> ObsidianVoid
                                    }
                                )
                                .border(
                                    width = if (isPlayhead) 1.5.dp else 1.dp,
                                    color = if (isPlayhead) InkPrimary else if (active) color else HardwareBezel,
                                    shape = RoundedCornerShape(5.dp)
                                )
                                .clickable { onToggleSequencerStep(row, step) }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
