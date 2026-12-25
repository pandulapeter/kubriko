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
import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.git.ChangeEntry
import com.pandulapeter.kubrikoCreator.git.ChangeKind
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.PlaceOpening
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import com.pandulapeter.kubrikoCreator.ui.components.SystemOpening
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ChangeOpeningTest {

    @Test
    fun whatTheEditorShowsOpensThereAndAnythingElseInTheSystemsApp() = uiTest {
        val root = testDirectory()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val controller = workspaceController(
            project = CreatorProject(rootDirectory = root, name = "game"),
            parentScope = scope,
            ioDispatcher = Dispatchers.IO,
            scanResources = { _, _ -> emptyMap() },
            blockTypeRepository = FakeBlockTypeRepository(listOf(ActorTypeDefinition(name = "Ball"))),
            openGitRepository = { null },
        )
        val files = mutableListOf<File>()
        val system = object : SystemOpening {
            override fun openAddress(address: String) = error("Not asked for.")

            override fun openFile(file: File) {
                files += file
            }

            override fun tellUnopened(target: String) = error("Not asked for.")
        }
        try {
            waitUntil(timeoutMillis = 5_000) { controller.selection.hasType("Ball") }
            lateinit var open: (ChangeEntry) -> Unit
            showing {
                CompositionLocalProvider(LocalPlaceOpening provides PlaceOpening(controller.selection), LocalSystemOpening provides system) {
                    open = rememberChangeOpening(root)
                }
            }
            open(ChangeEntry("Ball", ChangeKind.MODIFIED, listOf(".kubriko/actors/Ball.json"), isBlockType = true))
            waitForIdle()
            assertEquals(RevealedPlace.InType("Ball", null, null), controller.selection.revealed.value?.place)
            open(ChangeEntry("screenplay/story.md", ChangeKind.MODIFIED, listOf("screenplay/story.md"), isBlockType = false))
            waitUntil(timeoutMillis = 5_000) { controller.selection.current.value == WorkspaceSelection.Page("story") }
            assertEquals(emptyList(), files)
            open(ChangeEntry("gradle/wrapper/gradle-wrapper.jar", ChangeKind.MODIFIED, listOf("gradle/wrapper/gradle-wrapper.jar"), isBlockType = false))
            open(ChangeEntry("Gone", ChangeKind.CONFLICTING, listOf(".kubriko/actors/Gone.json"), isBlockType = true))
            assertEquals(listOf(File(root, "gradle/wrapper/gradle-wrapper.jar"), File(root, ".kubriko/actors/Gone.json")), files)
        } finally {
            controller.close()
            scope.cancel()
        }
    }
}
