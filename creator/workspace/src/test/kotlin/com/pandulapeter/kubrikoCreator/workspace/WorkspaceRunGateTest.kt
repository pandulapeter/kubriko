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
import com.pandulapeter.kubrikoCreator.actors.GameStart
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
    private var gamesPlaying = 0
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
                gamesPlaying++
                try {
                    awaitCancellation()
                } finally {
                    gamesPlaying--
                }
            },
            openGitRepository = { null },
        )
    }

    private suspend fun WorkspaceController.agentChangesCode(code: String = "fun main() = println()\n", path: String = "src/Game.kt") = agentWrites(File(root, path), code)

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
        controller.playing.start(start = GameStart(), target = PlayTarget.DESKTOP, permission = RunPermission.Given)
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
        controller.playing.runWaitingCode()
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
            controller.playing.runWaitingCode()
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

    private val WorkspaceController.isWaitingForUser get() = (playing.sessionState.value as? SessionState.Starting)?.isWaitingForUser

    private fun WorkspaceController.count(status: WorkspaceStatus) = console.value.entries.count { it == ConsoleEntry.Status(status) }

    private fun hello() = channel.receive(SessionMessage.Hello(protocolVersion = SessionProtocol.VERSION, mode = SessionMode.PLAY))

    @Test
    fun whatAnAgentWritesWhileTheUsersGameIsBuiltHoldsItUntilTheyAllowIt() = runTest {
        val controller = controller()
        controller.agentChangesCode()
        controller.playing.play()
        runCurrent()
        controller.agentChangesCode("fun main() = print(1)\n")
        finishClasspathBuild()
        runCurrent()
        assertEquals(0, gamesRun)
        assertEquals(GameStartWait(), controller.playing.gameStartWait.value)
        assertEquals(true, controller.isWaitingForUser)
        controller.agentChangesCode("fun main() = print(22)\n")
        runCurrent()
        assertEquals(1, controller.count(WorkspaceStatus.GAME_START_WAITING), "one start waits once, however much changes meanwhile")
        controller.playing.runWaitingCode()
        runCurrent()
        assertNull(controller.playing.gameStartWait.value)
        assertFalse(controller.commands.runApprovals.needsApproval.value)
        finishClasspathBuild()
        runCurrent()
        assertEquals(1, gamesRun)
        controller.playing.stop()
    }

    @Test
    fun whatAnAgentWritesWhileTheAllowedGameIsBuiltHoldsItAgainUntilItIsStopped() = runTest {
        val controller = controller()
        controller.agentChangesCode()
        controller.playing.play()
        listOf("fun main() = print(1)\n", "fun main() = print(22)\n").forEach { code ->
            controller.playing.runWaitingCode()
            runCurrent()
            controller.agentChangesCode(code)
            finishClasspathBuild()
            runCurrent()
            assertNotNull(controller.playing.gameStartWait.value)
        }
        assertEquals(2, controller.count(WorkspaceStatus.GAME_START_WAITING))
        controller.playing.stop()
        runCurrent()
        assertNull(controller.playing.gameStartWait.value)
        assertEquals(SessionState.Idle, controller.playing.sessionState.value)
        assertEquals(0, gamesRun)
    }

    @Test
    fun playingAgainWhileAGameWaitsAllowsWhatIsThereAndStartsOne() = runTest {
        val controller = controller()
        controller.playing.play()
        runCurrent()
        controller.agentChangesCode("fun main() = print(1)\n")
        finishClasspathBuild()
        runCurrent()
        assertNotNull(controller.playing.gameStartWait.value)
        controller.playing.play()
        runCurrent()
        assertNull(controller.playing.gameStartWait.value, "the one that waited is gone")
        finishClasspathBuild()
        runCurrent()
        assertEquals(1, gamesRun)
        assertNull(controller.playing.gameStartWait.value)
        controller.playing.stop()
    }

    @Test
    fun closingTheProjectWhileAGameWaitsEndsThatAndTheOneThatPlays() = runTest {
        val controller = controller()
        controller.playing.play()
        runCurrent()
        finishClasspathBuild()
        hello()
        controller.playing.play()
        runCurrent()
        controller.agentChangesCode("fun main() = print(1)\n")
        finishClasspathBuild()
        runCurrent()
        assertNotNull(controller.playing.gameStartWait.value)
        val closing = controller.close()
        runCurrent()
        assertTrue(closing.isCompleted)
        assertNull(controller.playing.gameStartWait.value)
        assertEquals(1 to 0, gamesRun to gamesPlaying)
        assertTrue(build.isClosed)
    }

    @Test
    fun whatAnAgentWritesWhileTheUsersGameWaitsForAnotherBuildIsPlayedWithTheRest() = runTest {
        val controller = controller()
        controller.sceneEditing.open(scene)
        runCurrent()
        controller.playing.play()
        runCurrent()
        val runsBefore = build.runs.size
        controller.agentChangesCode()
        finishClasspathBuild()
        runCurrent()
        assertTrue(build.runs.size > runsBefore)
        finishClasspathBuild()
        runCurrent()
        assertEquals(1, gamesRun)
        assertNull(controller.playing.gameStartWait.value)
        controller.playing.stop()
    }

    @Test
    fun aGameThatIsToStartOnceTheAssistantIsDoneStartsThenOnce() = runTest {
        val controller = controller()
        controller.playing.play()
        runCurrent()
        val turns = controller.commands.turns
        val revision = controller.commands.changeLog.revision
        turns.begin("conversation", revision)
        File(root, "src/Game.kt").writeText("fun main() = print(1)\n")
        finishClasspathBuild()
        runCurrent()
        assertEquals(GameStartWait(isAssistantAtWork = true), controller.playing.gameStartWait.value)
        controller.playing.playOnceAssistantIsDone()
        runCurrent()
        assertEquals(GameStartWait(isAssistantAtWork = true, startsOnceAssistantIsDone = true), controller.playing.gameStartWait.value)
        File(root, "src/Game.kt").writeText("fun main() = print(22)\n")
        val runsBefore = build.runs.size
        turns.end("conversation", revision)
        runCurrent()
        assertEquals(runsBefore + 1, build.runs.size)
        assertNull(controller.playing.gameStartWait.value)
        finishClasspathBuild()
        runCurrent()
        assertEquals(1, gamesRun)
        controller.playing.stop()
    }

    @Test
    fun aGameThatWaitsStartsOnceNothingIsLeftToAllow() = runTest {
        val controller = controller()
        controller.playing.play()
        runCurrent()
        controller.agentChangesCode("fun main() = print(1)\n")
        finishClasspathBuild()
        runCurrent()
        assertNotNull(controller.playing.gameStartWait.value)
        controller.agentChangesCode("fun main() = Unit\n")
        runCurrent()
        assertNull(controller.playing.gameStartWait.value)
        finishClasspathBuild()
        runCurrent()
        assertEquals(1, gamesRun)
        controller.playing.stop()
    }

    @Test
    fun aGameThatPlaysGoesOnWhileTheUsersNextOneWaits() = runTest {
        val controller = controller()
        controller.playing.play()
        runCurrent()
        finishClasspathBuild()
        hello()
        controller.playing.play()
        runCurrent()
        controller.agentChangesCode("fun main() = print(1)\n")
        finishClasspathBuild()
        runCurrent()
        assertNotNull(controller.playing.gameStartWait.value)
        assertEquals(1 to 1, gamesRun to gamesPlaying)
        controller.playing.runWaitingCode()
        runCurrent()
        finishClasspathBuild()
        runCurrent()
        assertEquals(0, gamesPlaying, "it ends before what it runs from is built again")
        finishClasspathBuild()
        runCurrent()
        assertEquals(2 to 1, gamesRun to gamesPlaying)
        controller.playing.stop()
    }

    @Test
    fun aGameThatWouldStartAgainForAChangePlaysOnWhileWhatAnAgentWroteWaits() = runTest {
        val controller = controller()
        controller.playing.play()
        runCurrent()
        finishClasspathBuild()
        hello()
        controller.onProjectChanged(setOf(ProjectChange.SOURCES))
        runCurrent()
        finishClasspathBuild()
        runCurrent()
        assertTrue(build.currentRun.taskPath.endsWith("hotReloadDesktopMain"), build.currentRun.taskPath)
        controller.agentChangesCode("fun main() = print(1)\n")
        build.currentRun.finish(isSuccessful = false)
        runCurrent()
        assertNotNull(controller.playing.gameStartWait.value)
        assertEquals(1, gamesPlaying)
        controller.playing.runWaitingCode()
        runCurrent()
        repeat(2) {
            finishClasspathBuild()
            runCurrent()
        }
        assertEquals(2 to 1, gamesRun to gamesPlaying)
        controller.playing.stop()
    }

    @Test
    fun buildFilesAnAgentChangesDuringABuildAreSaidAfterIt() = runTest {
        val controller = controller()
        controller.playing.play()
        runCurrent()
        controller.agentChangesCode("plugins { }\n", path = "build.gradle.kts")
        finishClasspathBuild()
        runCurrent()
        assertEquals(1, controller.count(WorkspaceStatus.BUILD_FILES_CHANGED))
        assertNotNull(controller.playing.gameStartWait.value)
        controller.playing.runWaitingCode()
        runCurrent()
        finishClasspathBuild()
        runCurrent()
        assertEquals(1, controller.count(WorkspaceStatus.BUILD_FILES_CHANGED), "they were allowed before the second build")
        controller.playing.stop()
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
    fun whatATaskThatWentSilentWritesIsHeldBeforeTheGamesNextChangeIsBuilt() = runTest {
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
        assertEquals(runsBefore, build.runs.size, "it is neither built nor reloaded")
        assertTrue(controller.playing.isGameWaitingForApproval.value)
        controller.playing.stop()
    }
}
