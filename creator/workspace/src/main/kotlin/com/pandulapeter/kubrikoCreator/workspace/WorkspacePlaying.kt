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

import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.template.GameTargets
import com.pandulapeter.kubrikoCreator.template.TargetHost
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Playing the game of the open project: the session, where it plays, and the change a playing game waits to be allowed.
 * Used from the main thread only.
 *
 * @param runGate Asks for the user's approval before code an agent changed runs, which the Scene editor shares.
 * @param gameTargets The platforms the game is built for, or null if they aren't the template's.
 * @param projectUpgrade What the project's template files need: older ones may not honor a first Scene.
 */
public class WorkspacePlaying internal constructor(
    rootDirectory: File,
    private val processes: ProjectProcesses,
    tasks: CreatorTaskRunner,
    private val console: ConsoleLog,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    currentTimeMillis: () -> Long,
    private val runGate: RunGate,
    private val gameTargets: () -> GameTargets?,
    private val projectUpgrade: () -> TemplateUpgrade,
) {
    private val heldChange = HeldGameChange(console, runGate::unapprovedChanges, runGate::unapprovedBuildChanges, runGate::mayLoadChangedCode)

    /** Whether the game playing holds a change waiting for the user to allow it to run ([runWaitingGameChange]). */
    public val isGameWaitingForApproval: StateFlow<Boolean> = heldChange.isWaiting

    internal val sessions = SessionController(
        channel = processes.sessionChannel,
        console = console,
        scope = scope,
        builds = tasks,
        runGame = processes.runGame,
        isFirstBuild = FirstBuilds(rootDirectory, tasks::awaitKnownGameModulePath, ioDispatcher)::isFirstFor,
        onEnding = heldChange::clear,
    )

    /** Whether the session process is idle, starting, or running. */
    public val sessionState: StateFlow<SessionState> = sessions.state

    private val players: TargetPlayers = TargetPlayers.of(
        rootDirectory = rootDirectory,
        processes = processes,
        tasks = tasks,
        console = console,
        ioDispatcher = ioDispatcher,
        targets = gameTargets,
        androidDevices = ::androidDevices,
        iosSimulators = ::iosSimulators,
        heldChange = heldChange,
    )

    /** Where the game can be played, and where Play plays it. */
    public val playTargets: PlayTargetChoice = PlayTargetChoice(
        rootDirectory = rootDirectory,
        sources = players.sources,
        scope = scope,
        ioDispatcher = ioDispatcher,
    )

    /** Makes new iOS simulators, each chosen in Play's menu once it is made. */
    public val iosSimulatorSetup: IosSimulatorSetup = IosSimulatorSetup(processes.tools, scope, ioDispatcher) { target ->
        playTargets.choose(target)
        playTargets.startRefresh()
    }
    private val gameBuilds = GameBuilds(
        rootDirectory = rootDirectory,
        sessions = sessions,
        builds = tasks,
        console = console,
        heldChange = heldChange,
        scope = scope,
        ioDispatcher = ioDispatcher,
        currentTimeMillis = currentTimeMillis,
    )

    /**
     * Plays the game on [target], from its first Scene or [firstScene], which a project whose template files are older than
     * that may not honor, as the console says then. It allows the project's code to run as it is now: if an agent changes it
     * while it is built, the game isn't started, as the console says.
     */
    public fun play(firstScene: String? = null, target: PlayTarget = playTargets.targets.value.chosen): Unit = runGate.approvingCurrent {
        start(firstScene, target, UsersRunPermission(runGate::unapprovedChanges, console, WorkspaceStatus.GAME_CHANGED_BEFORE_START, WorkspaceStatus.GAME_UNCOMPARED_BEFORE_START))
    }

    /** Updates the game playing with the change it holds, approving it. */
    public fun runWaitingGameChange(): Unit = runGate.approvingCurrent(heldChange::applyApproved)

    /** Stops the session process, if one runs. */
    public fun stop(): Unit = sessions.stop()

    /**
     * Opens Android's guide to creating emulators in the browser, off the main thread.
     */
    public fun openAndroidEmulatorGuide() {
        scope.launch(ioDispatcher) { AndroidEmulatorGuide(processes.openBrowser, console).open() }
    }

    /**
     * Plays the game as [play] does, but without approving what an agent changed: the AI's tool asks the user itself,
     * once more through [permission] when the game is built.
     */
    internal fun start(firstScene: String?, target: PlayTarget, permission: RunPermission) {
        if (firstScene != null && projectUpgrade() is TemplateUpgrade.Needed) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.PLAY_FROM_SCENE_NEEDS_UPGRADE, arguments = listOf(firstScene)))
        }
        when (target.kind) {
            PlayTarget.Kind.DESKTOP -> sessions.play(firstScene, permission, gameBuilds::prepareLaunch)
            PlayTarget.Kind.WEB, PlayTarget.Kind.ANDROID, PlayTarget.Kind.IOS -> sessions.playElsewhere(target) { progress ->
                players.play(target, firstScene, permission, progress::onPhase, progress::onUp)
            }
        }
    }

    /**
     * Updates the game playing with the change it holds, if any, once it may run.
     */
    internal fun applyApprovedChange() = heldChange.applyApproved()

    /**
     * Tells the game playing that the project's code changed.
     */
    internal fun onCodeChanged() {
        gameBuilds.onCodeChanged()
        players.onCodeChanged()
    }

    private fun androidDevices() = gameTargets()?.androidSdk()?.let { AndroidDevices(it, processes.tools) }

    private fun iosSimulators() = IosSimulators(processes.tools).takeIf { gameTargets()?.canBuildIos ?: TargetHost.System.canBuildIos }
}
