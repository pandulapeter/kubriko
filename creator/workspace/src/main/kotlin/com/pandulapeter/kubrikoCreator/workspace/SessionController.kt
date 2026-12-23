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
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.session.GameLaunch
import com.pandulapeter.kubrikoCreator.session.GameLaunchPreparation
import com.pandulapeter.kubrikoCreator.session.GameProcess
import com.pandulapeter.kubrikoCreator.session.SessionChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/**
 * The session process that plays the game: starting and stopping it, and what it reports. The build says how to start the
 * game (the preparation [play] is given), and [runGame] starts it, without Gradle. A game that plays goes on until the one
 * that replaces it is built and may start, and plays on if that never happens.
 *
 * @param builds The project's builds, all kept waiting until a game that was built is up.
 * @param runGame Plays the game with the given system properties until it ends, and stops it when cancelled.
 * @param isFirstBuild Whether the game hasn't been built for a target before, which may take until the build runs to know.
 * @param onEnding Called when a session is stopped, or replaced once the next one may start, and as each one ends, before
 *   the next one starts.
 */
internal class SessionController(
    private val channel: SessionChannel,
    private val console: ConsoleLog,
    private val scope: CoroutineScope,
    private val builds: ProjectBuilds,
    private val runGame: suspend (GameLaunch, Map<String, String>) -> GameProcess.Exit = { _, _ -> GameProcess.Exit(0, emptyList()) },
    private val isFirstBuild: suspend (PlayTarget) -> Boolean = { false },
    private val onEnding: () -> Unit = {},
) : AutoCloseable {
    private val _state = MutableStateFlow<SessionState>(SessionState.Idle)

    /**
     * What the session started last does, or, once that ended without having started its game, the one before it, if it still
     * plays. A game that was stopped or replaced doesn't count from then on, though it may take a while to be gone.
     */
    val state = _state.asStateFlow()

    /**
     * The session [state] is about, or null while none runs. One stopped or replaced goes on until its game is gone, and
     * may change nothing about [state] meanwhile.
     */
    private var currentSession: GameSession? = null

    /**
     * The session whose game plays on while the current one gets its own ready, or null if none does.
     */
    private var replacedSession: GameSession? = null

    /**
     * The session started last, whatever became of it.
     */
    var lastSession: GameSession? = null
        private set

    /**
     * The coroutines of the sessions that may not be gone yet, whatever became of them.
     */
    private val jobs = ArrayList<Job>()

    /**
     * The coroutine that runs the session started last, which completes when it ends.
     */
    val job: Job? get() = lastSession?.job

    /**
     * Held by a session from when its game may take the place of the one before it ([takeTurn]) until everything it started is
     * gone. A session replaced before its turn came never takes it, so the next one waits for whichever still ends, not only
     * for the one it replaced.
     */
    private val sessionLock = Mutex()
    private var startCount = 0

    /**
     * How the desktop's game that took its turn last was started, which [restart] does again.
     */
    private var lastStart: DesktopStart? = null

    /**
     * The session whose game is to say that it is up, or null if none is: a game being replaced may still say so as it goes,
     * while the next session waits for it to be gone, or plays elsewhere.
     */
    private var sessionAwaitingHello: GameSession? = null
    private var protocolVersion = SessionProtocol.VERSION
    private val commandIds = AtomicInteger()

    init {
        scope.launch {
            channel.messages.collect(::onMessage)
        }
    }

    /**
     * Plays the game, replacing the session that runs, if any.
     *
     * @param firstScene The Scene the game starts with instead of its first one, which only projects on template version 7
     *   or later honor.
     * @param permission What the game starts with once the project is built.
     * @param compile Compiles the project without changing what a desktop game that plays runs from, which [prepareLaunch]
     *   does, returning whether it worked: such a game plays on until the new one compiles and may start.
     * @param prepareLaunch Builds the project for the session, saying how to start the game.
     */
    fun play(
        firstScene: String?,
        permission: RunPermission = RunPermission.Given,
        compile: suspend (BuildHold) -> Boolean = { true },
        prepareLaunch: suspend (BuildHold) -> GameLaunchPreparation,
    ) = playOnDesktop(DesktopStart(firstScene, compile, prepareLaunch), permission, builds)

    /**
     * Plays the game as [start] says, built by [builds].
     *
     * @param compiledHold The hold that compiled the project already, if one did.
     */
    private fun playOnDesktop(start: DesktopStart, permission: RunPermission, builds: ProjectBuilds, compiledHold: BuildHold? = null) {
        launchSession(PlayTarget.DESKTOP, play = start) { session ->
            coroutineScope {
                val game = builds.buildAndRun(
                    permission = toldOf(session, permission),
                    rehearse = { hold -> if (isReplacingDesktopGame() && hold !== compiledHold) start.compile(hold) else null },
                    build = { hold ->
                        if (isReplacingDesktopGame()) takeTurn(session)
                        // Not before, since the game that played until then may still have to be started again.
                        lastStart = start
                        (start.prepareLaunch(hold) as? GameLaunchPreparation.Ready)?.launch
                    },
                ) { hold, launch ->
                    hold.onBuilt()
                    takeTurn(session)
                    updateStarting(session) { it.copy(phase = StartPhase(WorkspaceStatus.GAME_STARTING)) }
                    async(start = CoroutineStart.UNDISPATCHED) { runGame(launch, systemPropertiesOf(start.firstScene)) }.also { awaitUp(it) }
                }
                game?.await()?.also(::reportFailure)?.isSuccessful == true
            }
        }
    }

    private fun isReplacingDesktopGame() = replacedSession?.target == PlayTarget.DESKTOP

    /**
     * [permission], with [state] telling while the user is asked for it.
     */
    private fun toldOf(session: GameSession, permission: RunPermission): RunPermission = object : RunPermission {
        override suspend fun isGiven() = permission.isGiven()

        override suspend fun ask(): Boolean {
            updateStarting(session) { it.copy(isWaitingForUser = true) }
            try {
                return permission.ask()
            } finally {
                updateStarting(session) { it.copy(isWaitingForUser = false) }
            }
        }
    }

    /**
     * Waits until [game], which the current session starts, is up, by when it has read the classes it starts with from where
     * the next build puts its own, or ended, or didn't say that it is up for a while, so that it holds up no build for good.
     */
    private suspend fun awaitUp(game: Job) {
        withTimeoutOrNull(START_TIMEOUT_IN_MILLISECONDS) {
            merge(
                _state.filter { it !is SessionState.Starting }.map { },
                flow {
                    game.join()
                    emit(Unit)
                },
            ).first()
        }
    }

    /**
     * Plays the game on [target] through [run] rather than a session process, replacing the session that runs, if any:
     * [run] starts it with its argument's permission ([permission]), tells it how the start goes, and plays until it returns
     * whether it ended well, or is cancelled.
     */
    fun playElsewhere(target: PlayTarget, permission: RunPermission = RunPermission.Given, run: suspend (SessionProgress) -> Boolean) = launchSession(target) { session ->
        val toldPermission = toldOf(session, permission)
        run(
            object : SessionProgress {
                override val permission = toldPermission

                override suspend fun takeOver() = takeTurn(session)

                override fun onPhase(phase: StartPhase?) = updateStarting(session) { it.copy(phase = phase) }

                override fun onUp() = onGameUp(session, SessionMode.PLAY)
            },
        )
    }

    private fun onGameUp(session: GameSession, mode: SessionMode) {
        if (currentSession !== session) return
        console.startPlaySession()
        session.running = SessionState.Running(mode, session.target).also { _state.value = it }
        session.isUp.complete(true)
        console.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_STARTED))
    }

    /**
     * Changes how [session]'s start is told, unless it is up already, or no longer the current one.
     */
    private fun updateStarting(session: GameSession, change: (SessionState.Starting) -> SessionState.Starting) {
        if (currentSession === session) _state.update { (it as? SessionState.Starting)?.let(change) ?: it }
    }

    /**
     * Replaces the session that runs, if any, with one on [target] that runs [run], and is over once it returns whether it
     * ended well. A game that is up plays on until the new one's turn ([takeTurn]), and one still starting ends at once.
     */
    private fun launchSession(target: PlayTarget, play: Any = Any(), run: suspend (GameSession) -> Boolean) {
        val session = GameSession(target, play)
        val earlier = currentSession
        if (earlier?.running != null) replacedSession = earlier
        sessionAwaitingHello = null
        currentSession = session
        lastSession = session
        // Before a start replaced is cancelled, so that nothing takes it for the new one, which starts once it is gone.
        _state.value = SessionState.Starting(SessionMode.PLAY, target, number = ++startCount, isReplacing = replacedSession != null)
        if (replacedSession !== earlier) earlier?.job?.cancel()
        if (replacedSession == null) onEnding()
        session.job = scope.launch(start = CoroutineStart.LAZY) {
            val firstBuildCheck = launch(start = CoroutineStart.UNDISPATCHED) {
                if (isFirstBuild(target)) updateStarting(session) { it.copy(isFirstBuild = true) }
            }
            try {
                if (replacedSession == null) takeTurn(session)
                if (run(session)) console.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_ENDED))
            } catch (exception: IOException) {
                console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_NOT_STARTED, isError = true, arguments = listOf(exception.message ?: exception.toString())))
            } finally {
                onEnded(session)
            }
            // It may still wait for a game module the build didn't find either, which would keep the session's job going.
            firstBuildCheck.cancel()
        }
        session.job.invokeOnCompletion { session.isUp.complete(false) }
        jobs.removeAll { it.isCompleted }
        jobs += session.job
        session.job.start()
    }

    /**
     * Ends the game that played on until now, if any, and waits until every earlier one is gone: a game started with Compose
     * Hot Reload writes where it can be reached into a file an earlier one deletes as it ends.
     */
    private suspend fun takeTurn(session: GameSession) {
        currentCoroutineContext().ensureActive()
        if (session.hasTurn) return
        replacedSession?.let { replaced ->
            forgetReplaced()
            replaced.job.cancel()
            onEnding()
        }
        sessionLock.lock()
        session.hasTurn = true
        if (session.target == PlayTarget.DESKTOP) {
            channel.expectSession()
            sessionAwaitingHello = session
        }
    }

    /**
     * Notes that the game that played on until the current session's turn doesn't any more.
     */
    private fun forgetReplaced() {
        replacedSession = null
        currentSession?.let { current -> updateStarting(current) { it.copy(isReplacing = false) } }
    }

    /**
     * Has the next session's turn come once [session] is over, and the game it was to replace count again, if that still plays.
     */
    private fun onEnded(session: GameSession) {
        if (session.hasTurn) onEnding()
        if (replacedSession === session) forgetReplaced()
        if (currentSession === session) {
            currentSession = replacedSession
            replacedSession = null
            _state.value = currentSession?.running ?: SessionState.Idle
        }
        if (session.hasTurn) sessionLock.unlock()
    }

    /**
     * Forgets every session and cancels it.
     */
    private fun cancelSessions() {
        val sessions = listOfNotNull(currentSession, replacedSession)
        currentSession = null
        replacedSession = null
        sessionAwaitingHello = null
        _state.value = SessionState.Idle
        sessions.forEach { it.job.cancel() }
    }

    /**
     * Plays the game that plays on the desktop again with [hold], which compiled the project, from the Scene it was started
     * with last time, prepared as it was then, and returns once [hold] isn't needed any more: when the new game is up, or
     * can't start, or waits for the user. A game that was stopped, or is being replaced, since the restart was asked for isn't
     * played again.
     *
     * @param permission As in [play].
     */
    suspend fun restart(hold: BuildHold, permission: RunPermission = RunPermission.Given) {
        val start = lastStart ?: return
        if (_state.value != SessionState.Running(SessionMode.PLAY)) return
        val given = GivenHold(builds, hold)
        playOnDesktop(start, permission, given, compiledHold = hold)
        job?.invokeOnCompletion { given.giveBack() }
        given.awaitReturn()
    }

    /**
     * Waits until the game started last is up, or won't be.
     *
     * @return Whether it is up.
     */
    suspend fun awaitStarted(): Boolean = lastSession?.isUp?.await() == true

    private fun systemPropertiesOf(firstScene: String?) = mapOf(
        SessionProtocol.PORT_PROPERTY to channel.port.toString(),
        ManagerTypeCodeGenerator.LOGGING_PROPERTY to "true",
    ) + firstScene?.let { mapOf(ManagerTypeCodeGenerator.FIRST_SCENE_PROPERTY to it) }.orEmpty()

    private fun reportFailure(exit: GameProcess.Exit) {
        if (exit.isSuccessful) return
        console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_FAILED, arguments = listOf(exit.exitCode.toString()), isError = true))
        exit.output.forEach { console.append(ConsoleEntry.BuildOutput(it)) }
    }

    /**
     * Stops the session that runs, if any, with the game that plays on until its own may start.
     */
    fun stop() {
        if (currentSession == null) return
        cancelSessions()
        onEnding()
        console.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_STOPPED))
    }

    /**
     * Stops like [stop], then waits until every game that played is gone.
     *
     * @return Whether a session ran.
     */
    suspend fun stopAndAwait(): Boolean {
        val wasRunning = currentSession != null
        stop()
        jobs.toList().joinAll()
        return wasRunning
    }

    /**
     * Notes that the game that was to say it is up does, unless it was stopped or replaced meanwhile, as it goes.
     */
    private fun onHello(hello: SessionMessage.Hello) {
        val session = sessionAwaitingHello ?: return
        if (hello.protocolVersion < MINIMUM_PROTOCOL_VERSION) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.UNSUPPORTED_PROTOCOL, isError = true))
            return stop()
        }
        sessionAwaitingHello = null
        protocolVersion = minOf(hello.protocolVersion, SessionProtocol.VERSION)
        onGameUp(session, hello.mode)
    }

    private fun onMessage(message: SessionMessage) = when (message) {
        is SessionMessage.Hello -> onHello(message)
        is SessionMessage.Log -> console.append(
            ConsoleEntry.Log(
                message = message.message,
                source = message.source,
                isImportant = message.importance == "HIGH",
            ),
        )
        is SessionMessage.Failure -> console.append(ConsoleEntry.SessionFailure(message.message))
        is SessionMessage.CommandDone, is SessionMessage.Screenshot, is SessionMessage.ActorsCaptured, is SessionMessage.CommandFailed -> Unit
    }

    companion object {
        private const val MINIMUM_PROTOCOL_VERSION = 1

        /**
         * How long the project's builds wait for a game that starts.
         */
        private const val START_TIMEOUT_IN_MILLISECONDS = 15_000L

        /**
         * The first protocol version whose sessions take [SessionCommand]s.
         */
        private const val COMMANDS_PROTOCOL_VERSION = 2

        /**
         * The first protocol version whose sessions take [SessionCommand.AwaitActorsDrawn].
         */
        const val AWAIT_ACTORS_DRAWN_PROTOCOL_VERSION = 3

        /**
         * The first protocol version whose sessions take [SessionCommand.PressKeySteps].
         */
        const val KEY_STEPS_PROTOCOL_VERSION = 4

        /**
         * The first protocol version whose sessions take [SessionCommand.CaptureActors].
         */
        const val CAPTURE_ACTORS_PROTOCOL_VERSION = 4
    }

    /**
     * Sends the command [create] makes with a new ID to the running game, and waits for its answer. Sessions older than
     * [minimumProtocolVersion] don't take the command, and get [GameAnswer.Unsupported] instead.
     */
    suspend fun request(
        timeoutInMilliseconds: Long,
        minimumProtocolVersion: Int = COMMANDS_PROTOCOL_VERSION,
        create: (id: Int) -> SessionCommand,
    ): GameAnswer {
        if (_state.value != SessionState.Running(SessionMode.PLAY)) return GameAnswer.NotPlaying
        if (protocolVersion < maxOf(minimumProtocolVersion, COMMANDS_PROTOCOL_VERSION)) return GameAnswer.Unsupported
        val command = create(commandIds.incrementAndGet())
        return coroutineScope {
            val answer = async(start = CoroutineStart.UNDISPATCHED) { channel.messages.first { it.answers(command.id) } }
            if (!channel.send(command)) {
                answer.cancel()
                return@coroutineScope GameAnswer.NotPlaying
            }
            withTimeoutOrNull(timeoutInMilliseconds) { GameAnswer.Answered(answer.await()) } ?: GameAnswer.NoAnswer.also { answer.cancel() }
        }
    }

    private fun SessionMessage.answers(id: Int) = when (this) {
        is SessionMessage.CommandDone -> this.id == id
        is SessionMessage.Screenshot -> this.id == id
        is SessionMessage.ActorsCaptured -> this.id == id
        is SessionMessage.CommandFailed -> this.id == id
        is SessionMessage.Hello, is SessionMessage.Log, is SessionMessage.Failure -> false
    }

    override fun close() {
        cancelSessions()
        channel.close()
    }

    /**
     * Closes like [close], then waits until every game that played is gone, with every process it started: one replaced
     * may still be ending.
     */
    suspend fun closeAndJoin() {
        close()
        jobs.toList().joinAll()
    }

    /**
     * How the desktop's game is started ([play]).
     */
    private class DesktopStart(
        val firstScene: String?,
        val compile: suspend (BuildHold) -> Boolean,
        val prepareLaunch: suspend (BuildHold) -> GameLaunchPreparation,
    )
}
