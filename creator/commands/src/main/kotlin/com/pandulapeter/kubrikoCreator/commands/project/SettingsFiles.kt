/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.foundation.JsonFileStore
import com.pandulapeter.kubrikoCreator.project.ProjectRoot
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import java.io.File

/**
 * Applies [change] to the settings the project keeps in the file at [path], which is left out of a project keeping the
 * [defaults], so that undoing its first change leaves no file behind. [inverse] is what undoes it, given the settings before.
 */
internal suspend fun <T : Any> CommandContext.changeSettingsFile(
    path: String,
    serializer: KSerializer<T>,
    defaults: T,
    change: (T) -> T,
    inverse: (T) -> Invocation<*>,
): Applied = withContext(ioDispatcher) {
    ProjectRoot.requirePresent(project.rootDirectory)
    val file = File(project.rootDirectory, path)
    var previous = defaults
    var changed = defaults
    val isWritten = JsonFileStore(file, serializer).update { current ->
        previous = current ?: defaults
        change(previous).also { changed = it }
    }
    if (!isWritten) return@withContext Applied.failed(Rejection(CommandProblem.SETTINGS_FILE_UNREADABLE, path))
    if (changed == defaults) file.delete()
    scenes.ownWrites.record(file)
    if (changed == previous) Applied(inverse = null, isUnchanged = true) else Applied(inverse = inverse(previous))
}
