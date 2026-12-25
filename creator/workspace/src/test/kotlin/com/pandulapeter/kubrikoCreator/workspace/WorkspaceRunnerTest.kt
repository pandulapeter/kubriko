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

import com.pandulapeter.kubriko.creatorSession.protocol.ImageRegion
import com.pandulapeter.kubriko.creatorSession.protocol.KeyHold
import com.pandulapeter.kubriko.creatorSession.protocol.SessionCommand
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMessage
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubriko.creatorSession.protocol.SessionProtocol
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.commands.GameEntryPoint
import com.pandulapeter.kubrikoCreator.commands.GameStep
import com.pandulapeter.kubrikoCreator.commands.HeldKeys
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.ProjectRunner
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.commands.ScreenRegion
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.session.GameLaunch
import com.pandulapeter.kubrikoCreator.session.GameLaunchPreparation
import com.pandulapeter.kubrikoCreator.session.GameProcess
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceRunnerTest {
    private val channel = FakeSessionChannel()
    private val console = ConsoleLog()
    private val launch = GameLaunch(File("/java"), "M", File("/game"), emptyList(), listOf(File("/game/classes")))
    private val classpathFile = File("/settings/session/build-classpath.txt")

    /**
     * Runs the tasks the runner asks for, which last until each is finished or cancelled.
     */
    private val build = FakeProjectBuild()
    private val tasks = mutableListOf<Pair<String, Map<String, String>>>()
    private val runTask: suspend (String, Map<String, String>) -> Boolean = { taskName, properties ->
        tasks += taskName to properties
        build.run(taskName, emptyList()) {}
    }
    private lateinit var sessions: SessionController

    /**
     * How the game played ends, if it does by itself.
     */
    private val gameExit = CompletableDeferred<GameProcess.Exit>()
    private var gamesRun = 0

    /**
     * What a game stopped waits for before it is gone.
     */
    private var isGone = CompletableDeferred(Unit)

    private fun TestScope.createRunner(): WorkspaceRunner {
        sessions = SessionController(
            channel = channel,
            console = console,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            builds = FakeProjectBuilds(),
            runGame = { _, _ ->
                gamesRun++
                try {
                    gameExit.await()
                } finally {
                    withContext(NonCancellable) { isGone.await() }
                }
            },
        )
        val startSession: (GameStart, PlayTarget, RunPermission, EntryPoint?) -> Unit = { start, _, permission, entryPoint ->
            startedFrom += entryPoint
            sessions.play(start, permission) { GameLaunchPreparation.Ready(launch) }
        }
        return WorkspaceRunner(
            sessions = sessions,
            startSession = startSession,
            builds = FakeProjectBuilds(runTask = runTask),
            console = console,
            classpathFile = classpathFile,
            rootDirectory = File("/game"),
            tools = toolRuns(),
            entryPoints = { entryPoints },
            knownEntryPoints = { entryPoints },
        )
    }

    private val editor = EntryPoint(EntryPoint.Kind.DESKTOP, ":tools:editor", File("/game/tools/editor"), isTool = true)
    private val game = EntryPoint(EntryPoint.Kind.DESKTOP, ":app:desktop", File("/game/app/desktop"))
    private val demo = EntryPoint(EntryPoint.Kind.DESKTOP, ":app:demo", File("/game/app/demo"), name = "Demo")
    private var entryPoints: EntryPoints? = entryPointsOf(listOf(game, demo, editor))

    /**
     * What each game was asked to start from, in order.
     */
    private val startedFrom = mutableListOf<EntryPoint?>()

    /**
     * Its tools are built, but have no main class to run.
     */
    private fun TestScope.toolRuns() = ToolRuns(
        rootDirectory = testDirectory(),
        builds = FakeProjectBuilds(),
        runTool = { _, _, _ -> awaitCancellation() },
        permission = { RunPermission.Given },
        console = console,
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        ioDispatcher = UnconfinedTestDispatcher(testScheduler),
    )

    @Test
    fun aToolIsRunByItsNameWithWhatTheConsoleShowed() = runTest {
        val runner = createRunner()
        assertEquals(listOf("tools:editor"), runner.tools())
        val result = runner.runTool("tools:editor")
        assertFalse(result.isSuccessful)
        assertEquals(listOf(ConsoleEntry.Status(WorkspaceStatus.TOOL_WITHOUT_MAIN_CLASS, isError = true, arguments = listOf("tools:editor"))), result.console)
        assertEquals(emptyList(), runner.runningTools())
        assertFalse(runner.stopTool("tools:editor").isSuccessful)
        assertFalse(runner.runTool("tools:gone").isSuccessful)
        entryPoints = null
        assertEquals(null, runner.tools())
        assertEquals(null, runner.gameEntryPoints())
    }

    @Test
    fun theGameStartsFromTheEntryPointNamedUnlessItIsGone() = runTest {
        val runner = createRunner()
        assertEquals(
            listOf(
                GameEntryPoint("desktop:app:desktop", PlayTarget.Kind.DESKTOP, isChosen = true),
                GameEntryPoint("desktop:app:demo", PlayTarget.Kind.DESKTOP, name = "Demo"),
            ),
            runner.gameEntryPoints(),
            "a tool isn't one of the game's",
        )
        assertFalse(runner.startGame(entryPoint = "desktop:app:gone").isSuccessful)
        assertFalse(runner.play(durationInMilliseconds = 10, entryPoint = "desktop:app:gone").isSuccessful)
        assertEquals(emptyList(), startedFrom)
        val started = async { runner.startGame(entryPoint = "desktop:app:demo") }
        runCurrent()
        assertEquals(listOf<EntryPoint?>(demo), startedFrom)
        started.cancel()
    }

    private fun hello(protocolVersion: Int = SessionProtocol.VERSION) = channel.receive(SessionMessage.Hello(protocolVersion = protocolVersion, mode = SessionMode.PLAY))

    private fun log(message: String) = SessionMessage.Log(id = message, message = message, details = null, source = null, timestamp = 0L, importance = "LOW")

    private suspend fun TestScope.startGame(runner: WorkspaceRunner, protocolVersion: Int = SessionProtocol.VERSION): ProjectRunner.RunResult {
        val started = async { runner.startGame(start = GameStart()) }
        runCurrent()
        hello(protocolVersion)
        return started.await()
    }

    @Test
    fun aGameThatMayNoLongerStartOnceItIsBuiltIsNotRun() = runTest { assertNotRunUnlessItMay { runner, permission -> runner.startGame(permission = permission) } }

    @Test
    fun aGameThatMayNoLongerStartOnceItIsBuiltIsNotPlayedForAWhileEither() =
        runTest { assertNotRunUnlessItMay { runner, permission -> runner.play(durationInMilliseconds = 2_000, permission = permission) } }

    private suspend fun TestScope.assertNotRunUnlessItMay(run: suspend (runner: WorkspaceRunner, permission: RunPermission) -> ProjectRunner.RunResult) {
        val runner = createRunner()
        val answer = CompletableDeferred<Boolean>()
        val started = async { run(runner, FakeRunPermission { answer.await() }) }
        runCurrent()
        assertFalse(started.isCompleted)
        answer.complete(false)
        assertFalse(started.await().isSuccessful)
        assertEquals(0, gamesRun)
        assertEquals(SessionState.Idle, sessions.state.value)
    }

    @Test
    fun aBuildThatMayNotRunOnceItsTurnCameIsNotRun() = runTest {
        val result = createRunner().build(FakeRunPermission { false })
        assertFalse(result.isSuccessful)
        assertEquals(emptyList(), tasks)
    }

    @Test
    fun theBuildToolCompilesAndReturnsTheProblemsItReported() = runTest {
        val runner = createRunner()
        val result = async { runner.build() }
        runCurrent()
        assertEquals(
            listOf(SessionInitScript.CLASSPATH_TASK_NAME to mapOf("kubrikoCreatorMode" to "classpath", "kubrikoCreatorClasspathFile" to classpathFile.absolutePath)),
            tasks,
        )
        console.append(ConsoleEntry.Problem("Unresolved reference: speed", null))
        build.currentRun.finish(isSuccessful = false)
        assertEquals(ProjectRunner.RunResult(isSuccessful = false, console = listOf(ConsoleEntry.Problem("Unresolved reference: speed", null))), result.await())
    }

    @Test
    fun thePlayToolPlaysForAWhileOnceTheGameIsUpAndReturnsWhatItLogged() = runTest {
        val runner = createRunner()
        channel.receive(log("Before"))
        val result = async { runner.play(durationInMilliseconds = 2_000) }
        runCurrent()
        assertIs<SessionState.Starting>(sessions.state.value)
        advanceTimeBy(10_000)
        assertFalse(result.isCompleted)
        hello()
        channel.receive(log("Ball bounced"))
        runCurrent()
        advanceTimeBy(1_999)
        assertFalse(result.isCompleted)
        advanceTimeBy(2)
        assertEquals(
            ProjectRunner.RunResult(
                isSuccessful = true,
                console = listOf(
                    ConsoleEntry.Status(WorkspaceStatus.SESSION_STARTED),
                    ConsoleEntry.Log(message = "Ball bounced", source = null, isImportant = false),
                    ConsoleEntry.Status(WorkspaceStatus.SESSION_STOPPED),
                ),
            ),
            result.await(),
        )
        assertEquals(SessionState.Idle, sessions.state.value)
    }

    @Test
    fun aGameStartedWhileTheOneStoppedStillEndsIsUpOnlyOnceItSaysSo() = runTest {
        val runner = createRunner()
        assertTrue(startGame(runner).isSuccessful)
        isGone = CompletableDeferred()
        sessions.stop()
        val started = async { runner.startGame(start = GameStart()) }
        runCurrent()
        assertFalse(started.isCompleted, "the game stopped, which is still ending, isn't the new one")
        isGone.complete(Unit)
        runCurrent()
        assertFalse(started.isCompleted, "the new game hasn't said it is up")
        hello()
        assertTrue(started.await().isSuccessful)
    }

    @Test
    fun aGameThatPlaysGoesOnWhenTheToolsNextOneMayNotStart() = runTest {
        val runner = createRunner()
        assertTrue(startGame(runner).isSuccessful)
        assertFalse(runner.startGame(permission = FakeRunPermission { false }).isSuccessful)
        assertFalse(runner.play(durationInMilliseconds = 2_000, permission = FakeRunPermission { false }).isSuccessful)
        assertEquals(SessionState.Running(SessionMode.PLAY), sessions.state.value)
        assertEquals(1, gamesRun)
        assertTrue(runner.stopGame().isSuccessful)
    }

    @Test
    fun thePlayToolLeavesAGameTheUserStartedMeanwhileAlone() = runTest {
        val runner = createRunner()
        val result = async { runner.play(durationInMilliseconds = 2_000) }
        runCurrent()
        hello()
        sessions.play(start = GameStart()) { GameLaunchPreparation.Ready(launch) }
        hello()
        assertTrue(result.await().isSuccessful)
        assertEquals(SessionState.Running(SessionMode.PLAY), sessions.state.value)
        assertEquals(2, gamesRun)
        sessions.stop()
    }

    @Test
    fun thePlayToolReportsAGameThatNeverStarted() = runTest {
        val runner = createRunner()
        val result = async { runner.play(durationInMilliseconds = 2_000) }
        runCurrent()
        gameExit.complete(GameProcess.Exit(1, emptyList()))
        assertFalse(result.await().isSuccessful)
    }

    @Test
    fun sessionsOfTheFirstProtocolVersionStillRunButCantBePlayedByTools() = runTest {
        val runner = createRunner()
        assertTrue(startGame(runner, protocolVersion = 1).isSuccessful)
        assertEquals(SessionState.Running(SessionMode.PLAY), sessions.state.value)
        assertTrue(channel.sent.isEmpty())
        assertEquals(GameStep.Unsupported, runner.pressKeys(listOf("LEFT"), durationInMilliseconds = 100))
    }

    @Test
    fun theGameToolsPlayTheRunningGameAndBringItToTheFrontFirst() = runTest {
        val runner = createRunner()
        assertEquals(GameStep.NotPlaying, runner.pressKeys(listOf("LEFT"), durationInMilliseconds = 100))
        assertTrue(startGame(runner).isSuccessful)
        channel.answer = { command ->
            if (command is SessionCommand.PressKeys) channel.receive(SessionMessage.Log(id = "1", message = "Paddle moved", details = null, source = "Paddle", timestamp = 0L, importance = "LOW"))
            SessionMessage.CommandDone(command.id)
        }
        val pressed = async { runner.pressKeys(listOf("LEFT", "SPACE"), durationInMilliseconds = 200) }
        runCurrent()
        assertEquals(listOf(ConsoleEntry.Log(message = "Paddle moved", source = "Paddle", isImportant = false)), assertIs<GameStep.Done>(pressed.await()).console)
        assertEquals(listOf("LEFT", "SPACE"), channel.sent.filterIsInstance<SessionCommand.PressKeys>().single().keys)
        assertEquals(200L, channel.sent.filterIsInstance<SessionCommand.PressKeys>().single().durationInMilliseconds)
        assertIs<SessionCommand.BringToFront>(channel.sent[channel.sent.indexOfFirst { it is SessionCommand.PressKeys } - 1])
        assertEquals(5_000L, channel.sent.filterIsInstance<SessionCommand.AwaitActorsDrawn>().single().timeoutInMilliseconds)
        channel.answer = { command ->
            when (command) {
                is SessionCommand.CaptureScreen -> SessionMessage.Screenshot(command.id, Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3)))
                else -> SessionMessage.CommandDone(command.id)
            }
        }
        assertEquals(listOf<Byte>(1, 2, 3), assertIs<GameStep.Done>(runner.captureScreen()).png?.toList())
        assertEquals(1280, channel.sent.filterIsInstance<SessionCommand.CaptureScreen>().single().maximumWidth)
        channel.answer = { command -> if (command is SessionCommand.CaptureScreen) SessionMessage.CommandFailed(command.id, "The game hasn't drawn anything yet.") else SessionMessage.CommandDone(command.id) }
        assertEquals(GameStep.Failed("The game hasn't drawn anything yet."), runner.captureScreen())
        assertTrue(runner.stopGame().isSuccessful, "the game was running")
        assertEquals(SessionState.Idle, sessions.state.value)
    }

    @Test
    fun stepsArePlayedAsOneCommandOrOneAtATimeBySessionsOlderThanIt() = runTest {
        val runner = createRunner()
        assertTrue(startGame(runner).isSuccessful)
        channel.answer = { command ->
            when (command) {
                is SessionCommand.PressKeySteps -> SessionMessage.Screenshot(command.id, "AQID")
                else -> SessionMessage.CommandDone(command.id)
            }
        }
        val steps = listOf(HeldKeys(listOf("UP"), 100), HeldKeys(emptyList(), 20), HeldKeys(listOf("SPACE"), 50))
        assertEquals(listOf<Byte>(1, 2, 3), assertIs<GameStep.Done>(runner.pressKeySteps(steps, isCapturing = true)).png?.toList())
        assertEquals(
            SessionCommand.PressKeySteps(channel.sent.filterIsInstance<SessionCommand.PressKeySteps>().single().id, listOf(KeyHold(listOf("UP"), 100), KeyHold(emptyList(), 20), KeyHold(listOf("SPACE"), 50)), 1280),
            channel.sent.filterIsInstance<SessionCommand.PressKeySteps>().single(),
        )
        runner.stopGame()
        assertTrue(startGame(runner, protocolVersion = 3).isSuccessful)
        channel.sent.clear()
        channel.answer = { command ->
            when (command) {
                is SessionCommand.CaptureScreen -> SessionMessage.Screenshot(command.id, "AQID")
                else -> SessionMessage.CommandDone(command.id)
            }
        }
        assertEquals(listOf<Byte>(1, 2, 3), assertIs<GameStep.Done>(runner.pressKeySteps(steps, isCapturing = true)).png?.toList())
        assertEquals(listOf(listOf("UP"), listOf("SPACE")), channel.sent.filterIsInstance<SessionCommand.PressKeys>().map { it.keys })
        assertEquals(1, channel.sent.filterIsInstance<SessionCommand.CaptureScreen>().size)
    }

    @Test
    fun actorsAreCapturedWithWhereTheyAreOnlyBySessionsThatCanFindThem() = runTest {
        val runner = createRunner()
        assertTrue(startGame(runner).isSuccessful)
        channel.answer = { command ->
            when (command) {
                is SessionCommand.CaptureActors -> SessionMessage.ActorsCaptured(command.id, "AQID", ImageRegion(0.1f, 0.2f, 0.3f, 0.4f))
                else -> SessionMessage.CommandDone(command.id)
            }
        }
        val captured = assertIs<GameStep.Done>(runner.captureActors(listOf("Enemy", "Bat")))
        assertEquals(ScreenRegion(0.1f, 0.2f, 0.3f, 0.4f), captured.region)
        assertEquals(listOf<Byte>(1, 2, 3), captured.png?.toList())
        assertEquals(listOf("Enemy", "Bat"), channel.sent.filterIsInstance<SessionCommand.CaptureActors>().single().actorTypes)
        runner.stopGame()
        assertTrue(startGame(runner, protocolVersion = 3).isSuccessful)
        assertEquals(GameStep.Unsupported, runner.captureActors(listOf("Enemy")))
    }

    @Test
    fun aGameThatDoesntAnswerIsReported() = runTest {
        val runner = createRunner()
        startGame(runner)
        channel.answer = { null }
        val waited = async { runner.wait(durationInMilliseconds = 500) }
        runCurrent()
        advanceTimeBy(20_000)
        assertEquals(GameStep.NoAnswer, waited.await())
    }

    @Test
    fun aStepWhoseBringToFrontFailedStopsThere() = runTest {
        val runner = createRunner()
        startGame(runner)
        channel.sent.clear()
        channel.answer = { command -> SessionMessage.CommandFailed(command.id, "The window is gone.") }
        assertEquals(GameStep.Failed("The window is gone."), runner.pressKeys(listOf("LEFT"), durationInMilliseconds = 100))
        assertIs<SessionCommand.BringToFront>(channel.sent.single())
    }

    @Test
    fun aScreenshotIsDecodedFromBase64() = runTest {
        val runner = createRunner()
        startGame(runner)
        channel.answer = { command ->
            when (command) {
                is SessionCommand.CaptureScreen -> SessionMessage.Screenshot(command.id, "AQID")
                else -> SessionMessage.CommandDone(command.id)
            }
        }
        assertEquals(listOf<Byte>(1, 2, 3), assertIs<GameStep.Done>(runner.captureScreen()).png?.toList())
    }

    @Test
    fun stopGameWithoutAGameReportsFailure() = runTest {
        assertEquals(ProjectRunner.RunResult(isSuccessful = false, console = emptyList()), createRunner().stopGame())
    }

    @Test
    fun theGameToolsDontReachAGameElsewhere() = runTest {
        val runner = createRunner()
        sessions.playElsewhere(PlayTarget.WEB) { progress ->
            progress.onUp()
            awaitCancellation()
        }
        assertEquals(GameStep.Elsewhere(PlayTarget.WEB), runner.pressKeys(listOf("A"), 100))
        assertEquals(GameStep.Elsewhere(PlayTarget.WEB), runner.wait(100))
        assertEquals(GameStep.Elsewhere(PlayTarget.WEB), runner.captureScreen())
        assertTrue(channel.sent.isEmpty())
        sessions.stop()
    }
}
