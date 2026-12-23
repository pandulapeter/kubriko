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
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Tells the first time a project is built to be played, which compiles everything (and may download what it is built
 * with), by the output its builds leave.
 *
 * @param gameModule The Gradle path of the game's module, or null while it isn't known.
 */
internal class FirstBuilds(
    private val rootDirectory: File,
    private val gameModule: () -> String?,
    private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Whether nothing shows that the game was built for [target]'s platform before.
     */
    suspend fun isFirstFor(target: PlayTarget): Boolean {
        val output = when (target.kind) {
            PlayTarget.Kind.DESKTOP -> SessionInitScript.playClasspathFileOf(rootDirectory)
            PlayTarget.Kind.WEB -> File(moduleDirectoryOf(gameModule() ?: return false), WebPlayer.DISTRIBUTION_PATH)
            PlayTarget.Kind.ANDROID -> File(rootDirectory, AndroidApp.OUTPUT_PATH)
            PlayTarget.Kind.IOS -> File(File(rootDirectory, IosSimulatorPlayer.BUILD_PATH), IosSimulatorPlayer.PRODUCTS_PATH)
        }
        return withContext(ioDispatcher) { !output.exists() }
    }

    private fun moduleDirectoryOf(path: String) = File(rootDirectory, path.removePrefix(":").replace(':', File.separatorChar))
}
