package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.Deck1Cyan
import com.example.ui.theme.Deck2Coral
import com.example.ui.theme.HardwareBezel
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MeterClipRed
import com.example.ui.theme.ObsidianDeck
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SyncActiveGreen
import com.example.ui.theme.TelemetryStyle
import com.example.ui.theme.deckAccentColor
import com.example.ui.viewmodel.ConsoleUiState
import com.example.ui.viewmodel.DeckBank
import com.example.ui.viewmodel.WorkspaceTab
import java.util.Locale

@Composable
fun TopMasterBar(
    uiState: ConsoleUiState,
    onSelectTab: (WorkspaceTab) -> Unit,
    onSwitchBank: (DeckBank) -> Unit,
    onToggleQuantize: () -> Unit,
    onToggleRecord: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianDeck)
            .windowInsetsPadding(WindowInsets.statusBars)
            .border(width = 1.dp, color = HardwareBezel)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Row 1: Brand + Master Clock + VU + 4-Deck Bank Switcher + Rec + SignOut
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Master BPM & Beat LED
            Row(verticalAlignment = Alignment.CenterVertically) {
                val beatGlow = uiState.masterBeatPhase < 0.22f && uiState.decks.any { it.isPlaying }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (beatGlow) Deck1Cyan else HardwareBezel)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = String.format(Locale.US, "%.1f BPM", uiState.masterBpm),
                        style = TelemetryStyle.copy(fontSize = 13.sp),
                        color = InkPrimary
                    )
                    Text(
                        text = "MST D${uiState.masterDeckIndex + 1}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = deckAccentColor(uiState.masterDeckIndex)
                    )
                }
            }

            // Master Stereo VU Meter
            Column(
                modifier = Modifier
                    .width(74.dp)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SegmentedVuMeter(
                    level = uiState.masterLeftVu,
                    segments = 8,
                    isHorizontal = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                )
                SegmentedVuMeter(
                    level = uiState.masterRightVu,
                    segments = 8,
                    isHorizontal = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                )
            }

            // 4-Deck Bank Switcher: [A|B] vs [C|D] with live mini play dots
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianVoid)
                    .border(1.dp, HardwareBezel, RoundedCornerShape(8.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val abSelected = uiState.activeBank == DeckBank.AB
                val cdSelected = uiState.activeBank == DeckBank.CD
                BankPill(
                    label = "D1•2",
                    selected = abSelected,
                    playingA = uiState.decks[0].isPlaying,
                    playingB = uiState.decks[1].isPlaying,
                    colorA = deckAccentColor(0),
                    colorB = deckAccentColor(1),
                    onClick = { onSwitchBank(DeckBank.AB) },
                    modifier = Modifier.testTag("bank_ab_button")
                )
                BankPill(
                    label = "D3•4",
                    selected = cdSelected,
                    playingA = uiState.decks[2].isPlaying,
                    playingB = uiState.decks[3].isPlaying,
                    colorA = deckAccentColor(2),
                    colorB = deckAccentColor(3),
                    onClick = { onSwitchBank(DeckBank.CD) },
                    modifier = Modifier.testTag("bank_cd_button")
                )
            }

            // Quantize + REC + SignOut
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                HardwarePillButton(
                    text = "Q",
                    active = uiState.quantizeEnabled,
                    accentColor = SyncActiveGreen,
                    onClick = onToggleQuantize,
                    modifier = Modifier.testTag("quantize_button")
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (uiState.isRecording) MeterClipRed.copy(alpha = 0.25f) else ObsidianPanel)
                        .border(
                            1.dp,
                            if (uiState.isRecording) MeterClipRed else HardwareBezel,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable(onClick = onToggleRecord)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("record_mix_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (uiState.isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                        contentDescription = "Record Mix",
                        tint = if (uiState.isRecording) MeterClipRed else InkSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (uiState.isRecording) formatShortMs(uiState.recordingDurationMs) else "REC",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = if (uiState.isRecording) MeterClipRed else InkSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Row 2: Workspace Mode Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WorkspaceTab.entries.forEach { tab ->
                val active = uiState.activeTab == tab
                val icon = when (tab) {
                    WorkspaceTab.CONSOLE -> Icons.Default.Tune
                    WorkspaceTab.QUAD -> Icons.Default.GridView
                    WorkspaceTab.VIDEO -> Icons.Default.Videocam
                    WorkspaceTab.SAMPLER -> Icons.Default.GraphicEq
                    WorkspaceTab.AUTOMIX -> Icons.Default.PlayArrow
                    WorkspaceTab.LIBRARY -> Icons.Default.LibraryMusic
                }
                val accent = when (tab) {
                    WorkspaceTab.VIDEO -> Deck2Coral
                    WorkspaceTab.AUTOMIX -> SyncActiveGreen
                    else -> Deck1Cyan
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) accent.copy(alpha = 0.18f) else ObsidianPanel)
                        .border(1.dp, if (active) accent else HardwareBezel, RoundedCornerShape(8.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("tab_${tab.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (active) accent else InkMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (active) accent else InkSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun BankPill(
    label: String,
    selected: Boolean,
    playingA: Boolean,
    playingB: Boolean,
    colorA: androidx.compose.ui.graphics.Color,
    colorB: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) ObsidianPanel else ObsidianVoid)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (playingA) colorA else colorA.copy(alpha = 0.3f))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) InkPrimary else InkMuted
        )
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (playingB) colorB else colorB.copy(alpha = 0.3f))
        )
    }
}

fun formatShortMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
