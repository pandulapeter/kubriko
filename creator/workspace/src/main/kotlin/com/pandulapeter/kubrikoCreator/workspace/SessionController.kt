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
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.session.GameLaunch
import com.pandulapeter.kubrikoCreator.session.GameLaunchPreparation
import com.pandulapeter.kubrikoCreator.session.GameProcess
import com.pandulapeter.kubrikoCreator.session.SessionChannel
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/**
 * The session process that plays the game: starting and stopping it, and what it reports. The game is started without
 * Gradle when the build says how (the preparation [play] is given, then [runGame]), and through the init script's session
 * task otherwise.
 *
 * @param runGame Plays the game with the given system properties until it ends, and stops it when cancelled.
 */
internal class SessionController(
    private val channel: SessionChannel,
    private val runTask: suspend (taskName: String, properties: Map<String, String>) -> Boolean,
    private val console: ConsoleLog,
    private val scope: CoroutineScope,
    private val runGame: suspend (GameLaunch, Map<String, String>) -> GameProcess.Exit = { _, _ -> GameProcess.Exit(0, emptyList()) },
) : AutoCloseable {
    private val _state = MutableStateFlow<SessionState>(SessionState.Idle)
    val state = _state.asStateFlow()

    /**
     * The coroutine that runs the current session, which completes when it ends.
     */
    var job: Job? = null
        private set
    private var lastFirstScene: String? = null

    /**
     * Where the session started last plays, set as it is started, before [state] follows.
     */
    @Volatile
    private var sessionTarget = PlayTarget.DESKTOP
    private var lastPrepareLaunch: suspend () -> GameLaunchPreparation = { GameLaunchPreparation.Unavailable }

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
     * @param prepareLaunch Builds the project for the session, saying how to start the game without Gradle if it can.
     */
    fun play(
        firstScene: String? = null,
        prepareLaunch: suspend () -> GameLaunchPreparation = { GameLaunchPreparation.Unavailable },
    ) {
        lastFirstScene = firstScene
        lastPrepareLaunch = prepareLaunch
        launchSession(PlayTarget.DESKTOP) {
            channel.expectSession()
            isAwaitingHello = true
            _state.value = SessionState.Starting(SessionMode.PLAY)
            when (val preparation = prepareLaunch()) {
                is GameLaunchPreparation.Ready -> runGame(preparation.launch, systemPropertiesOf(firstScene)).also(::reportFailure).isSuccessful
                GameLaunchPreparation.Unavailable -> runTask(
                    SessionInitScript.SESSION_TASK_NAME,
                    mapOf("kubrikoCreatorPort" to channel.port.toString(), "kubrikoCreatorMode" to "play") +
                        firstScene?.let { mapOf("kubrikoCreatorScene" to it) }.orEmpty(),
                )
                GameLaunchPreparation.Failed -> false
            }
        }
    }

    /**
     * Plays the game on [target] through [run] rather than a session process, replacing the session that runs, if any:
     * [run] calls its argument once the game is up, and plays until it returns whether it ended well, or is cancelled.
     */
    fun playElsewhere(target: PlayTarget, run: suspend (onUp: () -> Unit) -> Boolean) = launchSession(target) {
        _state.value = SessionState.Starting(SessionMode.PLAY, target)
        run {
            console.startPlaySession()
            _state.value = SessionState.Running(SessionMode.PLAY, target)
            console.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_STARTED))
        }
    }

    /**
     * Replaces the session that runs, if any, with one on [target] that runs [session] once the previous one is gone (a
     * game started with Compose Hot Reload writes where it can be reached into a file the previous one deletes as it
     * ends), and is idle again once it returns whether it ended well.
     */
    private fun launchSession(target: PlayTarget, session: suspend () -> Boolean) {
        sessionTarget = target
        isAwaitingHello = false
        val previousJob = job
        previousJob?.cancel()
        job = scope.launch {
            previousJob?.join()
            try {
                if (session()) console.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_ENDED))
            } catch (exception: IOException) {
                console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_NOT_STARTED, isError = true, arguments = listOf(exception.message ?: exception.toString())))
            } finally {
                _state.value = SessionState.Idle
            }
        }
    }

    /**
     * Plays the game again, from the Scene it was started with last time, prepared as it was then, if a desktop session
     * runs: a game stopped since the restart was asked for stays stopped.
     */
    fun restart() {
        if (job?.isActive == true && sessionTarget == PlayTarget.DESKTOP) play(lastFirstScene, lastPrepareLaunch)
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
            job?.cancel()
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
        job?.cancel()
        channel.close()
    }

    /**
     * Closes like [close], then waits until the game that played is gone, with every process it started.
     */
    suspend fun closeAndJoin() {
        val running = job
        close()
        running?.join()
    }
}
