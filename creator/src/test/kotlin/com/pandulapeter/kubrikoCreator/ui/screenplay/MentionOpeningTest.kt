/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.screenplay.Mention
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

@OptIn(ExperimentalCoroutinesApi::class)
class MentionOpeningTest {

    @Test
    fun theFileOfATypeOrASceneThatIsNotKnownIsOpenedInstead() = runTest {
        val root = testDirectory()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val selection = workspaceController(
            project = CreatorProject(rootDirectory = root, name = "game"),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            scanResources = { _, _ -> emptyMap() },
            blockTypeRepository = FakeBlockTypeRepository(listOf(ActorTypeDefinition(name = "Ball"))),
            openGitRepository = { null },
        ).also { runCurrent() }.selection
        val opened = mutableListOf<File>()
        val unknown = listOf(
            Mention.ActorType("Broken", ".kubriko/actors/Broken.json"),
            Mention.ManagerType("Broken", ".kubriko/managers/Broken.json"),
            Mention.Scene("broken", "src/commonMain/composeResources/files/scenes/broken.json"),
        )
        unknown.forEach { selection.open(it, root) { file -> opened += file } }
        assertEquals(unknown.map { File(root, it.path) }, opened)
        selection.open(Mention.ActorType("Ball", ".kubriko/actors/Ball.json"), root) { file -> opened += file }
        assertEquals(unknown.size, opened.size)
        assertEquals(WorkspaceSelection.BlockType("Ball"), selection.current.value)
    }
}
