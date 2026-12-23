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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SelectionShowingTest {

    @Test
    fun everySelectionIsShownAndWhatIsGoneChangesNothing() = runTest {
        val rootDirectory = testDirectory()
        val scenePath = "src/commonMain/composeResources/files/scenes/level.json"
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val selection = workspaceController(
            project = CreatorProject(rootDirectory = rootDirectory, name = "game"),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            scanResources = { _, _ -> mapOf(ResourceGroup.SCENES to listOf(ProjectResource(ResourceGroup.SCENES, File(rootDirectory, scenePath), scenePath))) },
            blockTypeRepository = FakeBlockTypeRepository(listOf(ActorTypeDefinition(name = "Ball"))),
            openGitRepository = { null },
        ).also { runCurrent() }.selection
        listOf(
            WorkspaceSelection.BlockType("Ball"),
            WorkspaceSelection.Scene("level"),
            WorkspaceSelection.Page("hero"),
            WorkspaceSelection.Document("NOTES.md"),
            WorkspaceSelection.Sprite("drawable/ball.png"),
            WorkspaceSelection.CustomEvents,
            WorkspaceSelection.None,
            WorkspaceSelection.GameMap,
        ).forEach { shown ->
            assertTrue(selection.show(shown), "$shown")
            assertEquals(shown, selection.current.value)
        }
        assertFalse(selection.show(WorkspaceSelection.BlockType("Paddle")))
        assertFalse(selection.show(WorkspaceSelection.Scene("gone")))
        assertEquals(WorkspaceSelection.GameMap, selection.current.value)
    }
}
