package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.AudioAnalyzer
import com.example.data.model.CloudPlaylist
import com.example.data.model.CloudTrack
import com.example.data.model.RecordedMix
import com.example.data.model.TrackSourceType
import com.example.ui.components.HardwarePillButton
import com.example.ui.components.formatShortMs
import com.example.ui.theme.Deck1Cyan
import com.example.ui.theme.Deck2Coral
import com.example.ui.theme.Deck3Violet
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
import com.example.ui.theme.deckAccentColor
import com.example.ui.viewmodel.ConsoleUiState
import com.example.ui.viewmodel.UiState
import java.util.Locale

@Composable
fun CloudLibraryScreen(
    uiState: ConsoleUiState,
    tracksState: UiState<List<CloudTrack>>,
    playlistsState: UiState<List<CloudPlaylist>>,
    mixesState: UiState<List<RecordedMix>>,
    onLoadToDeck: (deckIndex: Int, CloudTrack) -> Unit,
    onAddToAutomix: (String) -> Unit,
    onImportAudioOrVideo: (targetDeckIndex: Int) -> Unit,
    onDeleteTrack: (String) -> Unit,
    onCreatePlaylist: (name: String, desc: String, trackIds: List<String>, automix: Boolean) -> Unit,
    onAddTrackToPlaylist: (CloudPlaylist, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onDeleteMix: (String) -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Tracks, 1 = Crates, 2 = Mix History
    var searchQuery by remember { mutableStateOf("") }
    var selectedDeckTarget by remember { mutableIntStateOf(uiState.targetLoadDeck) }
    var showCreateCrateDialog by remember { mutableStateOf(false) }

    val masterTrack = uiState.decks.getOrNull(uiState.masterDeckIndex)?.track
    val masterCamelot = masterTrack?.camelotCode ?: ""

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Sub-navigation + Import CTA
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HardwarePillButton("TRACKS", subTab == 0, Deck1Cyan, { subTab = 0 })
                HardwarePillButton("CRATES", subTab == 1, Deck3Violet, { subTab = 1 })
                HardwarePillButton("MIXES", subTab == 2, Deck2Coral, { subTab = 2 })
            }

            Button(
                onClick = { onImportAudioOrVideo(selectedDeckTarget) },
                colors = ButtonDefaults.buttonColors(containerColor = Deck1Cyan, contentColor = ObsidianVoid),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("import_media_button")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = "Import Audio or Video", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("IMPORT", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
            }
        }

        // Analysis status banner
        if (uiState.isAnalyzingImport || !uiState.importStatusMessage.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianPanel)
                    .border(1.dp, Deck1Cyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiState.isAnalyzingImport) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Deck1Cyan, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = uiState.importStatusMessage ?: stringResource(id = R.string.analyzing_track),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkPrimary
                )
            }
        }

        when (subTab) {
            0 -> {
                // Search + Target Deck selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search tracks, key, BPM...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = InkMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Deck1Cyan,
                            unfocusedBorderColor = HardwareBezel,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Import Target:", style = MaterialTheme.typography.labelSmall, color = InkMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (d in 0..3) {
                            HardwarePillButton(
                                text = "D${d + 1}",
                                active = selectedDeckTarget == d,
                                accentColor = deckAccentColor(d),
                                onClick = { selectedDeckTarget = d }
                            )
                        }
                    }
                }

                when (tracksState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Deck1Cyan)
                        }
                    }
                    is UiState.Error -> {
                        Text(tracksState.message, color = MeterClipRed, style = MaterialTheme.typography.bodyMedium)
                    }
                    is UiState.Success -> {
                        val filtered = tracksState.data.filter { t ->
                            searchQuery.isBlank() ||
                                t.title.contains(searchQuery, ignoreCase = true) ||
                                t.artist.contains(searchQuery, ignoreCase = true) ||
                                t.genre.contains(searchQuery, ignoreCase = true) ||
                                t.camelotCode.contains(searchQuery, ignoreCase = true)
                        }
                        val playlists = (playlistsState as? UiState.Success)?.data ?: emptyList()

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.id }) { track ->
                                val harmonicMatch = masterCamelot.isNotBlank() &&
                                    AudioAnalyzer.isHarmonicMatch(masterCamelot, track.camelotCode)
                                CloudTrackCard(
                                    track = track,
                                    harmonicMatch = harmonicMatch,
                                    playlists = playlists,
                                    onLoadToDeck = { d -> onLoadToDeck(d, track) },
                                    onAddToAutomix = { onAddToAutomix(track.id) },
                                    onAddToPlaylist = { p -> onAddTrackToPlaylist(p, track.id) },
                                    onDelete = { onDeleteTrack(track.id) }
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("CRATES & PLAYLISTS", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                    HardwarePillButton("+ NEW CRATE", true, Deck3Violet, { showCreateCrateDialog = true })
                }

                when (playlistsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Deck3Violet)
                    }
                    is UiState.Error -> Text(playlistsState.message, color = MeterClipRed)
                    is UiState.Success -> {
                        val allTracks = (tracksState as? UiState.Success)?.data?.associateBy { it.id } ?: emptyMap()
                        if (playlistsState.data.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.empty_playlist_hint), color = InkMuted)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(playlistsState.data, key = { it.id }) { crate ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ObsidianDeck)
                                            .border(1.dp, HardwareBezel, RoundedCornerShape(10.dp))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(crate.name, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                                Text(
                                                    text = "${crate.trackIds.size} tracks • ${crate.description}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = InkSecondary
                                                )
                                            }
                                            IconButton(onClick = { onDeletePlaylist(crate.id) }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Crate", tint = InkMuted)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            crate.trackIds.mapNotNull { allTracks[it] }.forEach { trk ->
                                                HardwarePillButton(
                                                    text = "${trk.title} (${trk.bpm})",
                                                    active = false,
                                                    accentColor = Deck1Cyan,
                                                    onClick = { onLoadToDeck(selectedDeckTarget, trk) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                Text("RECORDED MIXES", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                when (mixesState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Deck2Coral)
                    }
                    is UiState.Error -> Text(mixesState.message, color = MeterClipRed)
                    is UiState.Success -> {
                        if (mixesState.data.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = stringResource(R.string.empty_mixes_hint),
                                    color = InkMuted,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(mixesState.data, key = { it.id }) { mix ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ObsidianDeck)
                                            .border(1.dp, HardwareBezel, RoundedCornerShape(10.dp))
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(mix.title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                            Text(
                                                text = "${formatShortMs(mix.durationMs)} • ${String.format(Locale.US, "%.1f", mix.averageBpm)} BPM",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Deck2Coral
                                            )
                                            Text(
                                                text = "Tracks: ${mix.trackTitles.joinToString(" -> ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onDeleteMix(mix.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Mix", tint = InkMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateCrateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateCrateDialog = false },
            containerColor = ObsidianDeck,
            title = { Text("Create Crate", color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Crate Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onCreatePlaylist(name, desc, emptyList(), false)
                        showCreateCrateDialog = false
                    }
                }) { Text("CREATE", color = Deck1Cyan) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCrateDialog = false }) { Text("CANCEL", color = InkMuted) }
            }
        )
    }
}

@Composable
private fun CloudTrackCard(
    track: CloudTrack,
    harmonicMatch: Boolean,
    playlists: List<CloudPlaylist>,
    onLoadToDeck: (Int) -> Unit,
    onAddToAutomix: () -> Unit,
    onAddToPlaylist: (CloudPlaylist) -> Unit,
    onDelete: () -> Unit
) {
    val coverRes = if (track.artworkKey == "cover_2") {
        R.drawable.img_vinyl_cover_2_1795787490025
    } else {
        R.drawable.img_vinyl_cover_1_1795787490222
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianDeck)
            .border(
                1.dp,
                if (harmonicMatch) SyncActiveGreen.copy(alpha = 0.65f) else HardwareBezel,
                RoundedCornerShape(10.dp)
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = coverRes),
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track.resolvedSourceType() == TrackSourceType.LOCAL_VIDEO) {
                        Text(
                            text = "VIDEO",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = Deck2Coral,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Deck2Coral.copy(alpha = 0.2f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    } else if (track.resolvedSourceType() == TrackSourceType.BUILTIN_STEM) {
                        Text(
                            text = "4-STEM",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = Deck1Cyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Deck1Cyan.copy(alpha = 0.16f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = "${track.artist} • ${track.genre} • ${formatShortMs(track.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = String.format(Locale.US, "%.1f BPM", track.bpm),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Deck1Cyan
                    )
                    Text(
                        text = "${track.camelotCode} (${track.musicalKey})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (harmonicMatch) SyncActiveGreen else LoopGold
                    )
                    if (harmonicMatch) {
                        Text(
                            text = "KEY MATCH",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = SyncActiveGreen
                        )
                    }
                }
            }
            if (track.resolvedSourceType() != TrackSourceType.BUILTIN_STEM) {
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Track", tint = InkMuted, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Load to Deck 1..4 + Queue Automix + Add to Crate
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (d in 0..3) {
                HardwarePillButton(
                    text = "LOAD D${d + 1}",
                    active = false,
                    accentColor = deckAccentColor(d),
                    onClick = { onLoadToDeck(d) }
                )
            }
            HardwarePillButton("+ QUEUE", false, SyncActiveGreen, onAddToAutomix)
            playlists.firstOrNull()?.let { firstCrate ->
                HardwarePillButton("+ ${firstCrate.name.take(10).uppercase()}", false, Deck3Violet, { onAddToPlaylist(firstCrate) })
            }
        }
    }
}
