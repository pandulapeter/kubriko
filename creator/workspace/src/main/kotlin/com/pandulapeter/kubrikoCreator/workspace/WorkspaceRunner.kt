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

import com.pandulapeter.kubriko.creatorSession.protocol.KeyHold
import com.pandulapeter.kubriko.creatorSession.protocol.SessionCommand
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMessage
import com.pandulapeter.kubrikoCreator.commands.GameStep
import com.pandulapeter.kubrikoCreator.commands.HeldKeys
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.PlayTargets
import com.pandulapeter.kubrikoCreator.commands.ProjectRunner
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.commands.ScreenRegion
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import java.io.File
import java.util.Base64

/**
 * Builds and plays the project for the AI's action tools.
 */
internal class WorkspaceRunner(
    private val sessions: SessionController,
    private val startSession: (firstScene: String?, target: PlayTarget, permission: RunPermission) -> Unit,
    private val playTargets: suspend () -> PlayTargets = { PlayTargets(listOf(PlayTarget.DESKTOP), PlayTarget.DESKTOP) },
    private val builds: ProjectBuilds,
    private val console: ConsoleLog,
    private val classpathFile: File,
) : ProjectRunner {

    override suspend fun build(permission: RunPermission) = recordConsole {
        builds.buildOnly(permission) { hold ->
            hold.runTask(
                SessionInitScript.CLASSPATH_TASK_NAME,
                mapOf("kubrikoCreatorMode" to "classpath", "kubrikoCreatorClasspathFile" to classpathFile.absolutePath),
            )
        }
    }

    override suspend fun playTargets() = playTargets.invoke()

    override suspend fun play(durationInMilliseconds: Long, target: PlayTarget, permission: RunPermission) = recordConsole {
        val hasStarted = startAndAwait(firstScene = null, target, permission)
        if (hasStarted) {
            delay(durationInMilliseconds)
            stopAndAwait()
        }
        hasStarted
    }

    override suspend fun startGame(firstScene: String?, target: PlayTarget, permission: RunPermission) = recordConsole {
        startAndAwait(firstScene, target, permission).also { hasStarted ->
            if (hasStarted && target == PlayTarget.DESKTOP) {
                sessions.request(ANSWER_TIMEOUT, create = SessionCommand::BringToFront)
                // So that a screenshot taken right away shows the first Scene; a game that can't tell starts all the same.
                sessions.request(ACTORS_TIMEOUT + ANSWER_TIMEOUT, SessionController.AWAIT_ACTORS_DRAWN_PROTOCOL_VERSION) { id ->
                    SessionCommand.AwaitActorsDrawn(id, ACTORS_TIMEOUT)
                }
            }
        }
    }

    override suspend fun stopGame() = recordConsole { stopAndAwait() }

    override suspend fun pressKeys(keys: List<String>, durationInMilliseconds: Long) = step {
        sessions.request(durationInMilliseconds + ANSWER_TIMEOUT) { id -> SessionCommand.PressKeys(id, keys, durationInMilliseconds) }
    }

    override suspend fun wait(durationInMilliseconds: Long) = step { answer ->
        delay(durationInMilliseconds)
        answer
    }

    override suspend fun captureScreen() = step {
        sessions.request(ANSWER_TIMEOUT) { id -> SessionCommand.CaptureScreen(id, SCREENSHOT_WIDTH) }
    }

    override suspend fun pressKeySteps(steps: List<HeldKeys>, isCapturing: Boolean): GameStep {
        val all = step {
            sessions.request(steps.sumOf { it.durationInMilliseconds } + ANSWER_TIMEOUT, SessionController.KEY_STEPS_PROTOCOL_VERSION) { id ->
                SessionCommand.PressKeySteps(id, steps.map { KeyHold(it.keys, it.durationInMilliseconds) }, SCREENSHOT_WIDTH.takeIf { isCapturing })
            }
        }
        if (all != GameStep.Unsupported) return all
        // One recording around those of the steps, so that what they print is bounded together.
        val (last, console) = this.console.record { pressOneByOne(steps, isCapturing) }
        return if (last is GameStep.Done) GameStep.Done(console, last.png) else last
    }

    /**
     * Plays [steps] in a session older than the command for all of them, waiting through a step holding nothing.
     *
     * @return What the last one did, or the first one that failed.
     */
    private suspend fun pressOneByOne(steps: List<HeldKeys>, isCapturing: Boolean): GameStep {
        var last: GameStep = GameStep.Done(console = emptyList())
        steps.forEach { held ->
            last = if (held.keys.isEmpty()) wait(held.durationInMilliseconds) else pressKeys(held.keys, held.durationInMilliseconds)
            if (last !is GameStep.Done) return last
        }
        return if (isCapturing) captureScreen() else last
    }

    override suspend fun captureActors(actorTypes: List<String>) = step {
        sessions.request(ANSWER_TIMEOUT, SessionController.CAPTURE_ACTORS_PROTOCOL_VERSION) { id -> SessionCommand.CaptureActors(id, SCREENSHOT_WIDTH, actorTypes) }
    }

    /**
     * Brings the desktop game to the front (Kubriko pauses games whose window isn't focused), does [action] with the answer
     * to that, and turns the final answer into a [GameStep] with the console lines of the time it took.
     */
    private suspend fun step(action: suspend (GameAnswer) -> GameAnswer): GameStep {
        sessions.state.value.playTarget?.takeIf { it != PlayTarget.DESKTOP }?.let { return GameStep.Elsewhere(it) }
        val (answer, console) = this.console.record {
            when (val focused = sessions.request(ANSWER_TIMEOUT, create = SessionCommand::BringToFront)) {
                is GameAnswer.Answered -> if (focused.message is SessionMessage.CommandFailed) focused else action(focused)
                GameAnswer.NotPlaying, GameAnswer.Unsupported, GameAnswer.NoAnswer -> focused
            }
        }
        return when (answer) {
            is GameAnswer.Answered -> when (val message = answer.message) {
                is SessionMessage.CommandFailed -> GameStep.Failed(message.message)
                is SessionMessage.Screenshot -> GameStep.Done(console, png = Base64.getDecoder().decode(message.png))
                is SessionMessage.ActorsCaptured -> GameStep.Done(
                    console = console,
                    png = Base64.getDecoder().decode(message.png),
                    region = message.region?.let { ScreenRegion(it.left, it.top, it.right, it.bottom) },
                )
                else -> GameStep.Done(console)
            }
            GameAnswer.NotPlaying -> GameStep.NotPlaying
            GameAnswer.Unsupported -> GameStep.Unsupported
            GameAnswer.NoAnswer -> GameStep.NoAnswer
        }
    }

    /**
     * Starts the game on [target], replacing a session that was running, and waits until it is up or has ended.
     *
     * @return Whether it is up.
     */
    private suspend fun startAndAwait(firstScene: String?, target: PlayTarget, permission: RunPermission): Boolean {
        stopAndAwait()
        startSession(firstScene, target, permission)
        val session = checkNotNull(sessions.job)
        return merge(
            sessions.state.filterIsInstance<SessionState.Running>().map { true },
            flow {
                session.join()
                emit(false)
            },
        ).first()
    }

    /**
     * @return Whether a session was running.
     */
    private suspend fun stopAndAwait(): Boolean {
        val session = sessions.job?.takeIf { it.isActive } ?: return false
        sessions.stop()
        session.join()
        return true
    }

    private suspend fun recordConsole(action: suspend () -> Boolean) = console.record(action).let { (isSuccessful, entries) ->
        ProjectRunner.RunResult(isSuccessful, entries)
    }

    private companion object {
        const val ANSWER_TIMEOUT = 10_000L
        const val ACTORS_TIMEOUT = 5_000L
        const val SCREENSHOT_WIDTH = 1280
    }
}
