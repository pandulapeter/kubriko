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

import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.gatedChange
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActor
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.ProjectChange
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

@OptIn(ExperimentalCoroutinesApi::class, EditorMutation::class)
class DuplicatingScenesTest {
    private val wall = """[{"typeId":"Wall","state":"{\"body\":{\"position\":{\"x\":1.0,\"y\":2.0}}}","id":"a"}]"""
    private val rootDirectory = testDirectory()
    private val created = mutableListOf<String>()

    private fun TestScope.controllerWithScenes(vararg names: String): WorkspaceController {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        return workspaceController(
            project = CreatorProject(rootDirectory = rootDirectory, name = "game"),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            scanResources = { _, _ ->
                mapOf(ResourceGroup.SCENES to rootDirectory.walkTopDown().filter { it.extension == "json" && "files/scenes" in it.invariantSeparatorsPath }.map(::sceneResourceOf).toList())
            },
            blockTypeRepository = FakeBlockTypeRepository(),
            openGitRepository = { null },
        ).also { controller ->
            names.forEach { controller.commands.context.scenes.write(it, wall) }
            controller.onProjectChanged(ProjectChange.entries.toSet())
            runCurrent()
        }
    }

    private fun sceneResourceOf(file: File) = ProjectResource(ResourceGroup.SCENES, file, file.relativeTo(rootDirectory).invariantSeparatorsPath)

    @Test
    fun copiesAreMadeInTheSameFolderUnderFreeNames() = runTest {
        val controller = controllerWithScenes("levels/cave", "levels/Cave-Copy")
        controller.creation.duplicateScene("levels/cave") { created += it }
        runCurrent()
        assertEquals(listOf("levels/cave-copy-2"), created)
        assertEquals(wall, controller.commands.context.scenes.read("levels/cave-copy-2"))
    }

    @Test
    fun aCopyIsNamedOnlyWhileTheUserWaitsForIt() = runTest {
        val controller = controllerWithScenes("cave", "hall")
        val timeSource = TestTimeSource()
        val creation = WorkspaceCreation(controller.commands, controller.selection, timeSource)
        fun copyBehindAnotherChange(meanwhile: () -> Unit) {
            val gate = CompletableDeferred<Unit>()
            controller.commands.dispatch(gatedChange(gate))
            creation.duplicateScene("cave") { created += it }
            meanwhile()
            runCurrent()
            gate.complete(Unit)
            runCurrent()
        }
        copyBehindAnotherChange { timeSource += 200.milliseconds }
        assertEquals(listOf("cave-copy"), created)
        copyBehindAnotherChange { timeSource += 5.seconds }
        copyBehindAnotherChange { assertTrue(controller.selection.openScene("hall")) }
        assertEquals(listOf("cave-copy"), created)
        assertEquals(listOf("cave", "cave-copy", "cave-copy-2", "cave-copy-3", "hall"), controller.commands.context.scenes.names())
    }

    @Test
    fun whatStillWaitsToBeAppliedInTheSceneShownIsInItsCopy() = runTest {
        val controller = controllerWithScenes("cave")
        assertTrue(controller.selection.openScene("cave"))
        controller.selection.openEdits.register(
            object : OpenEdit {
                override fun commit() = controller.commands.dispatch(Invocation(MoveActor, MoveActor.Input("cave", "a", 5f, 6f)))
            },
        )
        controller.creation.duplicateScene("cave") { created += it }
        runCurrent()
        val scenes = controller.commands.context.scenes
        assertNotEquals(wall, scenes.read("cave-copy"))
        assertEquals(scenes.read("cave"), scenes.read("cave-copy"))
    }
}
