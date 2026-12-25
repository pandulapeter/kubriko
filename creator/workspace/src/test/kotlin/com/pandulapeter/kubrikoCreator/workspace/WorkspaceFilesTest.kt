/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceFilesTest {
    private val rootDirectory = testDirectory()

    private fun TestScope.createController(): WorkspaceController {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        return workspaceController(
            project = CreatorProject(rootDirectory = rootDirectory, name = "game"),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            scanResources = { _, _ -> ResourceScanner.scan(rootDirectory) },
            openGitRepository = { null },
        ).also { runCurrent() }
    }

    @Test
    fun aNewKotlinFileOpensInTheCodeEditorWithItsPackage() = runTest {
        val controller = createController()
        assertNull(controller.creation.createKotlinFile("src/main/kotlin", "com.game", "ui/Hud"))
        runCurrent()
        assertEquals("package com.game.ui\n\n", File(rootDirectory, "src/main/kotlin/ui/Hud.kt").readText())
        assertEquals(WorkspaceSelection.Code("src/main/kotlin/ui/Hud.kt"), controller.selection.current.value)
        assertEquals(listOf("Hud.kt"), controller.resources.value.values.flatten().map { it.name })
        assertEquals(Rejection(NameProblem.KOTLIN_FOLDER), controller.creation.createKotlinFile("src/main/kotlin", "com.game", "my ui/Hud"))
    }

    @Test
    fun aNewFileOpensAndARenameKeepsItInItsFolder() = runTest {
        val controller = createController()
        assertNull(controller.creation.createFile("config", "rules.json"))
        runCurrent()
        assertEquals(WorkspaceSelection.Code("config/rules.json"), controller.selection.current.value)
        assertNull(controller.creation.renameFile("config/rules.json", "limits.json"))
        runCurrent()
        assertEquals(listOf("limits.json"), File(rootDirectory, "config").list()?.toList())
        assertEquals("config/limits.json", controller.commands.context.movedFiles.whereIs("config/rules.json"))
    }
}
