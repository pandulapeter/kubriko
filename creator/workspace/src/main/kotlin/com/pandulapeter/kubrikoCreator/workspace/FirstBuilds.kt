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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Tells the first time a project is built to be played, which compiles everything (and may download what it is built
 * with), by the output its builds leave, whatever they were for: opening a Scene compiles what Play does on the desktop.
 *
 * @param gameModule The Gradle path of the game's module, waited for while it isn't known.
 */
internal class FirstBuilds(
    private val rootDirectory: File,
    private val gameModule: suspend () -> String,
    private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Whether nothing shows that the game was built for [target]'s platform before. For the desktop and the web, it waits until the
     * game's module is known, which it never is in a project without one.
     */
    suspend fun isFirstFor(target: PlayTarget): Boolean = withContext(ioDispatcher) {
        when (target.kind) {
            PlayTarget.Kind.DESKTOP -> !hasDesktopClasses(moduleDirectory())
            PlayTarget.Kind.WEB -> !File(moduleDirectory(), WebPlayer.DISTRIBUTION_PATH).exists()
            PlayTarget.Kind.ANDROID -> !File(rootDirectory, AndroidApp.OUTPUT_PATH).exists()
            PlayTarget.Kind.IOS -> !File(File(rootDirectory, IosSimulatorPlayer.BUILD_PATH), IosSimulatorPlayer.PRODUCTS_PATH).exists()
        }
    }

    private suspend fun moduleDirectory() = File(rootDirectory, gameModule().removePrefix(":").replace(':', File.separatorChar))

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
