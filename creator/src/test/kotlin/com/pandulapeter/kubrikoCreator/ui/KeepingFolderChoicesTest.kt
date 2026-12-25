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

import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class KeepingFolderChoicesTest {

    @Test
    fun aClosedFolderOfTheCustomEventsStaysClosedWhenItIsRenamedWhileTheirListIsNotShown() = uiTest(width = 1400, height = 800) {
        val tree = listedFolderTreesOf(FolderGroup.CUSTOM_EVENTS).single()
        val repository = FakeBlockTypeRepository().apply { storedCustomEvents["Hit"] = CustomEventDefinition("Hit", folder = "combat") }
        showingWorkspace(
            directory = testDirectory(),
            createController = { scope ->
                workspaceController(
                    project = CreatorProject(rootDirectory = testDirectory(), name = "game"),
                    parentScope = scope,
                    ioDispatcher = Dispatchers.IO,
                    scanResources = { _, _ -> emptyMap() },
                    blockTypeRepository = repository,
                    openGitRepository = { null },
                )
            },
        ) { shown ->
            val memory = shown.controller.customEventsExpansion
            waitUntil(timeoutMillis = 5_000) { memory.saved.value != null && memory.isProjectRead.value }
            runOnIdle {
                memory.save(mapOf(SidebarKeys.folder(tree, "combat") to false))
                shown.controller.commands.dispatch(Invocation(RenameFolder, RenameFolder.Input(FolderGroup.CUSTOM_EVENTS, "combat", "fights")))
            }
            waitUntil(timeoutMillis = 5_000) { memory.saved.value?.size == 2 }
            assertEquals(false, memory.saved.value?.get(SidebarKeys.folder(tree, "fights")))
        }
    }
}
