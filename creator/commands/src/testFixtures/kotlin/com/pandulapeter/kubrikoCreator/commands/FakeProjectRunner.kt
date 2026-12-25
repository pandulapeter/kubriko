/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry

public class FakeProjectRunner(
    var result: ProjectRunner.RunResult = ProjectRunner.RunResult(isSuccessful = true, console = emptyList()),
    var step: GameStep = GameStep.Done(console = emptyList()),
    var targets: PlayTargets = PlayTargets(available = listOf(PlayTarget.DESKTOP), chosen = PlayTarget.DESKTOP),
) : ProjectRunner {
    val calls = mutableListOf<String>()

    override suspend fun build(permission: RunPermission) = run("build", permission)

    override suspend fun playTargets() = targets.also { calls += "targets" }

    /**
     * Called by [play] and [startGame] while they build, before they ask whether the game may start, and by [build] while it
     * waits for another build, before it asks whether it may run, but not when they go on after an answer.
     */
    var onAboutToAsk: suspend () -> Unit = {}

    /**
     * What [gameEntryPoints] answers.
     */
    var entryPoints: List<GameEntryPoint>? = emptyList()

    override suspend fun gameEntryPoints() = entryPoints

    override fun knownGameEntryPoints() = entryPoints

    override suspend fun play(durationInMilliseconds: Long, target: PlayTarget, permission: RunPermission, entryPoint: String?) =
        run("play $durationInMilliseconds" + target.suffix + entryPoint.suffix, permission)

    override suspend fun startGame(start: GameStart, target: PlayTarget, permission: RunPermission, entryPoint: String?) =
        run(listOfNotNull("start", start.scene, start.beat?.let { "at $it" }).joinToString(" ") + target.suffix + entryPoint.suffix, permission)

    private suspend fun run(call: String, permission: RunPermission): ProjectRunner.RunResult {
        onAboutToAsk()
        while (!permission.isGiven()) if (!permission.ask()) return ProjectRunner.RunResult(isSuccessful = false, console = emptyList())
        calls += call
        return result
    }

    override suspend fun stopGame() = result.also { calls += "stop" }

    /**
     * What [tools] answers.
     */
    var toolNames: List<String>? = emptyList()

    override suspend fun tools() = toolNames

    /**
     * What [runningTools] answers.
     */
    var runningToolNames = emptyList<String>()

    override fun runningTools() = runningToolNames

    override suspend fun runTool(name: String, permission: RunPermission) = run("run $name", permission)

    override suspend fun stopTool(name: String) = result.also { calls += "stop $name" }

    override suspend fun pressKeys(keys: List<String>, durationInMilliseconds: Long) = step.also { calls += "press ${keys.joinToString("+")} $durationInMilliseconds" }

    override suspend fun wait(durationInMilliseconds: Long) = step.also { calls += "wait $durationInMilliseconds" }

    override suspend fun captureScreen() = step.also { calls += "screenshot" }

    override suspend fun pressKeySteps(steps: List<HeldKeys>, isCapturing: Boolean): GameStep {
        steps.forEach { held ->
            calls += "press ${held.keys.joinToString("+")} ${held.durationInMilliseconds}"
            if (step !is GameStep.Done) return step
        }
        if (isCapturing) calls += "screenshot"
        return step
    }

    /**
     * What [captureActors] answers; [step] while null.
     */
    var capturedActors: GameStep? = null

    override suspend fun captureActors(actorTypes: List<String>) = (capturedActors ?: step).also { calls += "capture ${actorTypes.joinToString("+")}" }

    private val PlayTarget.suffix get() = if (this == PlayTarget.DESKTOP) "" else " on $id"

    private val String?.suffix get() = if (this == null) "" else " from $this"

    companion object {
        fun failing(vararg console: ConsoleEntry) = FakeProjectRunner(ProjectRunner.RunResult(isSuccessful = false, console = console.toList()))
    }
}
