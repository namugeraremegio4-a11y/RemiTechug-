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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CloudTrack
import com.example.ui.components.HardwarePillButton
import com.example.ui.theme.Deck1Cyan
import com.example.ui.theme.Deck2Coral
import com.example.ui.theme.HardwareBezel
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LoopGold
import com.example.ui.theme.MeterClipRed
import com.example.ui.theme.ObsidianDeck
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SyncActiveGreen
import com.example.ui.viewmodel.AutomixStyle
import com.example.ui.viewmodel.ConsoleUiState

@Composable
fun AutomixScreen(
    uiState: ConsoleUiState,
    allTracks: List<CloudTrack>,
    onToggleAutomix: () -> Unit,
    onSelectStyle: (AutomixStyle) -> Unit,
    onSelectBars: (Int) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    onAddAllToQueue: () -> Unit
) {
    val trackMap = allTracks.associateBy { it.id }
    val queuedTracks = uiState.automixQueueTrackIds.mapNotNull { trackMap[it] }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Automix Control Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianDeck)
                .border(1.dp, if (uiState.automixRunning) SyncActiveGreen else HardwareBezel, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AUTOMIX AI ENGINE",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = uiState.automixStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.automixRunning) SyncActiveGreen else InkSecondary
                    )
                }

                Button(
                    onClick = onToggleAutomix,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.automixRunning) MeterClipRed else SyncActiveGreen,
                        contentColor = ObsidianVoid
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("automix_toggle_button")
                ) {
                    Icon(
                        imageVector = if (uiState.automixRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = "Toggle Automix",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (uiState.automixRunning) "STOP" else "START",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Transition Style Selector
            Text("Transition Style", style = MaterialTheme.typography.labelSmall, color = InkMuted)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AutomixStyle.entries.forEach { style ->
                    HardwarePillButton(
                        text = style.label.uppercase(),
                        active = uiState.automixStyle == style,
                        accentColor = Deck1Cyan,
                        onClick = { onSelectStyle(style) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Transition Bar Duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Transition Length", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(4, 8, 16).forEach { bars ->
                        HardwarePillButton(
                            text = "$bars BARS",
                            active = uiState.automixTransitionBars == bars,
                            accentColor = Deck2Coral,
                            onClick = { onSelectBars(bars) }
                        )
                    }
                }
            }
        }

        // Queue Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "UP NEXT QUEUE (${queuedTracks.size})",
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary
            )
            HardwarePillButton(
                text = "+ FILL FROM LIBRARY",
                active = false,
                accentColor = Deck1Cyan,
                onClick = onAddAllToQueue
            )
        }

        if (queuedTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianDeck)
                    .border(1.dp, HardwareBezel, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Automix queue is empty. Tap + FILL FROM LIBRARY or queue tracks from Library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(queuedTracks, key = { idx, t -> "${t.id}_$idx" }) { index, track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianPanel)
                            .border(1.dp, HardwareBezel, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.labelMedium,
                                color = Deck1Cyan,
                                modifier = Modifier.width(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.artist} • ${track.bpm} BPM • ${track.camelotCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = track.camelotCode,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = LoopGold,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            IconButton(
                                onClick = { onRemoveFromQueue(track.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove from Automix queue",
                                    tint = InkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
