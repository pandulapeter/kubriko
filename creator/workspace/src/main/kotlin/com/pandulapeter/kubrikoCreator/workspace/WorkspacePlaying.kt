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

import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.StoryReading
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.session.GameLaunchPreparation
import com.pandulapeter.kubrikoCreator.template.GameTargets
import com.pandulapeter.kubrikoCreator.template.TargetHost
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

/**
 * Playing the game of the open project: the session, where it plays, and the change a playing game waits to be allowed.
 * Used from the main thread only.
 *
 * @param runGate Asks for the user's approval before code an agent changed runs, which the Scene editor shares.
 * @param gameTargets The platforms the game is built for, or null if they aren't the template's.
 * @param entryPoints What the project can start, once Gradle has named it.
 * @param projectUpgrade What the project's template files need: older ones may not honor where it starts.
 * @param model The project's types, or null if it has none built from Blocks.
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
    private val entryPoints: StateFlow<EntryPoints?>,
    private val projectUpgrade: () -> TemplateUpgrade,
    model: () -> ProjectModel?,
) {
    private val switchReport = PlaySwitchReport(PlaySwitches(rootDirectory, entryPoints::value), projectUpgrade, model, console, scope, ioDispatcher)

    private val heldChange = HeldGameChange(console, runGate::unapprovedChanges, runGate::mayLoadChangedCode)

    private val heldStart = HeldGameStart(runGate, console)

    /** Whether the game playing holds a change waiting for the user to allow it to run ([runWaitingCode]). */
    public val isGameWaitingForApproval: StateFlow<Boolean> = heldChange.isWaiting

    /** What the game the user started waits for before it starts, which [runWaitingCode] allows, or null if none waits. */
    public val gameStartWait: StateFlow<GameStartWait?> = heldStart.waiting

    internal val sessions = SessionController(
        channel = processes.sessionChannel,
        console = console,
        scope = scope,
        builds = tasks,
        runGame = processes.runGame,
        isFirstBuild = FirstBuilds(rootDirectory, tasks::awaitKnownEntryPoints, ioDispatcher)::isFirstFor,
        onEnding = heldChange::clear,
    )

    /** The project's own tools, which run beside the game. */
    public val tools: ToolRuns = ToolRuns(
        rootDirectory = rootDirectory,
        builds = tasks,
        runTool = processes.runTool,
        permission = runGate::permissionOnce,
        console = console,
        scope = scope,
        ioDispatcher = ioDispatcher,
    )

    private val shownStates = ShownStates(sessions, console, projectUpgrade, scope)

    private val followedStory = FollowedStory(sessions, scope)

    /** Where the story of the game played on the desktop is, or null while there is none, asked of the game while this is collected. */
    public val story: StateFlow<StoryReading?> = followedStory.reading

    /** Whether the session process is idle, starting, or running. */
    public val sessionState: StateFlow<SessionState> = sessions.state

    private val players: TargetPlayers = TargetPlayers.of(
        rootDirectory = rootDirectory,
        processes = processes,
        tasks = tasks,
        console = console,
        ioDispatcher = ioDispatcher,
        targets = gameTargets,
        entryPoints = entryPoints::value,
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

    init {
        // Gradle names what a project laid out by hand is built for only a while after the places were first looked for.
        scope.launch {
            entryPoints.map { TargetPlayers.targetsBeside(it, isTemplates = false) }.distinctUntilChanged().drop(1).collect { playTargets.startRefresh() }
        }
    }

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
        restartPermission = { heldStart.permission(isAllowed = false) },
        scope = scope,
        ioDispatcher = ioDispatcher,
        currentTimeMillis = currentTimeMillis,
    )

    /**
     * Plays the game on [target], from its beginning or [start], which a project whose template files are older than
     * that may not honor, as the console says then. It allows the project's code to run as it is once its turn to build
     * comes: if an agent changes it while it is built, the game waits to be allowed to start ([gameStartWait]). A game that
     * plays goes on until the new one may start.
     */
    public fun play(start: GameStart = GameStart(), target: PlayTarget = playTargets.targets.value.chosen): Unit =
        start(start, target, heldStart.permission(isAllowed = true))

    /** Lets the game that waits start, or updates the game playing with the change it holds, approving the project's code. */
    public fun runWaitingCode() {
        if (!heldStart.allow()) runGate.approvingCurrent(heldChange::applyApproved)
    }

    /** Lets the game that waits start once the assistant is done, approving the project's code as it is by then. */
    public fun playOnceAssistantIsDone(): Unit = heldStart.allowOnceAssistantIsDone()

    /**
     * Has the game played on the desktop show its Actors' states above them from now on, or no longer if not [isShown], the
     * one that plays already too.
     */
    public fun showStates(isShown: Boolean): Unit = shownStates.show(isShown)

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
     *
     * @param entryPoint What is started, one of the kind [target] plays, or null for the one that is chosen.
     */
    internal fun start(start: GameStart, target: PlayTarget, permission: RunPermission, entryPoint: EntryPoint? = null) {
        switchReport.onPlayed(start, target.kind, entryPoint)
        when (target.kind) {
            PlayTarget.Kind.DESKTOP -> playOnDesktop(start, permission, entryPoint)
            PlayTarget.Kind.WEB, PlayTarget.Kind.ANDROID, PlayTarget.Kind.IOS -> sessions.playElsewhere(target, permission, entryPoint) { progress ->
                players.play(target, start, entryPoint, progress)
            }
        }
    }

    private fun playOnDesktop(start: GameStart, permission: RunPermission, entryPoint: EntryPoint?) {
        // Kept for when the game starts again to take a change in, which another one chosen meanwhile doesn't change.
        var started = entryPoint
        sessions.play(
            start = start,
            permission = permission,
            entryPoint = entryPoint,
            compile = { hold -> gameBuilds.compile(hold, started) },
            prepareLaunch = { hold ->
                (started ?: hold.entryPoint(EntryPoint.Kind.DESKTOP))?.let { found ->
                    started = found
                    gameBuilds.prepareLaunch(hold, found)
                } ?: GameLaunchPreparation.Failed
            },
        )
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

    /**
     * Stops the game and the tools, and returns once they are gone.
     */
    internal suspend fun closeAndJoin() = coroutineScope {
        launch { tools.closeAndJoin() }
        sessions.closeAndJoin()
    }

    private fun androidDevices() = gameTargets()?.androidSdk()?.let { AndroidDevices(it, processes.tools) }

    private fun iosSimulators() = IosSimulators(processes.tools).takeIf { gameTargets()?.canBuildIos ?: TargetHost.System.canBuildIos }
}
