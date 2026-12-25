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

/**
 * Builds and plays the project for action commands, reporting what the console showed meanwhile.
 */
public interface ProjectRunner {

    /**
     * Compiles the project's desktop module.
     *
     * @param permission What it is built with, asked once no other build runs, which may have taken a while.
     */
    public suspend fun build(permission: RunPermission = RunPermission.Given): RunResult

    /**
     * Looks for where the game can be played now.
     */
    public suspend fun playTargets(): PlayTargets

    /**
     * What the project can start its game from, once Gradle named it, or null if it can't.
     */
    public suspend fun gameEntryPoints(): List<GameEntryPoint>?

    /**
     * [gameEntryPoints] as far as they are known, without asking Gradle or waiting for a build, or null while they aren't.
     */
    public fun knownGameEntryPoints(): List<GameEntryPoint>?

    /**
     * Builds and starts the game on [target], lets it run for [durationInMilliseconds] once it is up, and stops it.
     *
     * @param permission What the game starts with once the project is built.
     * @param entryPoint The ID of what is started, one of [gameEntryPoints] of the target's kind, or null for the one the user plays.
     * @return Whether the game started, and what the console showed meanwhile.
     */
    public suspend fun play(
        durationInMilliseconds: Long,
        target: PlayTarget = PlayTarget.DESKTOP,
        permission: RunPermission = RunPermission.Given,
        entryPoint: String? = null,
    ): RunResult

    /**
     * Builds and starts the game on [target], waits until it is up, and leaves it running for [pressKeys], [wait], and
     * [captureScreen], until [stopGame].
     *
     * @param start Where in the game it starts.
     * @param permission What the game starts with once the project is built.
     * @param entryPoint As in [play].
     * @return Whether the game started, and what the console showed meanwhile.
     */
    public suspend fun startGame(
        start: GameStart = GameStart(),
        target: PlayTarget = PlayTarget.DESKTOP,
        permission: RunPermission = RunPermission.Given,
        entryPoint: String? = null,
    ): RunResult

    /**
     * @return Whether a game was running, and what the console showed while it stopped.
     */
    public suspend fun stopGame(): RunResult

    /**
     * The names of the project's own tools, which run beside the game ([runTool]), once Gradle named them, or null if it can't.
     */
    public suspend fun tools(): List<String>?

    /**
     * The names of the tools that run, which one the project no longer calls a tool may do too.
     */
    public fun runningTools(): List<String>

    /**
     * Builds the tool called [name], one of [tools], and starts it beside the game, unless it runs already, returning once it runs.
     *
     * @param permission What it starts with once it is built.
     * @return Whether it runs, and what the console showed meanwhile.
     */
    public suspend fun runTool(name: String, permission: RunPermission = RunPermission.Given): RunResult

    /**
     * Stops the tool called [name], returning once it is gone.
     *
     * @return Whether it ran, and what the console showed while it stopped.
     */
    public suspend fun stopTool(name: String): RunResult

    /**
     * Holds [keys] (named as in `java.awt.event.KeyEvent`, without `VK_`) down together in the running game for
     * [durationInMilliseconds], then releases them.
     */
    public suspend fun pressKeys(keys: List<String>, durationInMilliseconds: Long): GameStep

    /**
     * Lets the running game run for [durationInMilliseconds].
     */
    public suspend fun wait(durationInMilliseconds: Long): GameStep

    /**
     * Captures what the running game shows, as a PNG.
     */
    public suspend fun captureScreen(): GameStep

    /**
     * Holds the keys of each of [steps] down in the running game for its duration, one after the other, then captures what
     * it shows (as [captureScreen] does) when [isCapturing].
     */
    public suspend fun pressKeySteps(steps: List<HeldKeys>, isCapturing: Boolean): GameStep

    /**
     * Captures what the running game shows, as [captureScreen] does, with the region its Actors whose classes have one of
     * the simple names [actorTypes] take up in that moment ([GameStep.Done.region], null when none is in view).
     */
    public suspend fun captureActors(actorTypes: List<String>): GameStep

    /**
     * @param isSuccessful Whether the build succeeded, or the game started.
     * @param console What the console showed meanwhile.
     */
    public data class RunResult(
        val isSuccessful: Boolean,
        val console: List<ConsoleEntry>,
    )
}
