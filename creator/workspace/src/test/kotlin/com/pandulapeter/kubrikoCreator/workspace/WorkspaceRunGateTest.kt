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

import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneProblem
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * How the workspace's own runs of the project's code (Play, the Scene editor, and the web game) meet the gate before
 * code an agent changed runs.
 */
class WorkspaceRunGateTest {
    private val root = testDirectory()
    private val build = FakeProjectBuild()
    private val scene = ProjectResource(ResourceGroup.SCENES, File(root, "scenes/level.json"), "scenes/level.json")

    private fun TestScope.controller(): WorkspaceController {
        File(root, "src/Game.kt").apply { parentFile.mkdirs() }.writeText("fun main() = Unit\n")
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        return workspaceController(
            project = CreatorProject(rootDirectory = root, name = "game"),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            build = build,
            openGitRepository = { null },
        )
    }

    private suspend fun WorkspaceController.agentChangesCode() {
        val revision = commands.changeLog.revision
        commands.turns.begin("conversation", revision)
        File(root, "src/Game.kt").writeText("fun main() = println()\n")
        commands.turns.end("conversation", revision)
    }

    @Test
    fun theUsersPlayApprovesWhatAnAgentChangedBeforeItBuilds() = runTest {
        val controller = controller()
        controller.agentChangesCode()
        assertTrue(controller.commands.runApprovals.needsApproval.value)
        val runsBefore = build.runs.size
        controller.play()
        runCurrent()
        assertFalse(controller.commands.runApprovals.needsApproval.value)
        assertTrue(build.runs.size > runsBefore, "the game is built once the files are approved")
    }

    @Test
    fun aSceneOpenedAfterAnAgentChangedCodeWaitsUntilItIsReloaded() = runTest {
        val controller = controller()
        controller.agentChangesCode()
        controller.sceneEditing.open(scene)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.WAITING_FOR_APPROVAL), controller.sceneEditing.state.value)
        val runsBefore = build.runs.size
        controller.reloadScene()
        runCurrent()
        assertFalse(controller.commands.runApprovals.needsApproval.value)
        assertTrue(build.runs.size > runsBefore, "Reload builds and loads the classes")
    }

    @Test
    fun theWaitingSceneLoadsOnceTheCodeMayRun() = runTest {
        val controller = controller()
        controller.agentChangesCode()
        controller.sceneEditing.open(scene)
        val runsBefore = build.runs.size
        controller.commands.runApprovals.approveCurrent()
        runCurrent()
        assertTrue(build.runs.size > runsBefore)
    }
}
