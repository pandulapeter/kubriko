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
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Tells the first time a project is built to be played, which compiles everything (and may download what it is built
 * with), by the output its builds leave, whatever they were for: opening a Scene compiles what Play does on the desktop.
 *
 * @param entryPoints What the project can start, waited for while it isn't known.
 */
internal class FirstBuilds(
    private val rootDirectory: File,
    private val entryPoints: suspend () -> EntryPoints,
    private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Whether nothing shows that the game was built for [target]'s platform before. It waits until what
     * the project can start is known, and one without an entry point there isn't built for it at all.
     */
    suspend fun isFirstFor(target: PlayTarget): Boolean = withContext(ioDispatcher) {
        when (target.kind) {
            PlayTarget.Kind.DESKTOP -> isFirstIn(EntryPoint.Kind.DESKTOP) { hasDesktopClasses(it.directory) }
            PlayTarget.Kind.WEB -> isFirstIn(EntryPoint.Kind.WEB) { File(it.directory, WebPlayer.DISTRIBUTION_PATH).exists() }
            PlayTarget.Kind.ANDROID -> isFirstIn(EntryPoint.Kind.ANDROID) { AndroidApp.builtBy(it) != null }
            PlayTarget.Kind.IOS -> isFirstIn(EntryPoint.Kind.IOS) { File(IosSimulatorPlayer.buildDirectoryOf(rootDirectory, it), IosSimulatorPlayer.PRODUCTS_PATH).exists() }
        }
    }

    private suspend fun isFirstIn(kind: EntryPoint.Kind, isBuilt: (EntryPoint) -> Boolean) = entryPoints().chosen[kind]?.let { !isBuilt(it) } ?: false

    /**
     * Whether [module] was compiled for the desktop. Each Kotlin target compiles into a folder named after it, and only the
     * desktop's may have any name.
     */
    private fun hasDesktopClasses(module: File) = File(module, CLASSES_PATH).list().orEmpty().any { target -> target !in OTHER_TARGETS && !target.startsWith(IOS_TARGET_PREFIX) }

    private companion object {
        const val CLASSES_PATH = "build/classes/kotlin"
        const val IOS_TARGET_PREFIX = "ios"
        val OTHER_TARGETS = setOf("android", "js", "metadata", "wasmJs")
    }
}
