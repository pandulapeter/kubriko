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
import com.pandulapeter.kubriko.creatorSession.protocol.SessionProtocol
import com.pandulapeter.kubrikoCreator.session.SessionChannel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger

/**
 * The commands sent to the game that plays on the desktop, and its answers.
 *
 * @param isPlaying Whether such a game is up.
 */
internal class GameRequests(
    private val channel: SessionChannel,
    private val isPlaying: () -> Boolean,
) {
    private var protocolVersion = SessionProtocol.VERSION
    private val commandIds = AtomicInteger()

    /**
     * Notes that the game that is up now speaks [protocolVersion].
     */
    fun onGameUp(protocolVersion: Int) {
        this.protocolVersion = minOf(protocolVersion, SessionProtocol.VERSION)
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
        if (!isPlaying()) return GameAnswer.NotPlaying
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
        is SessionMessage.ActorsRead -> this.id == id
        is SessionMessage.GameRead -> this.id == id
        is SessionMessage.CommandFailed -> this.id == id
        is SessionMessage.Hello, is SessionMessage.Log, is SessionMessage.Failure -> false
    }

    companion object {
        /**
         * The first protocol version whose sessions take [SessionCommand]s.
         */
        const val COMMANDS_PROTOCOL_VERSION = 2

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

        /**
         * The first protocol version whose sessions take [SessionCommand.ShowStates].
         */
        const val SHOW_STATES_PROTOCOL_VERSION = 5

        /**
         * The first protocol version whose sessions take [SessionCommand.ReadGame].
         */
        const val READ_GAME_PROTOCOL_VERSION = 5
    }
}
