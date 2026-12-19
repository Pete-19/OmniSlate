package com.omnislate.app

import android.content.res.Configuration
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.ViewModelProvider
import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.formatMatchTimer
import com.omnislate.app.ui.AppDestination
import com.omnislate.app.ui.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class NavigationTest {
    @get:Rule(order = 0)
    val catalog = PracticeCatalogRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun openHome(): MainViewModel {
        val model = compose.runOnUiThread { ViewModelProvider(compose.activity)[MainViewModel::class.java] }
        compose.waitUntil(timeoutMillis = 15_000) { !model.decks.isStartupDeckLoading.value }
        compose.waitForIdle()
        if (compose.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Skip").performClick()
        }
        return model
    }

    @Test
    fun homeDeckStudioAndLobbyShareTheSameDraft() {
        val model = openHome()
        compose.onNodeWithContentDescription("Cards & DB", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Cards & Deck Studio").assertIsDisplayed()
        compose.runOnIdle { model.decks.editor.startNewBlankDeckInEditor("Navigation test") }
        compose.onNodeWithContentDescription("Multiplayer", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Multiplayer Lobby").assertIsDisplayed()
        compose.onNodeWithContentDescription("Play & Decks", useUnmergedTree = true).performClick()
        compose.onNodeWithText("OmniSlate").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals("Navigation test", model.decks.editor.deckEditorName.value)
        }
    }

    private fun waitForLandscape() {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        }
        compose.waitForIdle()
    }

    @Test
    fun practiceUsesTabletopGesturesWithoutReplacingTheDeckOrGame() {
        val model = openHome()
        val settings = model.settings.appSettings.value
        val board = model.session.board.current
        val saves = model.session.board.savedMatches.value
        val lobbyLife = if (settings.defaultStartingLife == 20) 40 else 20
        compose.runOnIdle {
            model.settings.updateAppSettings { it.copy(hasCompletedPractice = false) }
            model.session.lobby.startingLife = lobbyLife
            model.decks.editor.startNewBlankDeckInEditor("Unfinished draft")
        }
        compose.onNodeWithContentDescription("Controls & Help").performClick()
        compose.onNodeWithText("Practice controls").performClick()
        waitForLandscape()
        compose.onNodeWithText("Card gestures").performClick()
        compose.onNodeWithContentDescription("Draw one").performTouchInput { doubleClick() }
        compose.onNodeWithContentDescription("Play card").performTouchInput { swipeUp() }
        compose.onNodeWithContentDescription("Tap Plains").performTouchInput { click() }
        compose.onNodeWithContentDescription("Undo tap").performTouchInput { click() }
        compose.onNodeWithContentDescription("Pass turn").performTouchInput { click() }
        compose.onNodeWithText("Topic complete").assertIsDisplayed()
        compose.onNodeWithText("Repeat").performClick()
        compose.onNodeWithText("Draw a card").assertIsDisplayed()
        compose.onNodeWithContentDescription("Exit practice").performClick()
        compose.onNodeWithText("OmniSlate").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(AppDestination.HOME, model.session.currentDestination.value)
            assertEquals("Unfinished draft", model.decks.editor.deckEditorName.value)
            assertEquals(board, model.session.board.current)
            assertEquals(saves, model.session.board.savedMatches.value)
            assertEquals(lobbyLife, model.session.lobby.startingLife)
            assertEquals(settings.hasStartedFirstMatch, model.settings.appSettings.value.hasStartedFirstMatch)
            assertEquals(true, model.settings.appSettings.value.hasCompletedPractice)
            model.settings.updateAppSettings { it.copy(hasCompletedPractice = settings.hasCompletedPractice) }
        }
    }

    @Test
    fun quickTourCanStartAndLeavePracticeBeforeCompletion() {
        val model = openHome()
        val completed = model.settings.appSettings.value.hasCompletedPractice
        compose.onNodeWithContentDescription("Controls & Help").performClick()
        compose.onNodeWithText("Replay Quick Tour").performClick()
        compose.onNodeWithText("Practice controls").performClick()
        waitForLandscape()
        compose.onNodeWithText("Card gestures").performClick()
        compose.onNodeWithContentDescription("Draw one").performTouchInput { click() }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Draw one").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Draw one").performClick()
        compose.onNodeWithText("Play a land").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        waitForLandscape()
        compose.onNodeWithText("Play a land").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("OmniSlate").assertIsDisplayed()
        assertEquals(completed, model.settings.appSettings.value.hasCompletedPractice)
    }

    private fun tapControl(label: String) {
        // A newly selected topic places its touch targets after the board has laid out.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes()
                .singleOrNull()?.boundsInRoot?.isEmpty == false
        }
        compose.onNodeWithContentDescription(label).assertIsDisplayed().performTouchInput { click() }
    }

    private fun castFromHand(spell: String) {
        tapControl("Tap Plains")
        tapControl("Add white mana")
        tapControl("Expand hand")
        compose.onNodeWithContentDescription("Cast $spell").performTouchInput { swipeUp() }
        tapControl("Spend white mana")
        tapControl("Resolve top spell")
    }

    @Test
    fun practiceWaitsForTheCompleteCatalogAndOpensAfterImport() {
        val model = openHome()
        catalog.clear()
        compose.onNodeWithContentDescription("Practice controls").performClick()
        compose.onNodeWithText("Practice needs the card database").assertIsDisplayed()
        compose.onNodeWithText("Back to home").performClick()
        compose.onNodeWithText("OmniSlate").assertIsDisplayed()
        catalog.importCards(limit = 5)
        compose.onNodeWithContentDescription("Controls & Help").performClick()
        compose.onNodeWithText("Practice controls").performClick()
        compose.onNodeWithText("Practice needs the card database").assertIsDisplayed()
        assertEquals(Configuration.ORIENTATION_PORTRAIT, compose.activity.resources.configuration.orientation)
        catalog.importCards()
        waitForLandscape()
        compose.onNodeWithText("Card gestures").assertIsDisplayed()
        compose.onNodeWithContentDescription("Exit practice").performClick()
        compose.onNodeWithText("OmniSlate").assertIsDisplayed()
        assertEquals(AppDestination.HOME, model.session.currentDestination.value)
    }

    @Test
    fun topicsCanBeSelectedIndependentlyReplayedAndChangedMidway() {
        val model = openHome()
        val before = model.settings.appSettings.value
        val board = model.session.board.current
        val saves = model.session.board.savedMatches.value
        try {
            compose.onNodeWithContentDescription("Practice controls").performClick()
            waitForLandscape()
            compose.onNodeWithText("Mana & stack").performClick()
            castFromHand("Mana Tithe")
            tapControl("Counter top spell")
            compose.onNodeWithText("Topic complete").assertIsDisplayed()
            compose.onNodeWithText("Repeat").performClick()
            castFromHand("Healing Salve")
            compose.activityRule.scenario.recreate()
            waitForLandscape()
            tapControl("Resolve top spell")
            compose.onNodeWithText("Topic complete").assertIsDisplayed()
            compose.onNodeWithText("Topics").performClick()
            compose.onNodeWithText("Phases & targeting").performClick()
            tapControl("Choose attackers")
            tapControl("Tap Wild Griffin")
            val attacker = compose.onNodeWithContentDescription("Aim Wild Griffin")
            val target = compose.onNodeWithContentDescription("Target opponent").fetchSemanticsNode().boundsInRoot.center
            val destination = target - attacker.fetchSemanticsNode().boundsInRoot.topLeft
            attacker.performTouchInput { swipe(center, destination, durationMillis = 450L) }
            tapControl("Clear arrows")
            tapControl("Combat damage")
            compose.onNodeWithText("Topic complete").assertIsDisplayed()
            compose.onNodeWithText("Repeat").performClick()
            tapControl("Choose attackers")
            compose.onNodeWithText("Topics").performClick()
            compose.onNodeWithText("Life totals").performClick()
            tapControl("Gain one life")
            tapControl("Lose one life")
            tapControl("Lower opponent life")
            compose.onNodeWithText("Done").performClick()
            compose.onNodeWithText("OmniSlate").assertIsDisplayed()
            compose.runOnIdle {
                assertEquals(true, model.settings.appSettings.value.hasCompletedPractice)
                assertEquals(board, model.session.board.current)
                assertEquals(saves, model.session.board.savedMatches.value)
                assertEquals(before.hasStartedFirstMatch, model.settings.appSettings.value.hasStartedFirstMatch)
            }
        } finally {
            compose.runOnUiThread {
                model.settings.updateAppSettings { it.copy(hasCompletedPractice = before.hasCompletedPractice) }
            }
        }
    }

    @Test
    fun readCardsAndAccessibleActionsWorkFromTheSelectedTopic() {
        openHome()
        compose.onNodeWithContentDescription("Controls & Help").performClick()
        compose.onNodeWithText("Practice controls").performClick()
        waitForLandscape()
        compose.onNodeWithText("Phases & targeting").performClick()
        compose.onNodeWithContentDescription("Read cards").performClick()
        compose.onAllNodesWithText("Wild Griffin")[0].assertIsDisplayed()
        compose.onNodeWithText("Flying").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("Tap ATK", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose attackers").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithContentDescription("Tap Wild Griffin").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithContentDescription("Target opponent").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithContentDescription("Clear arrows").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Jump to damage").assertIsDisplayed()
        compose.onNodeWithContentDescription("Exit practice").performClick()
        compose.onNodeWithText("OmniSlate").assertIsDisplayed()
    }

    @Test
    fun threeSeatPracticeMatchCanUndoAndResume() {
        // Solo play replaces the existing solo save. Only use a clean test installation.
        val saves = compose.activity.filesDir.resolve("saves")
        assumeTrue(!saves.exists() || saves.listFiles()?.isEmpty() == true)
        val model = openHome()
        val session = model.session
        val board = session.board
        val playerId = MainViewModel.LOCAL_PLAYER_ID
        val matchId = MainViewModel.GOLDFISH_MATCH_ID
        compose.runOnIdle {
            model.decks.onDeckInputChange("30 Island")
            session.startNewGoldfishMatch(startingLife = 40, playerCount = 3)
        }
        compose.waitUntil(timeoutMillis = 15_000) { session.currentDestination.value == AppDestination.TABLETOP }
        compose.onNodeWithText("LIBRARY").assertIsDisplayed()
        val original = requireNotNull(board.activeMatchState.value)
        val before = board.matchElapsedSeconds.value
        compose.waitUntil(timeoutMillis = 4_000) { board.matchElapsedSeconds.value > before }
        compose.runOnIdle {
            assertSame(original, board.activeMatchState.value)
            assertTrue(requireNotNull(board.current).elapsedMatchSeconds > before)
            assertEquals(3, board.current?.players?.size)
            board.dispatchAction(GameAction.UpdateLife(playerId, -3))
            assertEquals(37, board.current?.playerById(playerId)?.life)
            board.undoLastAction()
            assertEquals(40, board.current?.playerById(playerId)?.life)
            board.syncElapsedTime(80L)
        }
        val afterUndo = board.activeMatchState.value
        compose.waitUntil(timeoutMillis = 4_000) { board.matchElapsedSeconds.value >= 80L }
        compose.waitUntil(timeoutMillis = 4_000) {
            val label = formatMatchTimer(board.matchElapsedSeconds.value)
            compose.onAllNodesWithText(label, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.runOnIdle {
            assertSame(afterUndo, board.activeMatchState.value)
            session.navigateTo(AppDestination.HOME)
        }
        compose.onNodeWithText("OmniSlate").assertIsDisplayed()
        compose.waitUntil(timeoutMillis = 10_000) {
            board.savedMatches.value.any { it.matchId == matchId && it.stateVersion == board.current?.stateVersion }
        }
        // Exercise the tutorial with a resumable solo match already on disk.
        val savedVersion = board.current?.stateVersion
        compose.onNodeWithContentDescription("Controls & Help").performClick()
        compose.onNodeWithText("Practice controls").performClick()
        waitForLandscape()
        compose.onNodeWithText("Card gestures").performClick()
        compose.onNodeWithContentDescription("Draw one").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("Play a land").assertIsDisplayed()
        compose.onNodeWithContentDescription("Exit practice").performClick()
        compose.onNodeWithText("OmniSlate").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(savedVersion, board.current?.stateVersion)
            session.resumeMatch(matchId)
        }
        compose.waitUntil(timeoutMillis = 10_000) { session.currentDestination.value == AppDestination.TABLETOP }
        compose.onNodeWithText("LIBRARY").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(40, board.current?.playerById(playerId)?.life)
            assertTrue(board.matchElapsedSeconds.value >= 80L)
            session.navigateTo(AppDestination.HOME)
        }
        compose.onNodeWithText("OmniSlate").assertIsDisplayed()
        compose.runOnIdle { board.deleteSavedMatch(matchId) }
        compose.waitUntil(timeoutMillis = 10_000) { board.savedMatches.value.isEmpty() }
    }
}
