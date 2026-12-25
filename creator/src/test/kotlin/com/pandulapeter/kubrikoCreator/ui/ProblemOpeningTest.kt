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
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ProblemOpeningTest {
    private val rootDirectory = testDirectory()
    private val codeLocation = GeneratedCodeLocation("src/commonMain/kotlin", "com.example.game")
    private val opened = mutableListOf<File>()

    private fun TestScope.createSelection(): SelectionController {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        return workspaceController(
            project = CreatorProject(rootDirectory = rootDirectory, name = "game"),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            scanResources = { _, _ -> emptyMap() },
            blockTypeRepository = FakeBlockTypeRepository(listOf(ActorTypeDefinition(name = "Ball"))),
            openGitRepository = { null },
        ).also { runCurrent() }.selection
    }

    private fun problemIn(path: String?) = ConsoleEntry.Problem("Unresolved reference: speed", location = path, path = path)

    private suspend fun SelectionController.goTo(path: String?, codeLocation: GeneratedCodeLocation? = this@ProblemOpeningTest.codeLocation) =
        goTo(problemIn(path), codeLocation, rootDirectory, onFailed = { throw it }) { opened += it }

    @Test
    fun aProblemInATypesGeneratedCodeShowsTheType() = runTest {
        val selection = createSelection()
        selection.goTo("src/commonMain/kotlin/com/example/game/generated/Ball.kt")
        assertEquals(WorkspaceSelection.BlockType("Ball"), selection.current.value)
        assertEquals(emptyList(), opened)
    }

    @Test
    fun aProblemInAnyOtherFileOpensItsLineInTheCodeEditorAndOneOutsideTheProjectTheSystemsApp() = runTest {
        val selection = createSelection()
        val outside = File.listRoots().first().resolve("outside.gradle.kts")
        val handWritten = "src/commonMain/kotlin/com/example/game/ui/Ball.kt"
        val support = "src/commonMain/kotlin/com/example/game/generated/KubrikoWiring.kt"
        selection.goTo(ConsoleEntry.Problem("Unresolved reference: speed", location = handWritten, path = handWritten, line = 12, column = 5), codeLocation, rootDirectory, onFailed = { throw it })
        assertEquals(WorkspaceSelection.Code(handWritten), selection.current.value)
        assertEquals(RevealedPlace.InCode(handWritten, 12, 5), selection.revealed.value?.place)
        selection.goTo(File(rootDirectory, support).path)
        assertEquals(WorkspaceSelection.Code(support), selection.current.value)
        selection.goTo("src/commonMain/kotlin/com/example/game/generated/Ball.kt", codeLocation = null)
        assertEquals(WorkspaceSelection.Code("src/commonMain/kotlin/com/example/game/generated/Ball.kt"), selection.current.value)
        selection.clear()
        selection.goTo(outside.invariantSeparatorsPath)
        selection.goTo(path = null)
        assertEquals(listOf(outside), opened)
        assertEquals(WorkspaceSelection.None, selection.current.value)
    }

    @Test
    fun aFileThatCantBeOpenedIsReported() = runTest {
        val failure = IOException("No application")
        val failures = mutableListOf<Throwable>()
        createSelection().goTo(problemIn(File.listRoots().first().resolve("outside.gradle.kts").path), codeLocation, rootDirectory, onFailed = { failures += it }) { throw failure }
        assertEquals(listOf<Throwable>(failure), failures)
    }
}
