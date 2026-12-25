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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WorkspaceHintTest {

    private fun ComposeUiTest.bounds(text: String): Rect = onNodeWithText(text).fetchSemanticsNode().boundsInRoot

    @Test
    fun withRoomTheCardsStandSideBySideAndShrinkTogether() = uiTest(width = 760, height = 700) {
        showing { WorkspaceHint(Modifier.fillMaxSize()) }
        val actors = bounds("The actors")
        val scenes = bounds("The scenes")
        assertEquals(actors.top, scenes.top)
        assertTrue(scenes.left > actors.right)
        onNodeWithText("Open something below or on the left to work on it, or make something new.", substring = true).assertIsDisplayed()
        saveSnapshot("workspace-hint-side-by-side")
    }

    @Test
    fun withoutRoomTheCardsAreStackedRatherThanOneBeingSqueezed() = uiTest(width = 520, height = 700) {
        showing { WorkspaceHint(Modifier.fillMaxSize()) }
        val actors = bounds("The actors")
        val scenes = bounds("The scenes")
        assertEquals(actors.left, scenes.left)
        assertTrue(scenes.top > actors.bottom)
        saveSnapshot("workspace-hint-stacked")
    }

    @Test
    fun theHintSaysWhereTheAssistantIsOnlyWhileAiFeaturesAreOn() = uiTest(width = 760, height = 700) {
        var isAiEnabled by mutableStateOf(true)
        showing { CompositionLocalProvider(LocalIsAiEnabled provides isAiEnabled) { WorkspaceHint(Modifier.fillMaxSize()) } }
        onNodeWithText("Or say what you want to the assistant: AI, in the toolbar, opens it.").assertIsDisplayed()
        isAiEnabled = false
        waitForIdle()
        onNodeWithText("assistant", substring = true).assertDoesNotExist()
        onNodeWithText("by pressing Shift twice", substring = true).assertIsDisplayed()
        onNodeWithText("See your game in action whenever you want (", substring = true).assertIsDisplayed()
    }

    private class Recorded {
        val opened = mutableListOf<WorkspaceSelection>()
        val started = mutableListOf<FolderGroup>()
        val run = mutableListOf<AppAction>()

        fun start(firstActorType: String? = null, firstManagerType: String? = null, firstScene: String? = null, newGroups: Set<FolderGroup>) =
            WorkspaceStart(firstActorType, firstManagerType, firstScene, newGroups, open = { opened += it }, startNew = { started += it })

        fun actions(vararg possible: AppAction) = AppActions(hasSystemMenuBar = true).apply { ofWindow = possible.associateWith { action -> { run += action } } }
    }

    private val allGroups = setOf(FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES, FolderGroup.SCENES)

    @Test
    fun eachCardOpensTheFirstOfItsKind() = listOf(ThemeChoice.LIGHT, ThemeChoice.DARK).forEach { theme ->
        uiTest(width = 760, height = 700) {
            val recorded = Recorded()
            showing(theme) {
                CompositionLocalProvider(
                    LocalWorkspaceStart provides recorded.start("Ball", "Score", "levels/1", allGroups),
                    LocalAppActions provides recorded.actions(AppAction.PLAY, AppAction.QUICK_OPEN, AppAction.TOGGLE_AI),
                ) { WorkspaceHint(Modifier.fillMaxSize()) }
            }
            saveSnapshot("workspace-hint-openings-${theme.name.lowercase()}")
            listOf("Open Ball", "Open Score", "Open 1").forEach { onNodeWithText(it).performClick() }
            assertEquals(listOf(WorkspaceSelection.BlockType("Ball"), WorkspaceSelection.BlockType("Score"), WorkspaceSelection.Scene("levels/1")), recorded.opened)
            assertEquals(emptyList(), recorded.started)
        }
    }

    @Test
    fun anEmptyProjectIsOfferedItsFirstThingsWhereItCanMakeThem() = uiTest(width = 760, height = 700) {
        val recorded = Recorded()
        var newGroups by mutableStateOf(allGroups)
        showing { CompositionLocalProvider(LocalWorkspaceStart provides recorded.start(newGroups = newGroups)) { WorkspaceHint(Modifier.fillMaxSize()) } }
        saveSnapshot("workspace-hint-empty-project")
        listOf("New Actor type", "New Manager type", "New Scene").forEach { onNodeWithText(it).performClick() }
        assertEquals(listOf(FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES, FolderGroup.SCENES), recorded.started)
        newGroups = setOf(FolderGroup.SCENES)
        waitForIdle()
        onNodeWithText("New Actor type").assertDoesNotExist()
        onNodeWithText("New Manager type").assertDoesNotExist()
        onNodeWithText("New Scene").assertExists()
    }

    @Test
    fun playAndTheLinesDoWhatTheySayWhileTheyCan() = uiTest(width = 760, height = 700) {
        val recorded = Recorded()
        val actions = recorded.actions(AppAction.PLAY, AppAction.QUICK_OPEN, AppAction.TOGGLE_AI)
        showing { CompositionLocalProvider(LocalAppActions provides actions) { WorkspaceHint(Modifier.fillMaxSize()) } }
        onNodeWithText("Play").assertIsEnabled().performClick()
        onNodeWithText("by pressing Shift twice", substring = true).performClick()
        onNodeWithText("Or say what you want to the assistant", substring = true).performClick()
        assertEquals(listOf(AppAction.PLAY, AppAction.QUICK_OPEN, AppAction.TOGGLE_AI), recorded.run)
        actions.ofWindow = emptyMap()
        waitForIdle()
        onNodeWithText("Play").assertIsNotEnabled()
        onNodeWithText("by pressing Shift twice", substring = true).assertHasNoClickAction()
    }

    @Test
    fun aLongNameIsCutShortInItsCard() = uiTest(width = 760, height = 700) {
        val name = "ghosts/of/the/old/castle/TheOldGhostWhoHauntsTheNorthernTower"
        showing { CompositionLocalProvider(LocalWorkspaceStart provides Recorded().start(name, name, name, allGroups)) { WorkspaceHint(Modifier.fillMaxSize()) } }
        saveSnapshot("workspace-hint-long-names")
        val buttons = onAllNodesWithText("Open TheOldGhostWhoHauntsTheNorthernTower").fetchSemanticsNodes().map { it.boundsInRoot }
        assertEquals(3, buttons.size)
        assertTrue(buttons[0].right <= buttons[1].left && buttons[1].right <= buttons[2].left, "Each stays in its card: $buttons")
    }
}
