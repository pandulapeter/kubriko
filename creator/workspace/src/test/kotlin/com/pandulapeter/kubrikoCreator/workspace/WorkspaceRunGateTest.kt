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

import com.pandulapeter.kubriko.creatorSession.protocol.SessionMessage
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubriko.creatorSession.protocol.SessionProtocol
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.ProjectChange
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneProblem
import com.pandulapeter.kubrikoCreator.session.JavaArgumentFile
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * How the workspace's own runs of the project's code (Play, the Scene editor, and the game's updates) meet the gate before
 * code an agent changed runs.
 */
class WorkspaceRunGateTest {
    private val root = testDirectory()
    private val build = FakeProjectBuild()
    private val channel = FakeSessionChannel()
    private var gamesRun = 0
    private val scene = ProjectResource(ResourceGroup.SCENES, File(root, "scenes/level.json"), "scenes/level.json")

    private fun TestScope.controller(): WorkspaceController {
        File(root, "src/Game.kt").apply { parentFile.mkdirs() }.writeText("fun main() = Unit\n")
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        return workspaceController(
            project = CreatorProject(rootDirectory = root, name = "game"),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            build = build,
            sessionChannel = channel,
            runGame = { _, _ ->
                gamesRun++
                awaitCancellation()
            },
            openGitRepository = { null },
        )
    }

    private suspend fun WorkspaceController.agentChangesCode(code: String = "fun main() = println()\n") {
        val revision = commands.changeLog.revision
        commands.turns.begin("conversation", revision)
        File(root, "src/Game.kt").writeText(code)
        commands.turns.end("conversation", revision)
    }

    @Test
    fun theUsersPlayApprovesWhatAnAgentChangedBeforeItBuilds() = runTest {
        val controller = controller()
        controller.agentChangesCode()
        assertTrue(controller.commands.runApprovals.needsApproval.value)
        val runsBefore = build.runs.size
        controller.playing.play()
        runCurrent()
        assertFalse(controller.commands.runApprovals.needsApproval.value)
        assertTrue(build.runs.size > runsBefore, "the game is built once the files are approved")
    }

    @Test
    fun aGameStartedWithoutTheUserApprovesNothing() = runTest {
        val controller = controller()
        controller.agentChangesCode()
        controller.playing.start(firstScene = null, target = PlayTarget.DESKTOP, permission = RunPermission.Given)
        runCurrent()
        assertTrue(controller.commands.runApprovals.needsApproval.value)
    }

    /**
     * Ends the build that runs as one of a project that plays with Compose Hot Reload does.
     */
    private fun finishClasspathBuild() {
        val prefix = "-PkubrikoCreatorClasspathFile="
        val argumentFile = File(root, "build/run/game.argfile").apply { parentFile.mkdirs() }
        argumentFile.writeText(JavaArgumentFile.format(listOf("-cp", File(root, "build/run/classes").path, "game.MainKt")))
        File(build.currentRun.arguments.first { it.startsWith(prefix) }.removePrefix(prefix)).writeText(
            "kubrikoVersion=1.0.0\nlaunch.java=/jdk/bin/java\nlaunch.mainClass=game.MainKt\nlaunch.workingDir=${root.path}\n" +
                "launch.classpath=${root.path}\nlaunch.hotJava=/jbr/bin/java\nlaunch.hotArgumentFile=${argumentFile.path}\n" +
                "launch.hotReloadTask=hotReloadDesktopMain\nlaunch.hotLibrary=/libs/session.jar\n",
        )
        build.currentRun.finish(isSuccessful = true)
    }

    @Test
    fun theDesktopGameIsUpdatedWithWhatAnAgentChangedOnceTheUserAllowsIt() = runTest {
        val controller = controller()
        controller.playing.play()
        runCurrent()
        finishClasspathBuild()
        channel.receive(SessionMessage.Hello(protocolVersion = SessionProtocol.VERSION, mode = SessionMode.PLAY))
        controller.agentChangesCode()
        val runsBefore = build.runs.size
        controller.onProjectChanged(setOf(ProjectChange.SOURCES))
        runCurrent()
        assertTrue(controller.playing.isGameWaitingForApproval.value)
        assertEquals(1, controller.console.value.entries.count { it == ConsoleEntry.Status(WorkspaceStatus.GAME_WAITING_FOR_APPROVAL) })
        assertEquals(runsBefore, build.runs.size)
        controller.playing.runWaitingGameChange()
        runCurrent()
        assertFalse(controller.playing.isGameWaitingForApproval.value)
        assertEquals(runsBefore + 1, build.runs.size, "allowing it builds it once")
        finishClasspathBuild()
        runCurrent()
        assertTrue(build.currentRun.taskPath.endsWith("hotReloadDesktopMain"), build.currentRun.taskPath)
        controller.playing.stop()
    }

    @Test
    fun theDesktopGameIsUpdatedOnceAllowedThoughAFolderCanNotBeListedAndAnAgentStillWorks() = runTest {
        val controller = controller()
        val locked = File(root, "src/locked").apply { mkdirs() }
        try {
            locked.setReadable(false)
            assumeTrue(locked.listFiles() == null)
            controller.playing.play()
            runCurrent()
            finishClasspathBuild()
            channel.receive(SessionMessage.Hello(protocolVersion = SessionProtocol.VERSION, mode = SessionMode.PLAY))
            controller.commands.turns.begin("conversation", controller.commands.changeLog.revision)
            val runsBefore = build.runs.size
            controller.onProjectChanged(setOf(ProjectChange.SOURCES))
            runCurrent()
            assertEquals(1, controller.console.value.entries.count { it == ConsoleEntry.Status(WorkspaceStatus.GAME_WAITING_UNCOMPARED) })
            controller.playing.runWaitingGameChange()
            runCurrent()
            assertFalse(controller.playing.isGameWaitingForApproval.value)
            assertEquals(runsBefore + 1, build.runs.size)
            finishClasspathBuild()
            runCurrent()
            assertTrue(build.currentRun.taskPath.endsWith("hotReloadDesktopMain"), build.currentRun.taskPath)
        } finally {
            locked.setReadable(true)
            controller.playing.stop()
        }
    }

    @Test
    fun aGameStoppedWhileItsUpdateWaitsHasNothingWaiting() = runTest {
        val controller = controller()
        controller.playing.play()
        runCurrent()
        finishClasspathBuild()
        channel.receive(SessionMessage.Hello(protocolVersion = SessionProtocol.VERSION, mode = SessionMode.PLAY))
        controller.agentChangesCode()
        controller.onProjectChanged(setOf(ProjectChange.SOURCES))
        runCurrent()
        assertTrue(controller.playing.isGameWaitingForApproval.value)
        controller.playing.stop()
        runCurrent()
        assertFalse(controller.playing.isGameWaitingForApproval.value)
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

    @Test
    fun whatAnAgentWritesWhileTheUsersGameIsBuiltKeepsItFromStartingUntilTheyPlayAgain() = runTest {
        val controller = controller()
        controller.agentChangesCode()
        controller.playing.play()
        runCurrent()
        controller.agentChangesCode("fun main() = print(1)\n")
        finishClasspathBuild()
        runCurrent()
        assertEquals(0, gamesRun)
        assertEquals(SessionState.Idle, controller.playing.sessionState.value)
        assertEquals(1, controller.console.value.entries.count { it == ConsoleEntry.Status(WorkspaceStatus.GAME_CHANGED_BEFORE_START) })
        assertTrue(controller.commands.runApprovals.needsApproval.value)
        controller.playing.play()
        runCurrent()
        finishClasspathBuild()
        runCurrent()
        assertEquals(1, gamesRun)
    }

    @Test
    fun whatTheUserChangesWhileTheirGameIsBuiltKeepsNothingFromStarting() = runTest {
        val controller = controller()
        controller.agentChangesCode()
        controller.playing.play()
        runCurrent()
        File(root, "src/Game.kt").writeText("fun main() = Unit // The user's\n")
        finishClasspathBuild()
        runCurrent()
        assertEquals(1, gamesRun)
    }

    @Test
    fun aSceneWaitsWithWhatAnAgentWritesWhileItIsBuilt() = runTest {
        val controller = controller()
        controller.sceneEditing.open(scene)
        runCurrent()
        controller.agentChangesCode()
        finishClasspathBuild()
        runCurrent()
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.WAITING_FOR_APPROVAL), controller.sceneEditing.state.value)
        val runsBefore = build.runs.size
        controller.reloadScene()
        runCurrent()
        assertTrue(build.runs.size > runsBefore)
    }

    @Test
    fun whatATaskThatWentSilentWritesIsHeldOnceTheGamesNextChangeIsBuilt() = runTest {
        val controller = controller()
        controller.playing.play()
        runCurrent()
        finishClasspathBuild()
        channel.receive(SessionMessage.Hello(protocolVersion = SessionProtocol.VERSION, mode = SessionMode.PLAY))
        val turns = controller.commands.turns
        suspend fun turn() = controller.commands.changeLog.revision.let { revision ->
            turns.begin("conversation", revision)
            turns.end("conversation", revision)
        }
        turn()
        turns.noteLateWork("conversation", "call", emptyList(), isOver = false)
        turn()
        assertFalse(controller.commands.runApprovals.needsApproval.value)
        File(root, "src/Game.kt").writeText("fun main() = println()\n")
        val runsBefore = build.runs.size
        controller.onProjectChanged(setOf(ProjectChange.SOURCES))
        runCurrent()
        finishClasspathBuild()
        runCurrent()
        assertEquals(runsBefore + 1, build.runs.size, "it isn't reloaded")
        assertTrue(controller.playing.isGameWaitingForApproval.value)
        controller.playing.stop()
    }
}
