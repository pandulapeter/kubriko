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
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.commands.GameEntryPoint
import com.pandulapeter.kubrikoCreator.commands.GameStep
import com.pandulapeter.kubrikoCreator.commands.HeldKeys
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.PlayTargets
import com.pandulapeter.kubrikoCreator.commands.ProjectRunner
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.commands.ScreenRegion
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import kotlinx.coroutines.delay
import java.io.File
import java.util.Base64

/**
 * Builds and plays the project for the AI's action tools.
 */
internal class WorkspaceRunner(
    private val sessions: SessionController,
    private val startSession: (start: GameStart, target: PlayTarget, permission: RunPermission, entryPoint: EntryPoint?) -> Unit,
    private val playTargets: suspend () -> PlayTargets = { PlayTargets(listOf(PlayTarget.DESKTOP), PlayTarget.DESKTOP) },
    private val builds: ProjectBuilds,
    private val console: ConsoleLog,
    private val classpathFile: File,
    private val rootDirectory: File,
    private val tools: ToolRuns,
    private val entryPoints: suspend () -> EntryPoints?,
    private val knownEntryPoints: () -> EntryPoints?,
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

    override suspend fun play(durationInMilliseconds: Long, target: PlayTarget, permission: RunPermission, entryPoint: String?) = recordConsole {
        if (!startSession(GameStart(), target, permission, entryPoint)) return@recordConsole false
        val play = sessions.lastSession?.play
        val hasStarted = sessions.awaitStarted()
        if (hasStarted) {
            delay(durationInMilliseconds)
            // The user may have started a game of their own meanwhile.
            if (sessions.lastSession?.play === play) sessions.stopAndAwait()
        }
        hasStarted
    }

    override suspend fun startGame(start: GameStart, target: PlayTarget, permission: RunPermission, entryPoint: String?) = recordConsole {
        if (!startSession(start, target, permission, entryPoint)) return@recordConsole false
        sessions.awaitStarted().also { hasStarted ->
            if (hasStarted && target == PlayTarget.DESKTOP) {
                sessions.request(ANSWER_TIMEOUT, create = SessionCommand::BringToFront)
                // So that a screenshot taken right away shows the first Scene; a game that can't tell starts all the same.
                sessions.request(ACTORS_TIMEOUT + ANSWER_TIMEOUT, GameRequests.AWAIT_ACTORS_DRAWN_PROTOCOL_VERSION) { id ->
                    SessionCommand.AwaitActorsDrawn(id, ACTORS_TIMEOUT)
                }
            }
        }
    }

    /**
     * Starts the game from the entry point whose ID is [entryPoint], or the one that is chosen, unless that one is gone.
     */
    private suspend fun startSession(start: GameStart, target: PlayTarget, permission: RunPermission, entryPoint: String?): Boolean {
        val started = entryPoint?.let { id -> entryPoints()?.available?.firstOrNull { it.id == id } ?: return false }
        startSession(start, target, permission, started)
        return true
    }

    override suspend fun gameEntryPoints(): List<GameEntryPoint>? = entryPoints()?.ofGame()

    override fun knownGameEntryPoints(): List<GameEntryPoint>? = knownEntryPoints()?.ofGame()

    private fun EntryPoints.ofGame() = (available - tools.toSet()).map { found ->
        GameEntryPoint(id = found.id, kind = PlayTarget.Kind.entries.first { it.entryPointKind == found.kind }, name = found.name, isChosen = chosen[found.kind]?.id == found.id)
    }

    override suspend fun stopGame() = recordConsole { sessions.stopAndAwait() }

    override suspend fun tools(): List<String>? = entryPoints()?.tools?.map { it.nameIn(rootDirectory) }

    override fun runningTools() = tools.running.value.map { it.nameIn(rootDirectory) }

    override suspend fun runTool(name: String, permission: RunPermission) = recordConsole { entryPoints()?.tools?.firstOrNull { it.nameIn(rootDirectory) == name }?.let { tools.runAndAwait(it, permission) } == true }

    override suspend fun stopTool(name: String) = recordConsole {
        tools.running.value.firstOrNull { it.nameIn(rootDirectory) == name }?.let { tools.stopAndAwait(it) } == true
    }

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
            sessions.request(steps.sumOf { it.durationInMilliseconds } + ANSWER_TIMEOUT, GameRequests.KEY_STEPS_PROTOCOL_VERSION) { id ->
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
        sessions.request(ANSWER_TIMEOUT, GameRequests.CAPTURE_ACTORS_PROTOCOL_VERSION) { id -> SessionCommand.CaptureActors(id, SCREENSHOT_WIDTH, actorTypes) }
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

    private suspend fun recordConsole(action: suspend () -> Boolean) = console.record(action).let { (isSuccessful, entries) ->
        ProjectRunner.RunResult(isSuccessful, entries)
    }

    private companion object {
        const val ANSWER_TIMEOUT = 10_000L
        const val ACTORS_TIMEOUT = 5_000L
        const val SCREENSHOT_WIDTH = 1280
    }
}
