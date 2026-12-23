/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.git

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.git.ChangeEntry
import com.pandulapeter.kubrikoCreator.git.ChangeKind
import com.pandulapeter.kubrikoCreator.git.CommitSummary
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.DescriptionWriter
import com.pandulapeter.kubrikoCreator.ui.LocalDescriptionWriter
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class GitPanelTest {
    private val state = MutableStateFlow<GitState>(GitState.Ready("main", listOf(ChangeEntry("Ball", ChangeKind.MODIFIED, listOf("Ball.kt"), isBlockType = true)), emptyList()))

    @Test
    fun aCommitThatFailsKeepsTheMessage() = uiTest {
        val commits = mutableListOf<String>()
        showing { GitPanel(state = state, onStartVersionControl = {}, onCommit = { message, _ -> commits += message }, onDiscard = {}, onCancelSigning = {}) }
        onNode(hasSetTextAction()).performTextReplacement("Make the Ball faster")
        onNodeWithText("Commit the change").performClick()
        waitForIdle()
        assertEquals(listOf("Make the Ball faster"), commits)
        onNodeWithText("Make the Ball faster").assertExists()
    }

    @Test
    fun aCommitThatWorksClearsTheMessage() = uiTest {
        showing { GitPanel(state = state, onStartVersionControl = {}, onCommit = { _, onCommitted -> onCommitted() }, onDiscard = {}, onCancelSigning = {}) }
        onNode(hasSetTextAction()).performTextReplacement("Make the Ball faster")
        onNodeWithText("Commit the change").performClick()
        waitForIdle()
        onNodeWithText("Make the Ball faster").assertDoesNotExist()
        onNodeWithText("What did you change?").assertExists()
    }

    @Test
    fun aCommitThatWaitsForTheSigningProgramSaysSoAndCanBeCancelled() = uiTest {
        var cancelled = 0
        val ready = assertIs<GitState.Ready>(state.value)
        showing { GitPanel(state = state, onStartVersionControl = {}, onCommit = { _, _ -> }, onDiscard = {}, onCancelSigning = { cancelled++ }) }
        onNode(hasSetTextAction()).performTextReplacement("Make the Ball faster")
        state.value = ready.copy(isSigning = true)
        waitForIdle()
        onNodeWithText("Commit the change").assertIsNotEnabled()
        mainClock.advanceTimeBy(600)
        onNodeWithText("Waiting for your signing program", substring = true).assertIsDisplayed()
        onNodeWithText("Commit the change").assertDoesNotExist()
        saveSnapshot("git-signing")
        onNodeWithText("Cancel").performClick()
        assertEquals(1, cancelled)
        state.value = ready
        waitForIdle()
        onNodeWithText("Commit the change").assertIsEnabled()
        onNodeWithText("Make the Ball faster").assertExists()
    }

    @Test
    fun theCommitFormStaysAboveTheChangesWhileABigChangeSetIsScrolled() = uiTest {
        showing { GitPanel(state = MutableStateFlow(manyChanges()), onStartVersionControl = {}, onCommit = { _, _ -> }, onDiscard = {}, onCancelSigning = {}) }
        val commitButton = onNodeWithText("Commit the 60 changes").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(commitButton.bottom <= onNodeWithText("Changes (60)").assertIsDisplayed().getUnclippedBoundsInRoot().top)
        onNodeWithText("Type1").assertIsDisplayed()
        saveSnapshot("git-many-changes")
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Type60"))
        onNodeWithText("Type60").assertIsDisplayed()
        onNodeWithText("What did you change?").assertIsDisplayed()
        onNodeWithText("Commit the 60 changes").assertIsDisplayed()
        onNodeWithText("Changes (60)").assertIsDisplayed()
        saveSnapshot("git-many-changes-scrolled")
    }

    @Test
    fun aLongMessageScrollsWithinItsFieldAndLeavesTheChangesTheirRoom() = uiTest {
        showing { GitPanel(state = MutableStateFlow(manyChanges()), onStartVersionControl = {}, onCommit = { _, _ -> }, onDiscard = {}, onCancelSigning = {}) }
        onNode(hasSetTextAction()).performTextReplacement((1..30).joinToString("\n") { "Line $it of the message" })
        onNodeWithText("Commit the 60 changes").assertIsDisplayed()
        onNodeWithText("Type1").assertIsDisplayed()
        saveSnapshot("git-long-message")
    }

    @Test
    fun inAShortWindowTheFormTakesAtMostHalfOfTheHeightAndScrollsWithinIt() = uiTest(height = 260) {
        val changes = (1..60).map { ChangeEntry("Type$it", ChangeKind.MODIFIED, listOf(".kubriko/actors/Type$it.json"), isBlockType = true) }
        showing { GitPanel(state = MutableStateFlow(GitState.Ready("main", changes, emptyList())), onStartVersionControl = {}, onCommit = { _, _ -> }, onDiscard = {}, onCancelSigning = {}, areScreenplayRemindersShown = true) }
        saveSnapshot("git-short-window")
        onNodeWithText("Changes (60)").assertIsDisplayed()
        onNodeWithText("Type1").assertIsDisplayed()
        val form = onNode(hasScrollAction() and !hasScrollToNodeAction() and !hasSetTextAction()).getUnclippedBoundsInRoot()
        val list = onNode(hasScrollToNodeAction()).getUnclippedBoundsInRoot()
        assertTrue(form.bottom - form.top <= (list.bottom - form.top) / 2)
        onNodeWithText("Commit the 60 changes").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theRowLookedAtStaysInPlaceWhenAChangeAboveItGoes() = uiTest {
        val state = MutableStateFlow(manyChanges())
        showing { GitPanel(state = state, onStartVersionControl = {}, onCommit = { _, _ -> }, onDiscard = {}, onCancelSigning = {}) }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Type40"))
        val before = onNodeWithText("Type40").getUnclippedBoundsInRoot().top
        state.value = state.value.copy(changes = state.value.changes.drop(1))
        waitForIdle()
        assertEquals(before, onNodeWithText("Type40").assertIsDisplayed().getUnclippedBoundsInRoot().top)
    }

    @Test
    fun aChangesRowKeepsItsKeyWhileItsPathsChange() {
        val definition = ChangeEntry("Ball", ChangeKind.MODIFIED, listOf(".kubriko/actors/Ball.json"), isBlockType = true)
        assertEquals(changeKeyOf(definition), changeKeyOf(definition.copy(paths = definition.paths + "src/commonMain/kotlin/generated/Ball.kt")))
        assertNotEquals(changeKeyOf(definition), changeKeyOf(ChangeEntry("Ball", ChangeKind.ADDED, listOf("Ball"), isBlockType = false)))
    }

    @Test
    fun theHistorysHeadingTakesTheCountsPlaceOnceTheHistoryIsScrolledTo() = uiTest {
        val history = (1..30).map { CommitSummary("abc$it", "Commit $it", "Péter", it.toLong()) }
        showing { GitPanel(state = MutableStateFlow(manyChanges().copy(history = history)), onStartVersionControl = {}, onCommit = { _, _ -> }, onDiscard = {}, onCancelSigning = {}) }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Commit 30"))
        onNodeWithText("History").assertIsDisplayed()
        onNodeWithText("Changes (60)").assertDoesNotExist()
        saveSnapshot("git-history-scrolled")
    }

    @Test
    fun commitsWithTheSameAbbreviatedIdAreToldApart() {
        assertNotEquals(commitKeyOf(CommitSummary("abc1234", "One", "Péter", 1)), commitKeyOf(CommitSummary("abc1234", "Two", "Péter", 2)))
    }

    private fun manyChanges() = GitState.Ready("main", (1..60).map { ChangeEntry("Type$it", ChangeKind.MODIFIED, listOf("Type$it.kt"), isBlockType = true) }, emptyList())

    @Test
    fun aChangeToTheGameWithoutAPageRemindsAboutTheScreenplayWithoutStandingInTheWay() = uiTest {
        val prompts = mutableListOf<String>()
        val commits = mutableListOf<String>()
        val changed = MutableStateFlow<GitState>(GitState.Ready("main", listOf(ChangeEntry("Ball", ChangeKind.MODIFIED, listOf(".kubriko/actors/Ball.json"), isBlockType = true)), emptyList()))
        showing {
            CompositionLocalProvider(LocalDescriptionWriter provides DescriptionWriter(isBusy = false) { prompts += it }) {
                GitPanel(state = changed, onStartVersionControl = {}, onCommit = { message, _ -> commits += message }, onDiscard = {}, onCancelSigning = {}, areScreenplayRemindersShown = true)
            }
        }
        onNodeWithText("The game changed, but no page of the screenplay did.").assertExists()
        saveSnapshot("git-screenplay-reminder")
        onNodeWithText("Ask the assistant to update the screenplay").performClick()
        assertEquals(1, prompts.size)
        onNode(hasSetTextAction()).performTextReplacement("Make the Ball faster")
        onNodeWithText("Commit the change").performClick()
        assertEquals(listOf("Make the Ball faster"), commits)
    }

    @Test
    fun theReminderIsDueOnlyForChangesToTheGameThatLeaveEveryPageAlone() {
        fun changed(vararg paths: String) = listOf(ChangeEntry("x", ChangeKind.MODIFIED, paths.toList(), isBlockType = false))
        assertEquals(true, isScreenplayReminderDue(changed(".kubriko/actors/Ball.json")))
        assertEquals(true, isScreenplayReminderDue(changed("src/commonMain/composeResources/files/scenes/main.json")))
        assertEquals(true, isScreenplayReminderDue(changed("src/commonMain/kotlin/Game.kt")))
        assertEquals(false, isScreenplayReminderDue(changed(".kubriko/actors/Ball.json", "screenplay/README.md")))
        assertEquals(false, isScreenplayReminderDue(changed("build.gradle.kts", "README.md", "gradle.properties")))
        assertEquals(false, isScreenplayReminderDue(changed("gradle/build-logic/src/main/kotlin/Plugin.kt", "src/desktopTest/kotlin/GameTest.kt")))
        assertEquals(true, isScreenplayReminderDue(changed("app/src/desktopMain/kotlin/Main.kt")))
        assertEquals(true, isScreenplayReminderDue(changed("src/commonMain/composeResources/drawable/ball.png")))
    }

    private val changedFiles = listOf(
        ChangeEntry("Ball", ChangeKind.MODIFIED, listOf(".kubriko/actors/Ball.json"), isBlockType = true),
        ChangeEntry("src/commonMain/composeResources/files/scenes/levels/intro.json", ChangeKind.ADDED, listOf("src/commonMain/composeResources/files/scenes/levels/intro.json"), isBlockType = false),
        ChangeEntry("notes/ideas.txt", ChangeKind.DELETED, listOf("notes/ideas.txt"), isBlockType = false),
        ChangeEntry("README.md", ChangeKind.CONFLICTING, listOf("README.md"), isBlockType = false),
    )

    @Test
    fun aChangeIsOpenedByItsRowUnlessItIsADeletion() = uiTest {
        val opened = mutableListOf<ChangeEntry>()
        showing {
            GitPanel(state = MutableStateFlow(GitState.Ready("main", changedFiles, emptyList())), onStartVersionControl = {}, onCommit = { _, _ -> }, onDiscard = {}, onCancelSigning = {}, onOpen = { opened += it })
        }
        listOf("New", "Changed", "Deleted", "Clashes with another change").forEach { onNodeWithContentDescription(it, substring = true).assertExists() }
        onNodeWithText("Ball").performClick()
        onNodeWithText("intro.json").requestFocus()
        onNodeWithText("intro.json").performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("ideas.txt").assertHasNoClickAction()
        assertEquals(changedFiles.take(2), opened)
    }

    @Test
    fun discardingIsOfferedOnHoverOrFocusAndInTheMenuAndAsksFirst() = listOf(ThemeChoice.LIGHT, ThemeChoice.DARK).forEach { theme ->
        uiTest {
            val discarded = mutableListOf<ChangeEntry>()
            showing(theme) {
                GitPanel(state = MutableStateFlow(GitState.Ready("main", changedFiles, emptyList())), onStartVersionControl = {}, onCommit = { _, _ -> }, onDiscard = { discarded += it }, onCancelSigning = {})
            }
            onNodeWithText("intro.json").performMouseInput { moveTo(center) }
            waitForIdle()
            saveSnapshot("git-change-row-hovered-${theme.name.lowercase()}")
            onNodeWithText("intro.json").performMouseInput { rightClick() }
            onNodeWithText("Open").assertExists()
            saveSnapshot("git-change-row-menu-${theme.name.lowercase()}")
            onNodeWithText("Discard the changes…").performClick()
            onNodeWithText("Cancel").performClick()
            assertEquals(emptyList(), discarded)
            onNodeWithContentDescription("Discard the changes to intro.json…").performClick()
            onNodeWithText("Discard").performClick()
            assertEquals(listOf(changedFiles[1]), discarded)
        }
    }

    @Test
    fun aProjectWithoutVersionControlIsOfferedToStartIt() = uiTest {
        var started = 0
        showing { GitPanel(state = MutableStateFlow(GitState.NoRepository), onStartVersionControl = { started++ }, onCommit = { _, _ -> }, onDiscard = {}, onCancelSigning = {}) }
        onNodeWithText("This project isn't under version control yet. Start it to save versions of your game as you go.").assertIsDisplayed()
        saveSnapshot("git-no-repository")
        onNodeWithText("Start version control").performClick()
        assertEquals(1, started)
    }
}
