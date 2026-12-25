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

import com.pandulapeter.kubriko.creatorSession.protocol.SessionCommand
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMessage
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubriko.creatorSession.protocol.SessionProtocol
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.session.GameLaunch
import com.pandulapeter.kubrikoCreator.session.GameLaunchPreparation
import com.pandulapeter.kubrikoCreator.session.GameProcess
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import kotlinx.coroutines.CancellationException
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
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SessionControllerTest {
    private val channel = FakeSessionChannel()
    private val console = ConsoleLog()
    private val builds = FakeProjectBuilds()

    private val launch = GameLaunch(File("/java"), "M", File("/game"), emptyList(), listOf(File("/game/classes")))
    private val games = mutableListOf<Game>()

    /**
     * A game the controller plays, which lasts until it ends with [exit] or is cancelled.
     */
    private class Game(val launch: GameLaunch, val properties: Map<String, String>) {
        val exit = CompletableDeferred<GameProcess.Exit>()
        var isCancelled = false
    }

    private fun TestScope.createController(
        runGame: suspend (GameLaunch, Map<String, String>) -> GameProcess.Exit = { launch, properties ->
            val game = Game(launch, properties).also { games += it }
            try {
                game.exit.await()
            } catch (exception: CancellationException) {
                game.isCancelled = true
                throw exception
            }
        },
        isFirstBuild: suspend (PlayTarget, EntryPoint?) -> Boolean = { _, _ -> false },
        onEnding: () -> Unit = {},
    ) = SessionController(
        channel = channel,
        console = console,
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        builds = builds,
        runGame = runGame,
        isFirstBuild = isFirstBuild,
        onEnding = onEnding,
    )

    private fun SessionController.play(start: GameStart = GameStart()) = play(start) { GameLaunchPreparation.Ready(launch) }

    /**
     * Restarts the game as [GameReloader] does, with the hold that compiled the project, which is free again once this is over.
     */
    private fun TestScope.restarting(controller: SessionController, permission: RunPermission = RunPermission.Given) =
        async(UnconfinedTestDispatcher(testScheduler)) { builds.holding { controller.restart(it, permission) } }

    private fun SessionController.assertStarting(target: PlayTarget, message: String? = null) = assertEquals(target, assertIs<SessionState.Starting>(state.value, message).target, message)

    private val statuses get() = console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().map { it.text }

    private fun hello(protocolVersion: Int = SessionProtocol.VERSION) = channel.receive(SessionMessage.Hello(protocolVersion = protocolVersion, mode = SessionMode.PLAY))

    @Test
    fun aHelloInTheCurrentProtocolMarksTheSessionAsRunning() = runTest {
        val controller = createController()
        controller.play()
        hello()
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
        assertEquals(WorkspaceStatus.SESSION_STARTED, statuses.last())
    }

    @Test
    fun aHelloInANewerProtocolStillRunsTheSession() = runTest {
        val controller = createController()
        controller.play()
        hello(protocolVersion = SessionProtocol.VERSION + 1)
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aHelloInAnInvalidProtocolStopsTheSession() = runTest {
        val controller = createController()
        controller.play()
        hello(protocolVersion = 0)
        assertTrue(games.last().isCancelled)
        assertEquals(SessionState.Idle, controller.state.value)
        assertContains(console.lines.value.entries, ConsoleEntry.Status(WorkspaceStatus.UNSUPPORTED_PROTOCOL, isError = true))
    }

    @Test
    fun logsOfTheSessionAppearInTheConsole() = runTest {
        createController()
        channel.receive(SessionMessage.Log(id = "1", message = "Started", details = null, source = "Game", timestamp = 0L, importance = "HIGH"))
        channel.receive(SessionMessage.Log(id = "2", message = "Ticking", details = null, source = null, timestamp = 0L, importance = "LOW"))
        assertEquals(
            listOf(
                ConsoleEntry.Log(message = "Started", source = "Game", isImportant = true),
                ConsoleEntry.Log(message = "Ticking", source = null, isImportant = false),
            ),
            console.lines.value.entries,
        )
    }

    @Test
    fun onlyTheFirstImportantLineTheGameLogsOnceItIsUpCountsAsItsFirst() = runTest {
        val controller = createController()
        fun log(message: String, importance: String = "HIGH") = channel.receive(SessionMessage.Log(id = message, message = message, details = null, source = null, timestamp = 0L, importance = importance))
        controller.play()
        hello()
        log("First run")
        controller.play()
        log("Left over from the first run")
        hello()
        log("Where its story is", importance = "LOW")
        log("Second run")
        val lines = console.lines.value
        val firstLog = lines.entries[(checkNotNull(lines.firstLogNumber) - lines.firstNumber).toInt()]
        assertEquals(ConsoleEntry.Log(message = "Second run", source = null, isImportant = true), firstLog)
    }

    @Test
    fun aSessionFailureAppearsInTheConsoleInTheSessionsWords() = runTest {
        createController()
        channel.receive(SessionMessage.Failure(message = "No entry point."))
        assertEquals(listOf(ConsoleEntry.SessionFailure("No entry point.")), console.lines.value.entries)
    }

    @Test
    fun aSessionThatExitsOnItsOwnEndsQuietly() = runTest {
        val controller = createController()
        controller.play()
        games.last().exit.complete(GameProcess.Exit(0, emptyList()))
        assertEquals(listOf(WorkspaceStatus.SESSION_ENDED), statuses)
        assertEquals(SessionState.Idle, controller.state.value)
    }

    @Test
    fun stoppingCancelsTheRunningSession() = runTest {
        val controller = createController()
        controller.play()
        controller.stop()
        assertTrue(games.last().isCancelled)
        assertEquals(WorkspaceStatus.SESSION_STOPPED, statuses.last())
        assertEquals(SessionState.Idle, controller.state.value)
    }

    @Test
    fun aHelloOfAGameStoppedBeforeItWasUpLeavesNoSessionRunning() = runTest {
        val controller = createController()
        controller.play()
        controller.stop()
        hello()
        assertEquals(SessionState.Idle, controller.state.value)
        assertEquals(WorkspaceStatus.SESSION_STOPPED, statuses.last())
        hello(protocolVersion = 0)
        assertEquals(WorkspaceStatus.SESSION_STOPPED, statuses.last())
    }

    @Test
    fun aLateHelloOfTheGameBeingReplacedDoesNotCountForTheNextOne() = runTest {
        val isGone = CompletableDeferred<Unit>()
        var preparationCount = 0
        val prepareLaunch: suspend (BuildHold) -> GameLaunchPreparation = {
            if (++preparationCount == 1) {
                try {
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) { isGone.await() }
                }
            }
            GameLaunchPreparation.Ready(launch)
        }
        val controller = createController()
        controller.play(start = GameStart(), prepareLaunch = prepareLaunch)
        controller.play(start = GameStart(), prepareLaunch = prepareLaunch)
        hello()
        controller.assertStarting(PlayTarget.DESKTOP)
        assertFalse(WorkspaceStatus.SESSION_STARTED in statuses)
        isGone.complete(Unit)
        hello()
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aLateHelloOfADesktopGameDoesNotCountForTheGameElsewhereThatReplacedIt() = runTest {
        val controller = createController()
        controller.play()
        controller.playElsewhere(PlayTarget.WEB) { awaitCancellation() }
        hello()
        controller.assertStarting(PlayTarget.WEB)
        assertFalse(WorkspaceStatus.SESSION_STARTED in statuses)
    }

    @Test
    fun stoppingWithoutASessionDoesNothing() = runTest {
        val controller = createController()
        controller.stop()
        assertTrue(console.lines.value.entries.isEmpty())
    }

    @Test
    fun startingASessionReplacesTheRunningOne() = runTest {
        val controller = createController()
        controller.play()
        controller.play()
        assertEquals(2, games.size)
        assertTrue(games[0].isCancelled, "the first session")
        assertFalse(games.last().isCancelled)
        controller.assertStarting(PlayTarget.DESKTOP)
    }

    /**
     * Games that take until [isGone] to end once they are stopped.
     */
    private fun TestScope.createControllerOfSlowlyEndingGames(isGone: CompletableDeferred<Unit>) = createController(
        runGame = { launch, properties ->
            val game = Game(launch, properties).also { games += it }
            try {
                game.exit.await()
            } finally {
                withContext(NonCancellable) { isGone.await() }
                game.isCancelled = true
            }
        },
    )

    @Test
    fun aSessionReplacedTwiceIsWaitedForByTheThirdWhichStaysRunning() = runTest {
        val isGone = CompletableDeferred<Unit>()
        val controller = createControllerOfSlowlyEndingGames(isGone)
        controller.play()
        controller.play()
        controller.play()
        assertEquals(1, games.size, "the first game is still ending")
        isGone.complete(Unit)
        assertEquals(2, games.size, "the second was replaced before its turn came")
        hello()
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
        runCurrent()
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aGameStoppedOrReplacedDoesntCountAsRunningWhileItEnds() = runTest {
        val isGone = CompletableDeferred<Unit>()
        val controller = createControllerOfSlowlyEndingGames(isGone)
        controller.play()
        hello()
        controller.play()
        controller.assertStarting(PlayTarget.DESKTOP)
        assertEquals(GameAnswer.NotPlaying, controller.request(1_000) { SessionCommand.BringToFront(it) }, "the game replaced takes no commands")
        controller.stop()
        assertEquals(SessionState.Idle, controller.state.value)
        controller.play()
        isGone.complete(Unit)
        controller.assertStarting(PlayTarget.DESKTOP, "the end of the first game is not the end of the last one")
        assertEquals(2, games.size)
        hello()
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aGameElsewhereThatSaysItIsUpAfterItWasReplacedDoesntCount() = runTest {
        val controller = createController()
        var onUp: (() -> Unit)? = null
        controller.playElsewhere(PlayTarget.WEB) { progress ->
            onUp = progress::onUp
            awaitCancellation()
        }
        controller.play()
        checkNotNull(onUp).invoke()
        controller.assertStarting(PlayTarget.DESKTOP)
        assertFalse(WorkspaceStatus.SESSION_STARTED in statuses)
    }

    @Test
    fun closingWaitsForAGameThatWasReplacedAndIsStillEnding() = runTest {
        val isGone = CompletableDeferred<Unit>()
        val controller = createControllerOfSlowlyEndingGames(isGone)
        controller.play()
        controller.play()
        val closing = async(UnconfinedTestDispatcher(testScheduler)) { controller.closeAndJoin() }
        assertFalse(closing.isCompleted)
        isGone.complete(Unit)
        closing.await()
        assertEquals(listOf(true), games.map { it.isCancelled })
    }

    @Test
    fun stoppingWaitsForAGameThatWasReplacedAndIsStillEnding() = runTest {
        val isGone = CompletableDeferred<Unit>()
        val controller = createControllerOfSlowlyEndingGames(isGone)
        controller.play()
        hello()
        controller.play()
        val stopping = async(UnconfinedTestDispatcher(testScheduler)) { controller.stopAndAwait() }
        assertFalse(stopping.isCompleted)
        isGone.complete(Unit)
        assertTrue(stopping.await())
        assertEquals(listOf(true), games.map { it.isCancelled })
    }

    @Test
    fun aSessionsEndIsToldAsSoonAsItIsStoppedReplacedOrOver() = runTest {
        val statesAtEnd = mutableListOf<SessionState>()
        lateinit var controller: SessionController
        controller = createController(onEnding = { statesAtEnd += controller.state.value })
        controller.play()
        hello()
        statesAtEnd.clear()
        controller.play()
        assertIs<SessionState.Starting>(statesAtEnd.first(), "the game replaced doesn't count any more")
        hello()
        statesAtEnd.clear()
        controller.stop()
        assertTrue(statesAtEnd.isNotEmpty())
        controller.play()
        statesAtEnd.clear()
        games.last().exit.complete(GameProcess.Exit(0, emptyList()))
        assertEquals(1, statesAtEnd.size)
    }

    @Test
    fun restartPlaysFromTheSceneAndTheBeatOfTheLastPlay() = runTest {
        val controller = createController()
        controller.play(start = GameStart(scene = "levels/1-1", beat = "FeedTheDucks"))
        hello()
        restarting(controller)
        hello()
        val properties = mapOf("kubriko.creator.port" to "4242", "kubriko.creator.logging" to "true", "kubriko.creator.scene" to "levels/1-1", "kubriko.creator.beat" to "FeedTheDucks")
        assertEquals(List(2) { launch to properties }, games.map { it.launch to it.properties })
    }

    @Test
    fun aGameThatPlaysOnAfterAPlayThatFailedIsStartedAgainAsItWas() = runTest {
        val controller = createController()
        controller.play(start = GameStart(scene = "levels/1-1"))
        hello()
        controller.play(start = GameStart(scene = "levels/1-2"), compile = { false }) { error("It doesn't compile.") }
        restarting(controller)
        assertEquals(List(2) { "levels/1-1" }, games.map { it.properties["kubriko.creator.scene"] })
    }

    @Test
    fun restartPreparesTheGameAsTheLastPlayDid() = runTest {
        var preparationCount = 0
        val controller = createController()
        controller.play(
            start = GameStart(),
            compile = { error("The hold given compiled it.") },
            prepareLaunch = {
                preparationCount++
                if (preparationCount == 1) GameLaunchPreparation.Ready(launch) else GameLaunchPreparation.Failed
            },
        )
        hello()
        restarting(controller).await()
        assertEquals(2, preparationCount)
        assertEquals(1, games.size)
        assertEquals(SessionState.Idle, controller.state.value)
    }

    @Test
    fun nothingElseIsBuiltFromTheBuildOfARestartUntilTheGameIsUp() = runTest {
        val controller = createController()
        controller.play()
        hello()
        val restart = restarting(controller)
        val other = async(UnconfinedTestDispatcher(testScheduler)) { builds.holding { games.size } }
        assertEquals(2, games.size)
        assertFalse(restart.isCompleted)
        assertFalse(other.isCompleted)
        hello()
        assertTrue(restart.isCompleted)
        assertEquals(2, other.await())
        assertEquals(3, builds.holdCount, "the restart took no hold of its own")
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aRestartTheUserIsAskedAboutKeepsNoBuildWaitingAndLeavesTheGamePlaying() = runTest {
        val controller = createController()
        controller.play()
        hello()
        val answer = CompletableDeferred<Boolean>()
        var isAllowed = false
        val restart = restarting(controller, FakeRunPermission(whenAsked = { answer.await().also { isAllowed = it } }) { isAllowed })
        assertTrue(restart.isCompleted)
        assertFalse(builds.isHeld)
        assertTrue(assertIs<SessionState.Starting>(controller.state.value).isWaitingForUser)
        assertFalse(games.single().isCancelled)
        answer.complete(true)
        assertTrue(games.first().isCancelled)
        assertEquals(2, games.size)
        hello()
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aGameThatPlaysGoesOnUntilTheNextOneCompilesAndMayStart() = runTest {
        val controller = createController()
        controller.play()
        hello()
        val answer = CompletableDeferred<Boolean>()
        var isAllowed = false
        val isPlayingAt = mutableListOf<Pair<String, Boolean>>()
        controller.play(
            start = GameStart(),
            permission = FakeRunPermission(whenAsked = { answer.await().also { isAllowed = it } }) { isAllowed },
            compile = { true.also { isPlayingAt += "compiled" to !games.first().isCancelled } },
        ) {
            isPlayingAt += "built" to !games.first().isCancelled
            GameLaunchPreparation.Ready(launch)
        }
        assertEquals(SessionState.Starting(SessionMode.PLAY, number = 2, isWaitingForUser = true, isReplacing = true), controller.state.value)
        assertFalse(games.single().isCancelled)
        answer.complete(true)
        assertEquals(listOf("compiled" to true, "built" to false), isPlayingAt, "the game ends before what it runs from changes")
        assertEquals(2, games.size)
        hello()
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aGameRefusedOnceTheOneBeforeItEndedWaitsAllTheSame() = runTest {
        val controller = createController()
        controller.play()
        hello()
        val answer = CompletableDeferred<Boolean>()
        var isAllowed = false
        val steps = mutableListOf<String>()
        controller.play(
            start = GameStart(),
            permission = FakeRunPermission(whenAsked = { answer.await().also { isAllowed = it } }) { isAllowed || "built" !in steps },
            compile = { true.also { steps += "compiled" } },
        ) {
            steps += "built"
            GameLaunchPreparation.Ready(launch)
        }
        assertTrue(games.single().isCancelled)
        assertEquals(SessionState.Starting(SessionMode.PLAY, number = 2, isWaitingForUser = true), controller.state.value)
        assertFalse(builds.isHeld)
        answer.complete(true)
        assertEquals(listOf("compiled", "built", "built"), steps, "nothing plays that compiling could leave alone")
        assertEquals(2, games.size)
        hello()
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aGameThatPlaysGoesOnIfTheNextOneCanNotStart() = runTest {
        var endings = 0
        val controller = createController(onEnding = { endings++ })
        controller.play()
        hello()
        endings = 0
        val starts = listOf<() -> Unit>(
            { controller.play(start = GameStart(), compile = { false }) { error("It doesn't compile.") } },
            { controller.play(start = GameStart(), permission = FakeRunPermission { false }) { error("It may not be built.") } },
            { controller.playElsewhere(PlayTarget.WEB) { false } },
            { controller.playElsewhere(PlayTarget.WEB) { throw IOException("No port") } },
        )
        starts.forEachIndexed { index, start ->
            start()
            assertFalse(controller.awaitStarted(), "start $index")
            assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value, "start $index")
            assertFalse(games.single().isCancelled, "start $index")
        }
        assertEquals(0, endings)
        assertIs<GameAnswer.Answered>(controller.request(1_000) { SessionCommand.BringToFront(it) })
        controller.stop()
        assertTrue(games.single().isCancelled)
        assertEquals(SessionState.Idle, controller.state.value)
    }

    @Test
    fun aGameElsewhereEndsTheOneThatPlaysOnlyOnceItTakesOver() = runTest {
        val controller = createController()
        controller.play()
        hello()
        val isBuilt = CompletableDeferred<Unit>()
        controller.playElsewhere(PlayTarget.WEB) { progress ->
            isBuilt.await()
            progress.takeOver()
            assertTrue(games.single().isCancelled)
            progress.onUp()
            awaitCancellation()
        }
        assertFalse(games.single().isCancelled)
        isBuilt.complete(Unit)
        assertEquals(SessionState.Running(SessionMode.PLAY, PlayTarget.WEB), controller.state.value)
    }

    @Test
    fun stoppingAStartEndsTheGameThatPlaysOnUntilThenToo() = runTest {
        val controller = createController()
        controller.play()
        hello()
        repeat(2) { controller.play(start = GameStart(), compile = { awaitCancellation() }) { GameLaunchPreparation.Failed } }
        assertFalse(games.single().isCancelled, "the second start replaced the first alone")
        assertTrue(controller.stopAndAwait())
        assertTrue(games.single().isCancelled)
        assertEquals(SessionState.Idle, controller.state.value)
        assertEquals(1, statuses.count { it == WorkspaceStatus.SESSION_STOPPED })
        assertFalse(controller.stopAndAwait())
    }

    @Test
    fun aGameThatEndsByItselfWhileTheNextOneIsBuiltLeavesThatStarting() = runTest {
        val controller = createController()
        controller.play()
        hello()
        val isCompiled = CompletableDeferred<Boolean>()
        controller.play(start = GameStart(), compile = { isCompiled.await() }) { GameLaunchPreparation.Ready(launch) }
        games.single().exit.complete(GameProcess.Exit(0, emptyList()))
        assertEquals(SessionState.Starting(SessionMode.PLAY, number = 2), controller.state.value, "it replaces nothing any more")
        isCompiled.complete(true)
        hello()
        assertEquals(2, games.size)
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aGameStoppedOrEndedIsntStartedAgainByARestart() = runTest {
        val controller = createController()
        controller.play()
        hello()
        controller.stop()
        restarting(controller).await()
        assertEquals(1, games.size)
        controller.play()
        hello()
        games.last().exit.complete(GameProcess.Exit(0, emptyList()))
        restarting(controller).await()
        assertEquals(2, games.size)
        assertEquals(SessionState.Idle, controller.state.value)
    }

    @Test
    fun aGameThatThrowsIOExceptionSaysItDidntStart() = runTest {
        val controller = createController(runGame = { _, _ -> throw IOException("x") })
        controller.play()
        assertEquals(ConsoleEntry.Status(WorkspaceStatus.GAME_NOT_STARTED, isError = true, arguments = listOf("x")), console.lines.value.entries.last())
        assertEquals(SessionState.Idle, controller.state.value)
    }

    @Test
    fun requestsWhileNotPlayingAnswerNotPlaying() = runTest {
        val controller = createController()
        assertEquals(GameAnswer.NotPlaying, controller.request(1_000) { SessionCommand.BringToFront(it) })
        controller.play()
        assertEquals(GameAnswer.NotPlaying, controller.request(1_000) { SessionCommand.BringToFront(it) }, "the game is still starting")
        assertTrue(channel.sent.isEmpty())
    }

    @Test
    fun requestsToAnOlderProtocolAnswerUnsupported() = runTest {
        val controller = createController()
        controller.play()
        hello(protocolVersion = 2)
        assertEquals(GameAnswer.Unsupported, controller.request(1_000, minimumProtocolVersion = 3) { SessionCommand.AwaitActorsDrawn(it, 100) })
        assertTrue(channel.sent.isEmpty())
        assertEquals(GameAnswer.Answered(SessionMessage.CommandDone(1)), controller.request(1_000) { SessionCommand.BringToFront(it) })
    }

    @Test
    fun anUnansweredRequestTimesOut() = runTest {
        val controller = createController()
        controller.play()
        hello()
        channel.answer = { null }
        val answer = async { controller.request(1_000) { SessionCommand.BringToFront(it) } }
        advanceTimeBy(999)
        assertFalse(answer.isCompleted)
        advanceTimeBy(2)
        assertTrue(answer.isCompleted)
        assertEquals(GameAnswer.NoAnswer, answer.await())
    }

    @Test
    fun aRequestTheChannelCantSendAnswersNotPlaying() = runTest {
        val controller = createController()
        controller.play()
        hello()
        channel.isConnected = false
        assertEquals(GameAnswer.NotPlaying, controller.request(1_000) { SessionCommand.BringToFront(it) })
    }

    @Test
    fun closingCancelsTheSessionAndClosesTheChannel() = runTest {
        val controller = createController()
        controller.play()
        controller.close()
        assertTrue(games.last().isCancelled)
        assertTrue(channel.isClosed)
        assertEquals(SessionState.Idle, controller.state.value)
    }

    @Test
    fun aGamePlayedElsewhereIsUpOnceItSaysSoAndStopsWhenCancelled() = runTest {
        val controller = createController()
        var onUp: (() -> Unit)? = null
        controller.playElsewhere(PlayTarget.WEB) { progress ->
            onUp = progress::onUp
            awaitCancellation()
        }
        controller.assertStarting(PlayTarget.WEB)
        checkNotNull(onUp).invoke()
        assertEquals(SessionState.Running(SessionMode.PLAY, PlayTarget.WEB), controller.state.value)
        restarting(controller).await()
        assertTrue(games.isEmpty())
        controller.stop()
        assertEquals(SessionState.Idle, controller.state.value)
        assertEquals(listOf(WorkspaceStatus.SESSION_STARTED, WorkspaceStatus.SESSION_STOPPED), statuses)
    }

    @Test
    fun aGameElsewhereThatCantStartSaysWhy() = runTest {
        val controller = createController()
        controller.playElsewhere(PlayTarget.WEB) { throw IOException("No port") }
        assertEquals(SessionState.Idle, controller.state.value)
        assertEquals(listOf(WorkspaceStatus.GAME_NOT_STARTED), statuses)
        controller.playElsewhere(PlayTarget.WEB) { false }
        assertEquals(listOf(WorkspaceStatus.GAME_NOT_STARTED), statuses)
    }

    @Test
    fun playingOnTheDesktopReplacesAGameElsewhere() = runTest {
        val controller = createController()
        var isCancelled = false
        controller.playElsewhere(PlayTarget.WEB) { progress ->
            progress.onUp()
            try {
                awaitCancellation()
            } finally {
                isCancelled = true
            }
        }
        controller.play()
        assertTrue(isCancelled)
        hello()
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aRestartAskedForWhileTheGameMovesElsewhereStartsNoDesktopGame() = runTest {
        val controller = createController()
        controller.play()
        hello()
        val starts = games.size
        controller.playElsewhere(PlayTarget.WEB) { awaitCancellation() }
        restarting(controller).await()
        assertEquals(starts, games.size)
        controller.assertStarting(PlayTarget.WEB)
    }

    @Test
    fun whatAStartingGameWaitsForIsItsStateUntilItIsUpOrReplaced() = runTest {
        val controller = createController(isFirstBuild = { target, _ -> target == PlayTarget.WEB })
        val phase = StartPhase(WorkspaceStatus.ANDROID_INSTALLING, listOf("Pixel 7"))
        lateinit var first: SessionProgress
        controller.playElsewhere(PlayTarget.WEB) { progress ->
            first = progress
            awaitCancellation()
        }
        assertEquals(SessionState.Starting(SessionMode.PLAY, PlayTarget.WEB, isFirstBuild = true), controller.state.value)
        first.onPhase(phase)
        assertEquals(SessionState.Starting(SessionMode.PLAY, PlayTarget.WEB, phase, isFirstBuild = true), controller.state.value)
        first.onPhase(null)
        assertEquals(SessionState.Starting(SessionMode.PLAY, PlayTarget.WEB, isFirstBuild = true), controller.state.value)
        first.onUp()
        first.onPhase(phase)
        assertEquals(SessionState.Running(SessionMode.PLAY, PlayTarget.WEB), controller.state.value, "a game that is up waits for nothing")
        controller.play()
        first.onPhase(phase)
        controller.assertStarting(PlayTarget.DESKTOP, "a replaced game's start is no one's")
    }

    @Test
    fun aFirstBuildIsToldOnceThatIsKnownThoughTheBuildAlreadyRuns() = runTest {
        val isFirst = CompletableDeferred<Boolean>()
        var isBuilding = false
        val controller = createController(isFirstBuild = { _, _ -> isFirst.await() })
        controller.play(start = GameStart()) {
            isBuilding = true
            awaitCancellation()
        }
        assertTrue(isBuilding)
        assertEquals(SessionState.Starting(SessionMode.PLAY), controller.state.value)
        isFirst.complete(true)
        assertEquals(SessionState.Starting(SessionMode.PLAY, isFirstBuild = true), controller.state.value)
    }

    @Test
    fun aSessionIsOverThoughWhetherItsBuildWasTheFirstWasNeverKnown() = runTest {
        val controller = createController(isFirstBuild = { _, _ -> awaitCancellation() })
        controller.play(start = GameStart()) { GameLaunchPreparation.Failed }
        assertEquals(SessionState.Idle, controller.state.value)
        assertFalse(checkNotNull(controller.job).isActive)
    }

    @Test
    fun aBuiltGameIsToldToStartOnceItMayUntilItIsUp() = runTest {
        val isBuilt = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Boolean>()
        val controller = createController()
        controller.play(start = GameStart(), permission = FakeRunPermission { answer.await() }) {
            isBuilt.await()
            GameLaunchPreparation.Ready(launch)
        }
        isBuilt.complete(Unit)
        assertEquals(SessionState.Starting(SessionMode.PLAY), controller.state.value, "it isn't started before it may be")
        answer.complete(true)
        assertEquals(SessionState.Starting(SessionMode.PLAY, phase = StartPhase(WorkspaceStatus.GAME_STARTING)), controller.state.value)
        assertEquals(emptyList(), statuses, "the console says only that it is up")
        hello()
        assertEquals(SessionState.Running(SessionMode.PLAY), controller.state.value)
    }

    @Test
    fun aStartIsToldFromTheOneItReplaces() = runTest {
        val controller = createController()
        repeat(2) { controller.play(start = GameStart()) { awaitCancellation() } }
        assertEquals(SessionState.Starting(SessionMode.PLAY, number = 2), controller.state.value)
    }

    @Test
    fun nothingIsBuiltUntilTheGameIsUpOrEndsOrTakesTooLong() = runTest {
        val controller = createController()
        controller.play()
        assertTrue(builds.isHeld, "it still reads the classes that were compared")
        assertTrue(builds.isBuilt)
        hello()
        assertFalse(builds.isHeld)
        controller.play()
        assertTrue(builds.isHeld)
        games.last().exit.complete(GameProcess.Exit(0, emptyList()))
        assertFalse(builds.isHeld)
        controller.play()
        advanceTimeBy(60_000)
        assertFalse(builds.isHeld)
        controller.assertStarting(PlayTarget.DESKTOP)
        controller.play()
        controller.stop()
        assertFalse(builds.isHeld)
    }

    @Test
    fun aGameStoppedWhileTheUserIsAskedAboutItNeverStarts() = runTest {
        val controller = createController()
        val answer = CompletableDeferred<Boolean>()
        controller.play(start = GameStart(), permission = FakeRunPermission(whenAsked = answer::await) { false }) { GameLaunchPreparation.Ready(launch) }
        assertEquals(SessionState.Starting(SessionMode.PLAY, isWaitingForUser = true), controller.state.value)
        assertFalse(builds.isHeld, "others build while the user is asked")
        controller.stop()
        answer.complete(true)
        assertEquals(SessionState.Idle, controller.state.value)
        assertEquals(emptyList(), games)
        assertFalse(checkNotNull(controller.job).isActive)
    }
}
