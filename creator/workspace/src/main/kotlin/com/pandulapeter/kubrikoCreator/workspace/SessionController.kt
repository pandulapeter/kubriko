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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/**
 * The session process that plays the game: starting and stopping it, and what it reports. The build says how to start the
 * game (the preparation [play] is given), and [runGame] starts it, without Gradle.
 *
 * @param builds The project's builds, all kept waiting until a game that was built is up.
 * @param runGame Plays the game with the given system properties until it ends, and stops it when cancelled.
 * @param isFirstBuild Whether the game hasn't been built for a target before, which may take until the build runs to know.
 * @param onEnding Called when a session is stopped or replaced, and as each one ends, before the next one starts.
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
     * What the session started last does: a game that was stopped or replaced doesn't count from then on, though it may
     * take a while to be gone.
     */
    val state = _state.asStateFlow()

    /**
     * The session [state] is about, or null while none runs. One stopped or replaced goes on until its game is gone, and
     * may change nothing about [state] meanwhile.
     */
    private var currentSession: Session? = null

    /**
     * The coroutine that runs the current session, which completes when it ends.
     */
    var job: Job? = null
        private set

    /**
     * Held by a session until everything it started is gone. A session replaced before its turn came never takes it, so
     * the next one waits for whichever still ends, not only for the one it replaced.
     */
    private val sessionLock = Mutex()
    private var startCount = 0
    private var lastFirstScene: String? = null

    /**
     * Where the session started last plays, set as it is started, before [state] follows.
     */
    @Volatile
    private var sessionTarget = PlayTarget.DESKTOP
    private var lastPrepareLaunch: (suspend (BuildHold) -> GameLaunchPreparation)? = null

    /**
     * Whether the session that runs waits for its game to say it is up: a game being replaced may still say so as it
     * goes, while the next session waits for it to be gone, or plays elsewhere.
     */
    private var isAwaitingHello = false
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
     * @param prepareLaunch Builds the project for the session, saying how to start the game.
     */
    fun play(firstScene: String?, permission: RunPermission = RunPermission.Given, prepareLaunch: suspend (BuildHold) -> GameLaunchPreparation) {
        lastFirstScene = firstScene
        lastPrepareLaunch = prepareLaunch
        launchSession(PlayTarget.DESKTOP) { session ->
            channel.expectSession()
            isAwaitingHello = true
            coroutineScope {
                val game = builds.buildAndRun(permission, build = { (prepareLaunch(it) as? GameLaunchPreparation.Ready)?.launch }) { hold, launch ->
                    hold.onBuilt()
                    updateStarting(session) { it.copy(phase = StartPhase(WorkspaceStatus.GAME_STARTING)) }
                    async(start = CoroutineStart.UNDISPATCHED) { runGame(launch, systemPropertiesOf(firstScene)) }.also { awaitUp(it) }
                }
                game?.await()?.also(::reportFailure)?.isSuccessful == true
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
     * [run] tells its argument how the start goes, and plays until it returns whether it ended well, or is cancelled.
     */
    fun playElsewhere(target: PlayTarget, run: suspend (SessionProgress) -> Boolean) = launchSession(target) { session ->
        run(
            object : SessionProgress {
                override fun onPhase(phase: StartPhase?) = updateStarting(session) { it.copy(phase = phase) }

                override fun onUp() {
                    if (currentSession === session) {
                        console.startPlaySession()
                        _state.value = SessionState.Running(SessionMode.PLAY, target)
                        console.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_STARTED))
                    }
                }
            },
        )
    }

    /**
     * Changes how [session]'s start is told, unless it is up already, or no longer the current one.
     */
    private fun updateStarting(session: Session, change: (SessionState.Starting) -> SessionState.Starting) {
        if (currentSession === session) _state.update { (it as? SessionState.Starting)?.let(change) ?: it }
    }

    /**
     * Replaces the session that runs, if any, with one on [target] that runs [session] once those before it are gone (a
     * game started with Compose Hot Reload writes where it can be reached into a file an earlier one deletes as it
     * ends), and is idle again once it returns whether it ended well.
     */
    private fun launchSession(target: PlayTarget, run: suspend (Session) -> Boolean) {
        val session = Session()
        sessionTarget = target
        isAwaitingHello = false
        currentSession = session
        // Before the game replaced is cancelled, so that nothing takes it for the new one, which starts once it is gone.
        _state.value = SessionState.Starting(SessionMode.PLAY, target, number = ++startCount)
        job?.cancel()
        onEnding()
        job = scope.launch {
            val firstBuildCheck = launch(start = CoroutineStart.UNDISPATCHED) {
                if (isFirstBuild(target)) updateStarting(session) { it.copy(isFirstBuild = true) }
            }
            sessionLock.withLock {
                try {
                    if (run(session)) console.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_ENDED))
                } catch (exception: IOException) {
                    console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_NOT_STARTED, isError = true, arguments = listOf(exception.message ?: exception.toString())))
                } finally {
                    onEnding()
                    if (currentSession === session) leaveSession()
                }
            }
            // It may still wait for a game module the build didn't find either, which would keep the session's job going.
            firstBuildCheck.cancel()
        }
    }

    private fun leaveSession() {
        currentSession = null
        _state.value = SessionState.Idle
    }

    /**
     * Plays the game again, from the Scene it was started with last time, prepared as it was then, if a desktop session
     * runs: a game stopped since the restart was asked for stays stopped.
     *
     * @param permission As in [play].
     */
    fun restart(permission: RunPermission = RunPermission.Given) {
        val prepareLaunch = lastPrepareLaunch ?: return
        if (job?.isActive == true && sessionTarget == PlayTarget.DESKTOP) play(lastFirstScene, permission, prepareLaunch)
    }

    private fun systemPropertiesOf(firstScene: String?) = mapOf(
        SessionProtocol.PORT_PROPERTY to channel.port.toString(),
        ManagerTypeCodeGenerator.LOGGING_PROPERTY to "true",
    ) + firstScene?.let { mapOf(ManagerTypeCodeGenerator.FIRST_SCENE_PROPERTY to it) }.orEmpty()

    private fun reportFailure(exit: GameProcess.Exit) {
        if (exit.isSuccessful) return
        console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_FAILED, arguments = listOf(exit.exitCode.toString()), isError = true))
        exit.output.forEach { console.append(ConsoleEntry.BuildOutput(it)) }
    }

    fun stop() {
        if (job?.isActive == true) {
            leaveSession()
            job?.cancel()
            onEnding()
            console.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_STOPPED))
        }
    }

    private fun onMessage(message: SessionMessage) = when (message) {
        // A game stopped or replaced while it started may still say it is up, as it goes.
        is SessionMessage.Hello -> if (job?.isActive != true || !isAwaitingHello) {
            Unit
        } else if (message.protocolVersion >= MINIMUM_PROTOCOL_VERSION) {
            isAwaitingHello = false
            protocolVersion = minOf(message.protocolVersion, SessionProtocol.VERSION)
            console.startPlaySession()
            _state.value = SessionState.Running(message.mode)
            console.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_STARTED))
        } else {
            console.append(ConsoleEntry.Status(WorkspaceStatus.UNSUPPORTED_PROTOCOL, isError = true))
            stop()
        }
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
        leaveSession()
        job?.cancel()
        channel.close()
    }

    /**
     * Closes like [close], then waits until every game that played is gone, with every process it started: one replaced
     * may still be ending.
     */
    suspend fun closeAndJoin() {
        close()
        job?.join()
        sessionLock.withLock { }
    }

    /**
     * A session, told apart from those before and after it by its identity.
     */
    private class Session
}
