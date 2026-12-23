/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ConsoleTest {

    @Test
    fun problemsErrorsAndWhatTheGameLogsOpenTheConsoleButBuildChatterDoesnt() {
        assertEquals(
            listOf(true, true, true, true, false, false),
            listOf(
                ConsoleEntry.Problem("Unresolved reference", location = null),
                ConsoleEntry.Log("Score: 3", source = "Paddle", isImportant = true),
                ConsoleEntry.SessionFailure("The game stopped"),
                ConsoleEntry.Status(WorkspaceStatus.BUILT, isError = true),
                ConsoleEntry.Status(WorkspaceStatus.BUILT),
                ConsoleEntry.BuildOutput("> Task :compileKotlinDesktop"),
            ).map { it.opensConsole },
        )
    }

    @Test
    fun theListFollowsNewLinesOnceFullUntilTheUserScrollsAway() = uiTest {
        var lines by mutableStateOf(ConsoleLines())
        var count = 0L
        fun add(number: Int) {
            count++
            val first = maxOf(0, number - CAPACITY + 1)
            lines = ConsoleLines(count, (first..number).map { ConsoleEntry.BuildOutput("Line $it") }, firstNumber = first.toLong())
        }
        showing {
            Console(lines = lines, isExpanded = true, onExpandedChange = {}, onClear = {}, listHeight = 200.dp)
        }
        (0..CAPACITY + 10).forEach { add(it) }
        waitForIdle()
        onNodeWithText("Line ${CAPACITY + 10}").assertIsDisplayed()
        add(CAPACITY + 11)
        waitForIdle()
        onNodeWithText("Line ${CAPACITY + 11}").assertIsDisplayed()
        onNode(hasScrollAction()).performScrollToIndex(0)
        waitForIdle()
        add(CAPACITY + 12)
        waitForIdle()
        onNodeWithText("Line ${CAPACITY + 12}").assertDoesNotExist()
        onNodeWithText("Line 13").assertIsDisplayed()
    }

    @Test
    fun theLineSayingTheDesktopGameWaitsOffersToRunItToo() = uiTest {
        var runs = 0
        val waiting = ConsoleEntry.Status(WorkspaceStatus.GAME_WAITING_FOR_APPROVAL)
        showing {
            Console(lines = ConsoleLines(1, listOf(waiting)), isExpanded = true, onExpandedChange = {}, onClear = {}, listHeight = 200.dp, actionOf = waitingGameActionOf(isGameWaiting = true) { runs++ })
        }
        saveSnapshot("console-game-waiting")
        onNodeWithText("Run it").performClick()
        assertEquals(1, runs)
    }

    @Test
    fun theLineSayingTheWebGameWaitsOffersToRunItWhileItDoes() = uiTest {
        var runs = 0
        val waiting = ConsoleEntry.Status(WorkspaceStatus.WEB_GAME_WAITING_FOR_APPROVAL)
        val other = ConsoleEntry.Status(WorkspaceStatus.WEB_GAME_RELOADED)
        assertNull(waitingGameActionOf(isGameWaiting = false) {}(waiting))
        assertNull(waitingGameActionOf(isGameWaiting = true) {}(other))
        assertNotNull(waitingGameActionOf(isGameWaiting = true) {}(ConsoleEntry.Status(WorkspaceStatus.GAME_START_WAITING)))
        showing {
            Console(lines = ConsoleLines(1, listOf(other, waiting)), isExpanded = true, onExpandedChange = {}, onClear = {}, listHeight = 200.dp, actionOf = waitingGameActionOf(isGameWaiting = true) { runs++ })
        }
        saveSnapshot("console-web-game-waiting")
        onNodeWithText("Run it").performClick()
        assertEquals(1, runs)
    }

    @Test
    fun theHeaderOffersToRunTheChangedCodeForAsLongAsItWaitsWhereverItsLineScrolled() = uiTest(width = 800) {
        var runs = 0
        var isWaiting by mutableStateOf(true)
        var isExpanded by mutableStateOf(true)
        val runChangedCode: () -> Unit = { runs++ }
        val entries = listOf(ConsoleEntry.Status(WorkspaceStatus.GAME_WAITING_FOR_APPROVAL)) + (1..40).map { ConsoleEntry.Log("Score: $it", source = "Paddle", isImportant = true) }
        showing {
            Console(
                lines = ConsoleLines(1, entries),
                isExpanded = isExpanded,
                onExpandedChange = { isExpanded = it },
                onClear = {},
                listHeight = 200.dp,
                actionOf = waitingGameActionOf(isWaiting) {},
                onRunChangedCode = runChangedCode.takeIf { isWaiting },
            )
        }
        waitForIdle()
        onNodeWithText("Run it").assertDoesNotExist()
        saveSnapshot("console-header-game-waiting")
        onNodeWithText("Run the changed code").performClick()
        assertEquals(1, runs)
        isExpanded = false
        waitForIdle()
        saveSnapshot("console-header-game-waiting-collapsed")
        onNodeWithText("Run the changed code").performClick()
        assertEquals(2, runs)
        isWaiting = false
        waitForIdle()
        onNodeWithText("Run the changed code").assertDoesNotExist()
    }

    @Test
    fun aNarrowHeaderOffersToRunTheChangedCodeWithAnIcon() = uiTest(width = 320) {
        var runs = 0
        showing {
            Console(
                lines = ConsoleLines(1, listOf(ConsoleEntry.Status(WorkspaceStatus.GAME_WAITING_FOR_APPROVAL))),
                isExpanded = false,
                onExpandedChange = {},
                onClear = {},
                listHeight = 200.dp,
                onRunChangedCode = { runs++ },
            )
        }
        saveSnapshot("console-header-game-waiting-narrow")
        onNodeWithText("Run the changed code").assertDoesNotExist()
        onNodeWithContentDescription("Run the changed code").performClick()
        assertEquals(1, runs)
        onNodeWithContentDescription("Copy all").assertIsDisplayed()
        onNodeWithContentDescription("Show the console").assertIsDisplayed()
    }

    @Test
    fun copyAllCopiesLinesScrolledOutOfView() = uiTest {
        val copied = mutableListOf<String>()
        val entries = listOf(ConsoleEntry.Status(WorkspaceStatus.BUILT, arguments = listOf("2.5")), ConsoleEntry.Problem("Unresolved reference: speed", location = "Ball.kt:12")) +
            (1..40).map { ConsoleEntry.BuildOutput("Line $it") } +
            ConsoleEntry.Log("Score: 3", source = "Paddle", isImportant = true)
        showing {
            Console(lines = ConsoleLines(1, entries), isExpanded = true, onExpandedChange = {}, onClear = {}, listHeight = 200.dp, onCopy = { copied += it })
        }
        waitForIdle()
        onNodeWithText("Line 1").assertDoesNotExist()
        saveSnapshot("console-copy-all")
        onNodeWithContentDescription("Copy all").performClick()
        waitForIdle()
        val lines = copied.single().lines()
        assertEquals(listOf("Built in 2.5 seconds.", "Ball.kt:12: Unresolved reference: speed", "Line 1"), lines.take(3))
        assertEquals(listOf("Line 40", "Paddle: Score: 3"), lines.takeLast(2))
        assertEquals(entries.size, lines.size)
    }

    @Test
    fun copyLineCopiesOnlyThatLineAndAMenuStaysOpenWhileNewLinesScrollItAway() = uiTest {
        val copied = mutableListOf<String>()
        var entries by mutableStateOf((1..3).map { ConsoleEntry.BuildOutput("Line $it") })
        showing {
            Console(lines = ConsoleLines(entries.size.toLong(), entries), isExpanded = true, onExpandedChange = {}, onClear = {}, listHeight = 200.dp, onCopy = { copied += it })
        }
        onNodeWithText("Line 2").performMouseInput { rightClick() }
        waitForIdle()
        saveSnapshot("console-line-menu")
        entries = (1..40).map { ConsoleEntry.BuildOutput("Line $it") }
        waitForIdle()
        onNodeWithText("Line 2").assertDoesNotExist()
        onNodeWithText("Copy line").performClick()
        waitForIdle()
        assertEquals(listOf("Line 2"), copied)
        onNodeWithText("Copy line").assertDoesNotExist()
    }

    @Test
    fun aRightClickOpensOnlyTheConsolesMenuWhichHasNoLineToCopyBelowTheLastOne() = uiTest {
        showing {
            Console(lines = ConsoleLines(1, listOf(ConsoleEntry.BuildOutput("Line 1"))), isExpanded = true, onExpandedChange = {}, onClear = {}, listHeight = 200.dp, onCopy = {})
        }
        onNodeWithText("Line 1").performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("Copy line").assertIsDisplayed()
        onNodeWithText("Copy all").assertIsDisplayed()
        listOf("Copy", "Select all", "Select All").forEach { onNodeWithText(it).assertDoesNotExist() }
        onNodeWithText("Copy all").performClick()
        waitForIdle()
        onNode(hasScrollAction()).performMouseInput { rightClick(bottomCenter - Offset(0f, 5f)) }
        waitForIdle()
        onNodeWithText("Copy all").assertIsDisplayed()
        onNodeWithText("Copy line").assertDoesNotExist()
    }

    @Test
    fun aProblemsLocationIsALinkAndItsMenuAsksTheAssistant() = uiTest {
        val done = mutableListOf<String>()
        val problem = ConsoleEntry.Problem("Unresolved reference: speed", location = "src/Ball.kt:3:5", path = "src/Ball.kt", line = 3, column = 5)
        val somewhere = ConsoleEntry.Problem("The build is broken", location = null)
        showing {
            Console(
                lines = ConsoleLines(1, listOf(problem, somewhere)),
                isExpanded = true,
                onExpandedChange = {},
                onClear = {},
                listHeight = 200.dp,
                problemActions = ConsoleProblemActions(onOpen = { done += "open ${it.path}" }, onAskToFix = { done += "ask about ${it.message}" }),
            )
        }
        val line = onNodeWithText("src/Ball.kt:3:5: Unresolved reference: speed")
        line.performMouseInput { click(Offset(10f, 5f)) }
        assertEquals(listOf("open src/Ball.kt"), done)
        line.performMouseInput { click(centerRight - Offset(5f, 0f)) }
        assertEquals(1, done.size, "only the location is a link")
        line.performMouseInput { rightClick(Offset(10f, 5f)) }
        waitForIdle()
        saveSnapshot("console-problem-menu")
        onNodeWithText("Copy line").assertIsDisplayed()
        onNodeWithText("Ask the assistant to fix this").performClick()
        waitForIdle()
        onNodeWithText("The build is broken").performMouseInput { rightClick() }
        onNodeWithText("Ask the assistant to fix this").performClick()
        assertEquals(listOf("open src/Ball.kt", "ask about Unresolved reference: speed", "ask about The build is broken"), done)
    }

    @Test
    fun everyLineSayingWhatWentWrongOffersToAskTheAssistantAtItsEnd() = uiTest {
        val asked = mutableListOf<String>()
        val entries = listOf(
            ConsoleEntry.Problem("Unresolved reference: speed, and a message long enough to go on in the next line of the console", location = null),
            ConsoleEntry.BuildOutput("FAILURE"),
            ConsoleEntry.SessionFailure("The game has no main function"),
        )
        showing {
            Console(
                lines = ConsoleLines(1, entries),
                isExpanded = true,
                onExpandedChange = {},
                onClear = {},
                listHeight = 200.dp,
                problemActions = ConsoleProblemActions(onOpen = {}, onAskToFix = { asked += it.message }),
            )
        }
        saveSnapshot("console-ask-assistant")
        onAllNodesWithText("Ask the assistant").assertCountEquals(2)
        val message = onNodeWithText("Unresolved reference", substring = true).fetchSemanticsNode().boundsInRoot
        val link = onAllNodesWithText("Ask the assistant")[0].fetchSemanticsNode().boundsInRoot
        assertTrue(message.right <= link.left && link.top == message.top, "The link is beside the first line of $message: $link")
        onAllNodesWithText("Ask the assistant")[0].performClick()
        onAllNodesWithText("Ask the assistant")[1].performClick()
        assertEquals(entries.filterIsInstance<ConsoleEntry.Failing>().map { it.message }, asked)
    }

    private fun aFailedBuild(problemCount: Int, chatterCount: Int): ConsoleLines {
        val problems = (1..problemCount).map { ConsoleEntry.Problem("Unresolved reference: speed$it", location = null) }
        return ConsoleLines(
            revision = 1,
            entries = listOf(ConsoleEntry.Status(WorkspaceStatus.BUILDING)) + problems + (1..chatterCount).map { ConsoleEntry.BuildOutput("Line $it") },
            firstNumber = 100,
            latestProblem = problems.last(),
            problemCount = problemCount,
            firstProblem = problems.first(),
            firstProblemNumber = 101,
        )
    }

    private fun recordingProblemActions(done: MutableList<String>) = ConsoleProblemActions(
        onOpen = {},
        onAskToFix = { done += "one: ${it.message}" },
        onAskToFixAll = { first, count -> done += "$count from ${first.message}" },
    )

    @Test
    fun theProblemsOfTheLastBuildAreSummedUpAboveTheLinesUntilTheNextOneStarts() = listOf(ThemeChoice.LIGHT, ThemeChoice.DARK).forEach { theme ->
        uiTest(width = 800) {
            val done = mutableListOf<String>()
            var lines by mutableStateOf(aFailedBuild(problemCount = 3, chatterCount = 1_990))
            showing(theme) {
                Console(lines = lines, isExpanded = true, onExpandedChange = {}, onClear = {}, listHeight = 200.dp, problemActions = recordingProblemActions(done))
            }
            onNodeWithText("3 problems in the last build").assertIsDisplayed()
            onNodeWithText("Unresolved reference: speed1").assertDoesNotExist()
            onNodeWithText("Show the first problem").performClick()
            waitForIdle()
            onNodeWithText("Unresolved reference: speed1").assertIsDisplayed()
            saveSnapshot("console-problem-summary-${theme.name.lowercase()}")
            onNodeWithText("Ask the assistant to fix them").performClick()
            assertEquals(listOf("3 from Unresolved reference: speed1"), done)
            lines = aFailedBuild(problemCount = 1, chatterCount = 0)
            waitForIdle()
            onNodeWithText("1 problem in the last build").assertIsDisplayed()
            onNodeWithText("Ask the assistant to fix it").performClick()
            assertEquals("one: Unresolved reference: speed1", done.last())
            lines = ConsoleLines(revision = 2, entries = lines.entries + ConsoleEntry.Status(WorkspaceStatus.BUILDING), firstNumber = 100)
            waitForIdle()
            onNodeWithText("in the last build", substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun aNarrowConsoleOffersWhatToDoAboutTheProblemsWithIcons() = uiTest(width = 360) {
        val done = mutableListOf<String>()
        showing {
            Console(lines = aFailedBuild(problemCount = 2, chatterCount = 40), isExpanded = true, onExpandedChange = {}, onClear = {}, listHeight = 200.dp, problemActions = recordingProblemActions(done))
        }
        saveSnapshot("console-problem-summary-narrow")
        onNodeWithText("Show the first problem").assertDoesNotExist()
        onNodeWithContentDescription("Show the first problem").performClick()
        waitForIdle()
        onNodeWithText("Unresolved reference: speed1").assertIsDisplayed()
        onNodeWithContentDescription("Ask the assistant to fix them").performClick()
        assertEquals(listOf("2 from Unresolved reference: speed1"), done)
    }

    @Test
    fun problemsWhoseFirstLineIsGoneAreStillCountedAndAskedAbout() = uiTest(width = 800) {
        val done = mutableListOf<String>()
        val first = ConsoleEntry.Problem("Unresolved reference: speed", location = null)
        val newest = ConsoleEntry.Problem("Type mismatch", location = null)
        showing {
            Console(
                lines = ConsoleLines(1, listOf(newest), firstNumber = 500, latestProblem = newest, problemCount = 400, firstProblem = first),
                isExpanded = true,
                onExpandedChange = {},
                onClear = {},
                listHeight = 200.dp,
                problemActions = recordingProblemActions(done),
            )
        }
        onNodeWithText("400 problems in the last build").assertIsDisplayed()
        onNodeWithText("Show the first problem").assertDoesNotExist()
        onNodeWithText("Ask the assistant to fix them").performClick()
        assertEquals(listOf("400 from Unresolved reference: speed"), done)
    }

    @Test
    fun aGameThatDidntStartIsNoProblemOfABuild() = uiTest(width = 800) {
        val failure = ConsoleEntry.SessionFailure("There is no main function")
        showing {
            Console(
                lines = ConsoleLines(1, listOf(failure), latestProblem = failure, problemCount = 1, firstProblem = failure, firstProblemNumber = 0),
                isExpanded = true,
                onExpandedChange = {},
                onClear = {},
                listHeight = 200.dp,
            )
        }
        onNodeWithText("The game didn't start").assertIsDisplayed()
        onNodeWithText("Ask the assistant", substring = true).assertDoesNotExist()
    }

    @Test
    fun theCollapsedHeaderSaysTheFirstProblemWhichAClickGoesTo() = uiTest(width = 800) {
        var isExpanded by mutableStateOf(false)
        showing {
            Console(lines = aFailedBuild(problemCount = 3, chatterCount = 60), isExpanded = isExpanded, onExpandedChange = { isExpanded = it }, onClear = {}, listHeight = 200.dp)
        }
        waitForIdle()
        saveSnapshot("console-collapsed-problem")
        onNodeWithText("Line 60").assertDoesNotExist()
        onNodeWithContentDescription("3 problems in the last build").assertIsDisplayed()
        onNodeWithText("Unresolved reference: speed1").performClick()
        waitForIdle()
        assertTrue(isExpanded)
        onNodeWithText("Unresolved reference: speed1").assertIsDisplayed()
        onNodeWithText("Line 60").assertDoesNotExist()
        onNodeWithContentDescription("Hide the console").performClick()
        waitForIdle()
        onNodeWithContentDescription("Show the console").performClick()
        waitForIdle()
        onNodeWithText("Line 60").assertIsDisplayed()
    }

    @Test
    fun rejectionsNameEventsAndBlocksAsTheEditorDoes() = uiTest {
        val rejections = listOf(
            ConsoleEntry.Status(PlacementProblem.EVENT_GAME_STARTED_IN_ACTOR_TYPE, isError = true),
            ConsoleEntry.Status(PlacementProblem.KEY_NOT_ALLOWED, isError = true),
            ConsoleEntry.Status(PlacementProblem.BLOCK_REMOVE_OTHER_WITHOUT_OTHER, isError = true),
            ConsoleEntry.Status(PlacementProblem.TOGGLE_PROPERTY_MISSING, isError = true, arguments = listOf("isOver", "Game")),
        )
        showing {
            Console(lines = ConsoleLines(1, rejections), isExpanded = true, onExpandedChange = {}, onClear = {}, listHeight = 200.dp)
        }
        onNodeWithText("Use When added to the Scene instead", substring = true).assertIsDisplayed()
        onNodeWithText("Only the key Events (pressed, released, and held) have a key.").assertIsDisplayed()
        onNodeWithText("Remove the other Actor works only where there is another Actor: in a When it collides with Event", substring = true).assertIsDisplayed()
        onNodeWithText("Game has no toggle Property called isOver.").assertIsDisplayed()
        listOf("gameStarted", "keyPressed", "collision)", "removeOther").forEach { onNodeWithText(it, substring = true).assertDoesNotExist() }
        saveSnapshot("console-rejections")
    }

    @Test
    fun theListFollowsWhenTheLastLineIsShownNothingWasYetOrItIsGone() {
        assertEquals(true, isFollowing(previousLastNumber = null, firstNumber = 0) { false })
        assertEquals(true, isFollowing(previousLastNumber = 9, firstNumber = 0) { it == 9L })
        assertEquals(false, isFollowing(previousLastNumber = 9, firstNumber = 0) { it < 2 })
        assertEquals(true, isFollowing(previousLastNumber = 9, firstNumber = 20) { false })
    }

    private companion object {
        const val CAPACITY = 40
    }
}
