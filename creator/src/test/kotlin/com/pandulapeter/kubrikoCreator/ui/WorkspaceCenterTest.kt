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

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneProblem
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.SystemOpening
import com.pandulapeter.kubrikoCreator.ui.screenplay.OpenMarkdown
import com.pandulapeter.kubrikoCreator.ui.story.StoryOverviewState
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kotlinx.coroutines.flow.emptyFlow
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WorkspaceCenterTest {
    private val scene = ProjectResource(
        group = ResourceGroup.SCENES,
        file = File("/game/src/commonMain/composeResources/files/scenes/level.json"),
        relativePath = "src/commonMain/composeResources/files/scenes/level.json",
    )
    private var reloads = 0
    private var closes = 0
    private val addresses = mutableListOf<String>()
    private val system = object : SystemOpening {
        override fun openAddress(address: String) {
            addresses += address
        }

        override fun openFile(file: File) = error("Not asked for.")

        override fun tellUnopened(target: String) = error("Not asked for.")
    }

    private fun showingCenter(
        selection: WorkspaceSelection,
        sceneEditing: SceneEditingState,
        markdown: OpenMarkdown? = null,
        width: Int = 900,
        isAiEnabled: Boolean = true,
        writer: DescriptionWriter? = null,
        checks: ComposeUiTest.() -> Unit,
    ) = uiTest(width = width, height = 600) {
        showing {
            CompositionLocalProvider(LocalIsAiEnabled provides isAiEnabled, LocalDescriptionWriter provides writer, LocalSystemOpening provides system) {
                Row {
                    WorkspaceCenter(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        selection = selection,
                        typeEditorIdentity = 0,
                        sceneEditing = sceneEditing,
                        blockTypes = emptyList(),
                        resources = emptyMap(),
                        gameResources = GameResources(),
                        sceneNames = emptyList(),
                        sceneDescriptions = emptyMap(),
                        changedByHand = emptySet(),
                        shownAiStep = null,
                        actorTypeDragState = SidebarDragState(),
                        panelLayout = PanelLayout(emptyMap(), onSizeChange = { _, _ -> }, onSizeReset = {}),
                        onCommand = { _, _ -> },
                        currentBlockType = { null },
                        onCommandIfValid = { null },
                        broughtBack = emptyFlow(),
                        onTypeSelected = {},
                        onPlayScene = {},
                        onReloadScene = { reloads++ },
                        onCloseScene = { closes++ },
                        markdown = markdown,
                        onSceneViewFailed = { _, _, _ -> },
                        onSceneViewShown = {},
                        story = StoryOverviewState(),
                    )
                }
            }
        }
        checks()
    }

    @Test
    fun nothingSelectedShowsTheWorkspaceHint() = showingCenter(WorkspaceSelection.None, SceneEditingState.Closed) {
        onNodeWithText("Lights, camera, action!").assertExists()
        saveSnapshot("workspace-center-hint")
    }

    @Test
    fun aFailedSceneShowsItsReasonAndTryAgain() = showingCenter(WorkspaceSelection.Scene("level"), SceneEditingState.Failed(scene, SceneProblem.ENTRY_POINT_MISSING)) {
        onNodeWithText("level").assertExists()
        onNodeWithText("This game isn't set up for Kubriko Creator's Scene editor yet: it has no CreatorEntryPoint, which hands Kubriko Creator the game's Actors.").assertExists()
        onNodeWithText("Try again").performClick()
        waitForIdle()
        assertEquals(1, reloads)
    }

    private val notSetUp = SceneEditingState.Failed(scene, SceneProblem.ENTRY_POINT_MISSING)

    @Test
    fun aGameNotSetUpForTheSceneEditorIsSetUpByTheAssistantOrByHand() {
        val prompts = mutableListOf<String>()
        showingCenter(WorkspaceSelection.Scene("level"), notSetUp, writer = DescriptionWriter(isBusy = false, write = { prompts += it })) {
            saveSnapshot("workspace-center-scene-failed")
            onNodeWithText("Ask the assistant to set it up").performClick()
            onNodeWithText("How to set it up").performClick()
            assertEquals(1, prompts.size)
            assertContains(prompts.single(), "add a CreatorEntryPoint")
            assertEquals(listOf("https://github.com/pandulapeter/kubriko/blob/main/tools/creator-api/README.md"), addresses)
        }
        showingCenter(WorkspaceSelection.Scene("level"), notSetUp, writer = DescriptionWriter(isBusy = true, write = { prompts += it })) {
            onNodeWithText("Ask the assistant to set it up").assertIsNotEnabled()
        }
    }

    @Test
    fun withAiOffAGameNotSetUpForTheSceneEditorIsSetUpByHand() =
        showingCenter(WorkspaceSelection.Scene("level"), notSetUp, isAiEnabled = false, writer = DescriptionWriter(isBusy = false, write = {})) {
            onNodeWithText("Ask the assistant to set it up").assertDoesNotExist()
            onNodeWithText("How to set it up").assertExists()
            onNodeWithText("Try again").assertExists()
        }

    @Test
    fun theButtonsOfAFailedSceneWrapInANarrowCenter() =
        showingCenter(WorkspaceSelection.Scene("level"), notSetUp, width = 420, writer = DescriptionWriter(isBusy = false, write = {})) {
            saveSnapshot("workspace-center-scene-failed-narrow")
            val first = onNodeWithText("Ask the assistant to set it up").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val last = onNodeWithText("Close the Scene").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue(last.top >= first.bottom, "Under it rather than cut short: $first, $last")
        }

    @Test
    fun severalEntryPointsAreNamedWithoutAnOfferToSetTheGameUp() =
        showingCenter(WorkspaceSelection.Scene("level"), SceneEditingState.Failed(scene, SceneProblem.ENTRY_POINT_MULTIPLE, listOf("game.A, game.B"))) {
            onNodeWithText("The game registers more than one CreatorEntryPoint (game.A, game.B). Keep one.").assertExists()
            onNodeWithText("How to set it up").assertDoesNotExist()
        }

    @Test
    fun aSceneBeingPreparedIsCalledByItsName() = showingCenter(WorkspaceSelection.Scene("level"), SceneEditingState.Preparing(scene)) {
        onNodeWithText("Preparing level…").assertExists()
    }

    @Test
    fun aSceneWaitingForTheUserToAllowChangedCodeOffersReload() = showingCenter(WorkspaceSelection.Scene("level"), SceneEditingState.Failed(scene, SceneProblem.WAITING_FOR_APPROVAL)) {
        onNodeWithText("The project's code changed since you last ran the game", substring = true).assertExists()
        onNodeWithText("Try again").assertDoesNotExist()
        onNodeWithText("Reload").performClick()
        waitForIdle()
        assertEquals(1, reloads)
        saveSnapshot("workspace-center-scene-waiting")
    }

    @Test
    fun aPageThatIsntUtf8TextShowsANoticeInItsPlace() = showingCenter(WorkspaceSelection.Page("levels/cave"), SceneEditingState.Closed, OpenMarkdown.NotUtf8) {
        onNodeWithText("levels/cave").assertExists()
        onNodeWithText("This file isn't UTF-8 text", substring = true).assertExists()
        onNodeWithText("Close").performClick()
        waitForIdle()
        assertEquals(1, closes)
        saveSnapshot("workspace-center-markdown-not-utf8")
    }

    @Test
    fun aPageOrDocumentNotReadYetShowsNoNotice() = showingCenter(WorkspaceSelection.Document("docs/combat.md"), SceneEditingState.Closed) {
        onNodeWithText("This file isn't UTF-8 text", substring = true).assertDoesNotExist()
        onNodeWithText("Close").assertDoesNotExist()
    }

    @Test
    fun aPreparingSceneShowsProgress() = showingCenter(WorkspaceSelection.Scene("level"), SceneEditingState.Preparing(scene)) {
        onNodeWithText("Preparing level", substring = true).assertExists()
    }
}
