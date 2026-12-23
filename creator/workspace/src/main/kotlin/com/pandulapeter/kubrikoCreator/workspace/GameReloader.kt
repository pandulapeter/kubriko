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

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.session.ClassShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.File

/**
 * Brings a game started with Compose Hot Reload up to date with every change made while it plays: the project is built,
 * and the changed classes are reloaded into the running game when only their code changed, or the game is started again
 * when a class changed in a way a reload can't apply ([ClassShape]).
 *
 * Changes made while one is applied are applied together after it. No other build runs from the build of a change until the
 * reload is over ([buildAndRun]): a reload hands over whatever class files changed since the last one, as they are when it
 * runs, so that one another build compiled would neither have been compared nor be among the shapes read.
 *
 * @param builds The project's builds, which [buildClasses] and [reload] are given one hold of.
 * @param buildClasses Builds the project, returning the folders of its own classes, or null if the build failed.
 * @param isGameRunning Waits until the game that plays has started, returning whether one plays.
 * @param isGamePlaying Whether a game plays right now, without waiting for one that starts.
 * @param reload Runs the reload task with the given name, which hands the classes built last to the game, returning whether
 *   it succeeded.
 * @param restartGame Builds the game with what it is given and starts it again, as it was started last time, returning once
 *   that is no longer needed.
 * @param heldChange Holds the changes while code an agent changed waits for the user to allow running it.
 */
internal class GameReloader(
    scope: CoroutineScope,
    private val builds: ProjectBuilds,
    private val buildClasses: suspend (BuildHold) -> List<File>?,
    private val readShapes: suspend (List<File>) -> Map<String, ClassShape>,
    private val isGameRunning: suspend () -> Boolean,
    private val isGamePlaying: () -> Boolean,
    private val reload: suspend (hold: BuildHold, taskName: String) -> Boolean,
    private val restartGame: suspend (BuildHold) -> Unit,
    private val console: ConsoleLog,
    private val heldChange: HeldGameChange = HeldGameChange(console),
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
) {
    /**
     * A game that can be reloaded, and the shapes of the classes it runs.
     */
    private class Game(
        val reloadTaskName: String,
        var shapes: Map<String, ClassShape>,
    )

    @Volatile
    private var game: Game? = null
    private val changes = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            for (change in changes) {
                try {
                    applyChanges()
                } catch (exception: Exception) {
                    if (exception is CancellationException) throw exception
                    console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_CHANGES_NOT_APPLIED, isError = true, arguments = listOf(exception.message ?: exception.toString())))
                }
            }
        }
    }

    /**
     * Records the game about to start: one that [reloadTaskName] reloads, running classes of [shapes], or, when
     * [reloadTaskName] is null, one that changes don't reach.
     */
    fun onGameStarting(reloadTaskName: String?, shapes: Map<String, ClassShape>) {
        game = reloadTaskName?.let { Game(it, shapes) }
    }

    /**
     * Applies the project's changes to the game that plays, if it can be reloaded, or to the one that starts once it is up.
     */
    fun onCodeChanged() {
        changes.trySend(Unit)
    }

    private suspend fun applyChanges() {
        val isGameJustStarted = !isGamePlaying()
        if (!isGameRunning()) return
        // Read once the game is up, since one that starts is known only after its build, which the change may have missed.
        val game = game ?: return
        if (!heldChange.mayApply(WorkspaceStatus.GAME_WAITING_FOR_APPROVAL, isAllowed = isGameJustStarted, retry = ::onCodeChanged)) return
        builds.buildAndRun(
            permission = heldChange.permissionToApply(WorkspaceStatus.GAME_WAITING_FOR_APPROVAL, retry = ::onCodeChanged),
            build = { hold -> buildClasses(hold)?.let { readShapes(it) }?.takeIf { isStillPlayingOrWaits(game) } },
        ) { hold, built -> bringUpToDate(game, built, hold) }
    }

    /**
     * Whether [game] still plays. If one that may take its place is starting, the changes are looked at again after that,
     * since [game] plays on if it can't.
     */
    private fun isStillPlayingOrWaits(game: Game): Boolean {
        if (isStillPlaying(game)) return true
        if (this.game === game) onCodeChanged()
        return false
    }

    /**
     * Brings [game] up to date with the classes of the shapes [built], which [hold] built.
     */
    private suspend fun bringUpToDate(game: Game, built: Map<String, ClassShape>, hold: BuildHold) {
        if (!isStillPlayingOrWaits(game)) return
        val changedClasses = ClassShape.changesNeedingRestart(game.shapes, built)
        if (changedClasses.isNotEmpty()) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_RESTARTING, arguments = listOf(typeNamesOf(changedClasses).joinToString())))
            return restartGame(hold)
        }
        val startTime = currentTimeMillis()
        val isReloaded = reload(hold, game.reloadTaskName)
        hold.reportBuildChanges()
        if (isReloaded) game.shapes += built
        if (!isStillPlaying(game)) return
        if (isReloaded) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_RELOADED, arguments = listOf(((currentTimeMillis() - startTime) / 100 / 10f).toString())))
        } else {
            console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_RELOAD_FAILED, isError = true))
            restartGame(hold)
        }
    }

    /**
     * Whether [game] still plays, after a build or a reload that it may have been stopped or replaced during: what was
     * done for a game that is gone is neither reported nor followed by a restart.
     */
    private fun isStillPlaying(game: Game) = this.game === game && isGamePlaying()

    /**
     * The top-level types [classNames] belong to, by their simple names, as the user knows them.
     */
    private fun typeNamesOf(classNames: List<String>) = classNames.map { it.substringAfterLast('/').substringBefore('$') }.distinct()
}
