package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.DeckFlowDatabase
import com.example.data.local.LibraryRepository
import com.example.ui.components.CenterMixerPanel
import com.example.ui.components.ParallelWaveformStack
import com.example.ui.components.TopMasterBar
import com.example.ui.components.TurntableDeckPanel
import com.example.ui.screens.AutomixScreen
import com.example.ui.screens.CloudLibraryScreen
import com.example.ui.screens.FourDeckGridScreen
import com.example.ui.screens.SamplerLooperScreen
import com.example.ui.screens.VideoStageScreen
import com.example.ui.theme.Deck1Cyan
import com.example.ui.theme.DeckFlowTheme
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.InkPrimary
import com.example.ui.viewmodel.ConsoleUiState
import com.example.ui.viewmodel.DeckBank
import com.example.ui.viewmodel.DjConsoleViewModel
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.WorkspaceTab

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DeckFlowTheme {
                DeckFlowStudioRoot()
            }
        }
    }
}

@Composable
fun DeckFlowStudioRoot() {
    val viewModel: DjConsoleViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = DeckFlowDatabase.getInstance(app)
                DjConsoleViewModel(app, LibraryRepository(db))
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tracksState by viewModel.tracksState.collectAsStateWithLifecycle()
    val playlistsState by viewModel.playlistsState.collectAsStateWithLifecycle()
    val mixesState by viewModel.mixesState.collectAsStateWithLifecycle()

    var pendingImportDeck by remember { mutableIntStateOf(0) }
    var pendingImportIsVideo by remember { mutableStateOf(false) }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalMedia(uri, pendingImportDeck, pendingImportIsVideo)
        }
    }

    if (uiState.activeTab != WorkspaceTab.CONSOLE) {
        BackHandler {
            viewModel.selectTab(WorkspaceTab.CONSOLE)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        TopMasterBar(
            uiState = uiState,
            onSelectTab = viewModel::selectTab,
            onSwitchBank = viewModel::switchBank,
            onToggleQuantize = viewModel::toggleQuantize,
            onToggleRecord = viewModel::toggleRecording
        )

        val bannerMsg = uiState.userBannerMessage
        if (!bannerMsg.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianPanel)
                    .border(1.dp, Deck1Cyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = bannerMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = viewModel::dismissBanner) {
                    Text("OK", color = Deck1Cyan, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (uiState.activeTab) {
                WorkspaceTab.CONSOLE -> {
                    ConsolePerformanceWorkspace(
                        uiState = uiState,
                        viewModel = viewModel,
                        onOpenLibraryForDeck = { deckIdx ->
                            viewModel.setTargetLoadDeck(deckIdx)
                            viewModel.selectTab(WorkspaceTab.LIBRARY)
                        }
                    )
                }

                WorkspaceTab.QUAD -> {
                    FourDeckGridScreen(
                        uiState = uiState,
                        onTogglePlay = viewModel::togglePlay,
                        onCue = viewModel::triggerCue,
                        onSync = viewModel::toggleSync,
                        onSeek = viewModel::seekToMs,
                        onCrossfaderChange = viewModel::setCrossfader,
                        onOpenLibraryForDeck = { deckIdx ->
                            viewModel.setTargetLoadDeck(deckIdx)
                            viewModel.selectTab(WorkspaceTab.LIBRARY)
                        },
                        onFocusDeckInConsole = { deckIdx ->
                            viewModel.switchBank(if (deckIdx < 2) DeckBank.AB else DeckBank.CD)
                            viewModel.selectTab(WorkspaceTab.CONSOLE)
                        },
                        onCycleXfAssign = viewModel::cycleCrossfaderAssign,
                        onCycleCurve = viewModel::cycleCrossfaderCurve,
                        onToggleAutoLoop = viewModel::toggleAutoLoop
                    )
                }

                WorkspaceTab.VIDEO -> {
                    VideoStageScreen(
                        uiState = uiState,
                        videoManager = viewModel.videoManager,
                        onVideoCrossfaderChange = viewModel::setVideoCrossfader,
                        onToggleLinkAudio = viewModel::toggleVideoLinkToAudio,
                        onSelectTransition = viewModel::setVideoTransition,
                        onSelectVideoFx = viewModel::setVideoFx,
                        onOverlayChange = viewModel::setVideoOverlay,
                        onTogglePlay = viewModel::togglePlay,
                        onSync = viewModel::toggleSync,
                        onImportVideo = { deckIdx ->
                            pendingImportDeck = deckIdx
                            pendingImportIsVideo = true
                            documentPickerLauncher.launch(arrayOf("video/*"))
                        }
                    )
                }

                WorkspaceTab.SAMPLER -> {
                    SamplerLooperScreen(
                        uiState = uiState,
                        onTriggerPad = viewModel::triggerSamplerPad,
                        onToggleSequencer = viewModel::toggleSequencer,
                        onToggleSequencerStep = viewModel::toggleSequencerStep
                    )
                }

                WorkspaceTab.AUTOMIX -> {
                    val tracks = (tracksState as? UiState.Success)?.data ?: emptyList()
                    AutomixScreen(
                        uiState = uiState,
                        allTracks = tracks,
                        onToggleAutomix = viewModel::toggleAutomix,
                        onSelectStyle = viewModel::setAutomixStyle,
                        onSelectBars = viewModel::setAutomixBars,
                        onRemoveFromQueue = viewModel::removeFromAutomixQueue,
                        onAddAllToQueue = {
                            tracks.forEach { viewModel.addTrackToAutomixQueue(it.id) }
                        }
                    )
                }

                WorkspaceTab.LIBRARY -> {
                    CloudLibraryScreen(
                        uiState = uiState,
                        tracksState = tracksState,
                        playlistsState = playlistsState,
                        mixesState = mixesState,
                        onLoadToDeck = { d, track ->
                            viewModel.loadTrackOnDeck(d, track)
                            viewModel.switchBank(if (d < 2) DeckBank.AB else DeckBank.CD)
                            viewModel.selectTab(WorkspaceTab.CONSOLE)
                        },
                        onAddToAutomix = viewModel::addTrackToAutomixQueue,
                        onImportAudioOrVideo = { deckIdx ->
                            pendingImportDeck = deckIdx
                            pendingImportIsVideo = false
                            documentPickerLauncher.launch(arrayOf("audio/*", "video/*"))
                        },
                        onDeleteTrack = viewModel::deleteTrack,
                        onCreatePlaylist = viewModel::createPlaylist,
                        onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onDeleteMix = viewModel::deleteMix
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsolePerformanceWorkspace(
    uiState: ConsoleUiState,
    viewModel: DjConsoleViewModel,
    onOpenLibraryForDeck: (Int) -> Unit
) {
    val leftIdx = if (uiState.activeBank == DeckBank.AB) 0 else 2
    val rightIdx = leftIdx + 1
    val leftDeck = uiState.decks[leftIdx]
    val rightDeck = uiState.decks[rightIdx]

    Column(modifier = Modifier.fillMaxSize()) {
        // Parallel Stacked RGB Beatgrid Waveforms
        ParallelWaveformStack(
            leftDeck = leftDeck,
            rightDeck = rightDeck,
            onSeek = viewModel::seekToMs,
            onZoom = viewModel::adjustWaveformZoom
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth >= 720.dp
            if (isWide) {
                // Expanded Tablet/Landscape: 3-column Pro DJ Console [Left Deck | Center Mixer | Right Deck]
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TurntableDeckPanel(
                        deck = leftDeck,
                        isMasterDeck = uiState.masterDeckIndex == leftIdx,
                        onTogglePlay = { viewModel.togglePlay(leftIdx) },
                        onCue = { viewModel.triggerCue(leftIdx) },
                        onSync = { viewModel.toggleSync(leftIdx) },
                        onSetMaster = { viewModel.setMasterDeck(leftIdx) },
                        onToggleSlip = { viewModel.toggleSlipMode(leftIdx) },
                        onBrake = { viewModel.triggerVinylBrake(leftIdx) },
                        onToggleKeyLock = { viewModel.toggleKeyLock(leftIdx) },
                        onScratch = { act, vel -> viewModel.setScratch(leftIdx, act, vel) },
                        onPitchPercentChange = { viewModel.setPitchPercent(leftIdx, it) },
                        onCyclePitchRange = { viewModel.cyclePitchRange(leftIdx) },
                        onPitchBend = { viewModel.setPitchBend(leftIdx, it) },
                        onLoadFromLibrary = { onOpenLibraryForDeck(leftIdx) },
                        onSelectPadMode = { viewModel.setPadMode(leftIdx, it) },
                        onHotCueTap = { viewModel.triggerOrSetHotCue(leftIdx, it) },
                        onHotCueClear = { viewModel.deleteHotCue(leftIdx, it) },
                        onAutoLoop = { viewModel.toggleAutoLoop(leftIdx, it) },
                        onShiftLoop = { viewModel.shiftLoop(leftIdx, it) },
                        onClearLoop = { viewModel.clearLoop(leftIdx) },
                        onSaveLoop = { viewModel.saveCurrentLoop(leftIdx) },
                        onBeatJump = { viewModel.beatJump(leftIdx, it) },
                        onSetFx = { fx, w, x, y -> viewModel.setDeckFx(leftIdx, fx, w, x, y) },
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    )

                    CenterMixerPanel(
                        leftDeck = leftDeck,
                        rightDeck = rightDeck,
                        uiState = uiState,
                        onSetStripMode = viewModel::setStripMode,
                        onSetEq = viewModel::setEq,
                        onToggleEqKill = viewModel::toggleEqKill,
                        onSetStems = viewModel::setStems,
                        onSoloStem = viewModel::soloStem,
                        onSetFilter = viewModel::setFilter,
                        onSetGain = viewModel::setChannelGain,
                        onSetVolume = viewModel::setChannelVolume,
                        onTogglePfl = viewModel::togglePflCue,
                        onCycleXfAssign = viewModel::cycleCrossfaderAssign,
                        onCrossfaderChange = viewModel::setCrossfader,
                        onCycleCurve = viewModel::cycleCrossfaderCurve,
                        onHeadphoneMixChange = viewModel::setHeadphoneMix,
                        onToggleSplitCue = viewModel::toggleSplitCue,
                        modifier = Modifier
                            .weight(0.95f)
                            .verticalScroll(rememberScrollState())
                    )

                    TurntableDeckPanel(
                        deck = rightDeck,
                        isMasterDeck = uiState.masterDeckIndex == rightIdx,
                        onTogglePlay = { viewModel.togglePlay(rightIdx) },
                        onCue = { viewModel.triggerCue(rightIdx) },
                        onSync = { viewModel.toggleSync(rightIdx) },
                        onSetMaster = { viewModel.setMasterDeck(rightIdx) },
                        onToggleSlip = { viewModel.toggleSlipMode(rightIdx) },
                        onBrake = { viewModel.triggerVinylBrake(rightIdx) },
                        onToggleKeyLock = { viewModel.toggleKeyLock(rightIdx) },
                        onScratch = { act, vel -> viewModel.setScratch(rightIdx, act, vel) },
                        onPitchPercentChange = { viewModel.setPitchPercent(rightIdx, it) },
                        onCyclePitchRange = { viewModel.cyclePitchRange(rightIdx) },
                        onPitchBend = { viewModel.setPitchBend(rightIdx, it) },
                        onLoadFromLibrary = { onOpenLibraryForDeck(rightIdx) },
                        onSelectPadMode = { viewModel.setPadMode(rightIdx, it) },
                        onHotCueTap = { viewModel.triggerOrSetHotCue(rightIdx, it) },
                        onHotCueClear = { viewModel.deleteHotCue(rightIdx, it) },
                        onAutoLoop = { viewModel.toggleAutoLoop(rightIdx, it) },
                        onShiftLoop = { viewModel.shiftLoop(rightIdx, it) },
                        onClearLoop = { viewModel.clearLoop(rightIdx) },
                        onSaveLoop = { viewModel.saveCurrentLoop(rightIdx) },
                        onBeatJump = { viewModel.beatJump(rightIdx, it) },
                        onSetFx = { fx, w, x, y -> viewModel.setDeckFx(rightIdx, fx, w, x, y) },
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    )
                }
            } else {
                // Portrait Phone: Dual Decks Top Row + Center Pro Mixer Below
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TurntableDeckPanel(
                            deck = leftDeck,
                            isMasterDeck = uiState.masterDeckIndex == leftIdx,
                            onTogglePlay = { viewModel.togglePlay(leftIdx) },
                            onCue = { viewModel.triggerCue(leftIdx) },
                            onSync = { viewModel.toggleSync(leftIdx) },
                            onSetMaster = { viewModel.setMasterDeck(leftIdx) },
                            onToggleSlip = { viewModel.toggleSlipMode(leftIdx) },
                            onBrake = { viewModel.triggerVinylBrake(leftIdx) },
                            onToggleKeyLock = { viewModel.toggleKeyLock(leftIdx) },
                            onScratch = { act, vel -> viewModel.setScratch(leftIdx, act, vel) },
                            onPitchPercentChange = { viewModel.setPitchPercent(leftIdx, it) },
                            onCyclePitchRange = { viewModel.cyclePitchRange(leftIdx) },
                            onPitchBend = { viewModel.setPitchBend(leftIdx, it) },
                            onLoadFromLibrary = { onOpenLibraryForDeck(leftIdx) },
                            onSelectPadMode = { viewModel.setPadMode(leftIdx, it) },
                            onHotCueTap = { viewModel.triggerOrSetHotCue(leftIdx, it) },
                            onHotCueClear = { viewModel.deleteHotCue(leftIdx, it) },
                            onAutoLoop = { viewModel.toggleAutoLoop(leftIdx, it) },
                            onShiftLoop = { viewModel.shiftLoop(leftIdx, it) },
                            onClearLoop = { viewModel.clearLoop(leftIdx) },
                            onSaveLoop = { viewModel.saveCurrentLoop(leftIdx) },
                            onBeatJump = { viewModel.beatJump(leftIdx, it) },
                            onSetFx = { fx, w, x, y -> viewModel.setDeckFx(leftIdx, fx, w, x, y) },
                            modifier = Modifier.weight(1f)
                        )
                        TurntableDeckPanel(
                            deck = rightDeck,
                            isMasterDeck = uiState.masterDeckIndex == rightIdx,
                            onTogglePlay = { viewModel.togglePlay(rightIdx) },
                            onCue = { viewModel.triggerCue(rightIdx) },
                            onSync = { viewModel.toggleSync(rightIdx) },
                            onSetMaster = { viewModel.setMasterDeck(rightIdx) },
                            onToggleSlip = { viewModel.toggleSlipMode(rightIdx) },
                            onBrake = { viewModel.triggerVinylBrake(rightIdx) },
                            onToggleKeyLock = { viewModel.toggleKeyLock(rightIdx) },
                            onScratch = { act, vel -> viewModel.setScratch(rightIdx, act, vel) },
                            onPitchPercentChange = { viewModel.setPitchPercent(rightIdx, it) },
                            onCyclePitchRange = { viewModel.cyclePitchRange(rightIdx) },
                            onPitchBend = { viewModel.setPitchBend(rightIdx, it) },
                            onLoadFromLibrary = { onOpenLibraryForDeck(rightIdx) },
                            onSelectPadMode = { viewModel.setPadMode(rightIdx, it) },
                            onHotCueTap = { viewModel.triggerOrSetHotCue(rightIdx, it) },
                            onHotCueClear = { viewModel.deleteHotCue(rightIdx, it) },
                            onAutoLoop = { viewModel.toggleAutoLoop(rightIdx, it) },
                            onShiftLoop = { viewModel.shiftLoop(rightIdx, it) },
                            onClearLoop = { viewModel.clearLoop(rightIdx) },
                            onSaveLoop = { viewModel.saveCurrentLoop(rightIdx) },
                            onBeatJump = { viewModel.beatJump(rightIdx, it) },
                            onSetFx = { fx, w, x, y -> viewModel.setDeckFx(rightIdx, fx, w, x, y) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    CenterMixerPanel(
                        leftDeck = leftDeck,
                        rightDeck = rightDeck,
                        uiState = uiState,
                        onSetStripMode = viewModel::setStripMode,
                        onSetEq = viewModel::setEq,
                        onToggleEqKill = viewModel::toggleEqKill,
                        onSetStems = viewModel::setStems,
                        onSoloStem = viewModel::soloStem,
                        onSetFilter = viewModel::setFilter,
                        onSetGain = viewModel::setChannelGain,
                        onSetVolume = viewModel::setChannelVolume,
                        onTogglePfl = viewModel::togglePflCue,
                        onCycleXfAssign = viewModel::cycleCrossfaderAssign,
                        onCrossfaderChange = viewModel::setCrossfader,
                        onCycleCurve = viewModel::cycleCrossfaderCurve,
                        onHeadphoneMixChange = viewModel::setHeadphoneMix,
                        onToggleSplitCue = viewModel::toggleSplitCue,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
