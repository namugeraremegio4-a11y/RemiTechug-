package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.example.audio.AudioDspEngine
import com.example.audio.CrossfaderAssign
import com.example.audio.CrossfaderCurve
import com.example.data.model.CloudTrack
import com.example.ui.screens.FourDeckGridScreen
import com.example.ui.theme.DeckFlowTheme
import com.example.ui.viewmodel.ConsoleUiState
import com.example.ui.viewmodel.DeckUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FourDeckGridTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun fourDeckGrid_displaysAllFourDecksAndTogglesPlayPause() {
        val toggledDecks = mutableListOf<Int>()
        val decks = listOf(
            DeckUiState(0, track = CloudTrack(id = "1", title = "Neon Horizon", artist = "Kora", bpm = 126.0), isPlaying = true),
            DeckUiState(1, track = CloudTrack(id = "2", title = "Velvet Tide", artist = "Solstice", bpm = 124.0), isPlaying = false),
            DeckUiState(2, track = CloudTrack(id = "3", title = "Solar Flare", artist = "Vespera", bpm = 122.0), isPlaying = false),
            DeckUiState(3, track = null, isPlaying = false)
        )

        composeRule.setContent {
            DeckFlowTheme {
                FourDeckGridScreen(
                    uiState = ConsoleUiState(decks = decks),
                    onTogglePlay = { toggledDecks.add(it) },
                    onCue = {},
                    onSync = {},
                    onSeek = { _, _ -> },
                    onCrossfaderChange = {},
                    onOpenLibraryForDeck = {},
                    onFocusDeckInConsole = {}
                )
            }
        }

        composeRule.onNodeWithTag("quad_deck_grid").assertIsDisplayed()
        for (i in 0..3) {
            composeRule.onNodeWithTag("quad_deck_card_$i").assertExists()
            composeRule.onNodeWithTag("quad_waveform_deck_$i").assertExists()
            composeRule.onNodeWithTag("quad_play_deck_$i").assertExists()
        }
        composeRule.onNodeWithTag("quad_deck_card_0").assertIsDisplayed()
        composeRule.onNodeWithText("Neon Horizon").assertExists()
        composeRule.onNodeWithText("Velvet Tide").assertExists()
        composeRule.onNodeWithText("Solar Flare").assertExists()
        composeRule.onNodeWithText("Empty Deck").assertExists()

        composeRule.onNodeWithTag("quad_play_deck_2").performClick()
        assertEquals(listOf(2), toggledDecks)
    }

    @Test
    fun fourDeckGrid_horizontalCrossfaderSliderAdjustsPairVolumes() {
        var crossfaderState by mutableFloatStateOf(0.5f)
        val cycledAssignDecks = mutableListOf<Int>()
        var curveClicks = 0

        val decks = listOf(
            DeckUiState(0, volumeFader = 1f, crossfaderAssign = CrossfaderAssign.A),
            DeckUiState(1, volumeFader = 1f, crossfaderAssign = CrossfaderAssign.B),
            DeckUiState(2, volumeFader = 1f, crossfaderAssign = CrossfaderAssign.A),
            DeckUiState(3, volumeFader = 1f, crossfaderAssign = CrossfaderAssign.B)
        )

        composeRule.setContent {
            DeckFlowTheme {
                FourDeckGridScreen(
                    uiState = ConsoleUiState(
                        decks = decks,
                        crossfader = crossfaderState,
                        crossfaderCurve = CrossfaderCurve.CONSTANT_POWER
                    ),
                    onTogglePlay = {},
                    onCue = {},
                    onSync = {},
                    onSeek = { _, _ -> },
                    onCrossfaderChange = { crossfaderState = it },
                    onOpenLibraryForDeck = {},
                    onFocusDeckInConsole = {},
                    onCycleXfAssign = { cycledAssignDecks.add(it) },
                    onCycleCurve = { curveClicks++ }
                )
            }
        }

        // Slide crossfader full left (Pair A = 100%, Pair B = 0%)
        composeRule.onNodeWithTag("quad_crossfader")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        composeRule.waitForIdle()
        assertEquals(0f, crossfaderState, 0.01f)
        composeRule.onNodeWithTag("quad_pair_a_gain").assertTextEquals("100%")
        composeRule.onNodeWithTag("quad_pair_b_gain").assertTextEquals("0%")
        composeRule.onNodeWithTag("quad_output_level_0").assertTextEquals("100%")
        composeRule.onNodeWithTag("quad_output_level_2").assertTextEquals("100%")
        composeRule.onNodeWithTag("quad_output_level_1").assertTextEquals("0%")
        composeRule.onNodeWithTag("quad_output_level_3").assertTextEquals("0%")

        // Slide crossfader full right (Pair A = 0%, Pair B = 100%)
        composeRule.onNodeWithTag("quad_crossfader")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        composeRule.waitForIdle()
        assertEquals(1f, crossfaderState, 0.01f)
        composeRule.onNodeWithTag("quad_pair_a_gain").assertTextEquals("0%")
        composeRule.onNodeWithTag("quad_pair_b_gain").assertTextEquals("100%")
        composeRule.onNodeWithTag("quad_output_level_0").assertTextEquals("0%")
        composeRule.onNodeWithTag("quad_output_level_1").assertTextEquals("100%")
        composeRule.onNodeWithTag("quad_output_level_2").assertTextEquals("0%")
        composeRule.onNodeWithTag("quad_output_level_3").assertTextEquals("100%")

        // Tap 50/50 center reset
        composeRule.onNodeWithTag("quad_crossfader_center").performClick()
        composeRule.waitForIdle()
        assertEquals(0.5f, crossfaderState, 0.01f)
        composeRule.onNodeWithTag("quad_pair_a_gain").assertTextEquals("71%")
        composeRule.onNodeWithTag("quad_pair_b_gain").assertTextEquals("71%")

        // Verify XF assign chip and curve toggle callbacks
        composeRule.onNodeWithTag("quad_xf_assign_0").performClick()
        composeRule.onNodeWithTag("quad_crossfader_curve").performClick()
        assertEquals(listOf(0), cycledAssignDecks)
        assertEquals(1, curveClicks)
    }

    @Test
    fun fourDeckGrid_autoLoopModule_togglesLoops() {
        val loopRequests = mutableListOf<Pair<Int, Double>>()
        val decks = listOf(
            DeckUiState(0, loopActive = true, loopBeats = 4.0),
            DeckUiState(1, loopActive = false),
            DeckUiState(2, loopActive = false),
            DeckUiState(3, loopActive = false)
        )

        composeRule.setContent {
            DeckFlowTheme {
                FourDeckGridScreen(
                    uiState = ConsoleUiState(decks = decks),
                    onTogglePlay = {},
                    onCue = {},
                    onSync = {},
                    onSeek = { _, _ -> },
                    onCrossfaderChange = {},
                    onOpenLibraryForDeck = {},
                    onFocusDeckInConsole = {},
                    onToggleAutoLoop = { d, b -> loopRequests.add(d to b) }
                )
            }
        }

        // Verify loop buttons exist for all 4 decks
        val sizes = listOf("1/4", "1/2", "1", "2", "4", "8")
        for (deckIdx in 0..3) {
            composeRule.onNodeWithTag("deck_${deckIdx}_loop_status_btn").assertExists()
            for (label in sizes) {
                composeRule.onNodeWithTag("deck_${deckIdx}_loop_btn_$label").assertExists()
            }
        }

        // Tap Deck 0 2-beat loop button
        composeRule.onNodeWithTag("deck_0_loop_btn_2").performClick()
        // Tap Deck 1 1/2-beat loop button
        composeRule.onNodeWithTag("deck_1_loop_btn_1/2").performClick()
        // Tap Deck 3 8-beat loop button
        composeRule.onNodeWithTag("deck_3_loop_btn_8").performClick()

        assertEquals(
            listOf(
                0 to 2.0,
                1 to 0.5,
                3 to 8.0
            ),
            loopRequests
        )
    }

    @Test
    fun crossfaderCurves_computeExpectedPairGains() {
        val (linA, linB) = AudioDspEngine.computeCrossfaderGains(0.25f, CrossfaderCurve.SMOOTH)
        assertEquals(0.75f, linA, 0.001f)
        assertEquals(0.25f, linB, 0.001f)

        val (cutA, cutB) = AudioDspEngine.computeCrossfaderGains(0.5f, CrossfaderCurve.SHARP_CUT)
        assertEquals(1f, cutA, 0.001f)
        assertEquals(1f, cutB, 0.001f)

        val (pwrA, pwrB) = AudioDspEngine.computeCrossfaderGains(0.5f, CrossfaderCurve.CONSTANT_POWER)
        assertTrue(pwrA > 0.7f && pwrB > 0.7f)
    }
}
