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
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.template.GameTarget
import com.pandulapeter.kubrikoCreator.template.GameTargets
import kotlinx.coroutines.CoroutineDispatcher
import java.io.File

/**
 * Plays the game anywhere but the desktop, and finds where: the browser once the game is built for the web, Android's devices
 * and emulators once it is built for Android and its SDK is found, and this Mac's iOS simulators once that target is on and Xcode
 * is there.
 *
 * @param targets The game's targets, or null if they aren't the template's, which the project's files tell at once.
 * @param entryPoints What the project can start as Gradle named it last, or null before it did, which tells of the platforms
 *   that aren't the template's.
 * @param androidDevices The devices of the Android SDK the project builds with, or null if there is none. Blocks.
 * @param iosSimulators This Mac's simulators, or null if it can't build for iOS. Blocks.
 */
internal class TargetPlayers(
    private val targets: () -> GameTargets?,
    private val entryPoints: () -> EntryPoints?,
    private val androidDevices: () -> AndroidDevices?,
    private val web: WebPlayer,
    private val android: AndroidPlayer,
    private val iosSimulators: () -> IosSimulators?,
    private val ios: IosSimulatorPlayer,
) {
    /**
     * Each finds the places of one kind the game can be played on now, as [PlayTargetChoice] takes them. They block.
     */
    val sources: List<suspend () -> FoundPlaces> = listOf(
        { if (isBuiltFor(GameTarget.WEB)) FoundPlaces(PlayTarget.Kind.WEB, listOf(PlayTarget.WEB)) else FoundPlaces.NONE },
        { androidDevices().takeIf { isBuiltFor(GameTarget.ANDROID) }?.let { FoundPlaces(PlayTarget.Kind.ANDROID, it.targets()) } ?: FoundPlaces.NONE },
        { iosSimulators().takeIf { isBuiltFor(GameTarget.IOS) }?.let { FoundPlaces(PlayTarget.Kind.IOS, it.targets()) } ?: FoundPlaces.NONE },
    )

    /**
     * Plays the game on [target] from [entryPoint], or the one of its kind that is chosen, as [SessionController.playElsewhere]
     * runs it, telling [progress] how it goes.
     */
    suspend fun play(target: PlayTarget, start: GameStart, entryPoint: EntryPoint?, progress: SessionProgress): Boolean = when (target.kind) {
        PlayTarget.Kind.DESKTOP -> error("The desktop is played through a session.")
        PlayTarget.Kind.WEB -> web.play(start, entryPoint, progress.permission, progress::takeOver, progress::onUp)
        PlayTarget.Kind.ANDROID -> android.play(target, start, entryPoint, progress.permission, progress::takeOver, progress::onPhase, progress::onUp)
        PlayTarget.Kind.IOS -> ios.play(target, start, entryPoint, progress.permission, progress::takeOver, progress::onPhase, progress::onUp)
    }

    /**
     * Builds the game in the browser again, if it plays there.
     */
    fun onCodeChanged() = web.onCodeChanged()

    /**
     * Whether the game is built for [target]: what Gradle named isn't asked about the template's own modules, since it is
     * asked again only when something is built.
     */
    private fun isBuiltFor(target: GameTarget): Boolean {
        val states = targets()?.read()
        return states?.any { it.target == target && it.isOn } == true || target in targetsBeside(entryPoints(), isTemplates = states != null)
    }

    companion object {
        /**
         * The Gradle path of the module the template builds [target] in.
         */
        fun templateModuleOf(target: GameTarget): String = if (target == GameTarget.ANDROID) ":androidApp" else ":"

        /**
         * The targets [entryPoints] has entry points for, besides those in the template's own modules if the project
         * [isTemplates].
         */
        fun targetsBeside(entryPoints: EntryPoints?, isTemplates: Boolean): Set<GameTarget> = entryPoints?.available.orEmpty().mapNotNullTo(HashSet()) { entryPoint ->
            when (entryPoint.kind) {
                EntryPoint.Kind.DESKTOP -> null
                EntryPoint.Kind.WEB -> GameTarget.WEB
                EntryPoint.Kind.ANDROID -> GameTarget.ANDROID
                EntryPoint.Kind.IOS -> GameTarget.IOS
            }?.takeUnless { isTemplates && templateModuleOf(it) == entryPoint.modulePath }
        }

        /**
         * The players of the project in [rootDirectory], which build through [tasks] and run [processes]' tools.
         *
         * @param heldChange Holds the changes the web game may not be built again with yet ([WebPlayer]).
         */
        fun of(
            rootDirectory: File,
            processes: ProjectProcesses,
            tasks: CreatorTaskRunner,
            console: ConsoleLog,
            ioDispatcher: CoroutineDispatcher,
            targets: () -> GameTargets?,
            entryPoints: () -> EntryPoints?,
            androidDevices: () -> AndroidDevices?,
            iosSimulators: () -> IosSimulators?,
            heldChange: HeldGameChange,
        ) = TargetPlayers(
            targets = targets,
            entryPoints = entryPoints,
            androidDevices = androidDevices,
            web = WebPlayer(
                builds = tasks,
                openBrowser = processes.openBrowser,
                console = console,
                ioDispatcher = ioDispatcher,
                heldChange = heldChange,
            ),
            android = AndroidPlayer(
                devices = androidDevices,
                builds = tasks,
                tools = processes.tools,
                console = console,
                ioDispatcher = ioDispatcher,
            ),
            iosSimulators = iosSimulators,
            ios = IosSimulatorPlayer(rootDirectory, iosSimulators, tasks, processes.tools, console, ioDispatcher),
        )
    }
}
