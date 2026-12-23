/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.game

import com.pandulapeter.kubrikoCreator.commands.ActionCommand
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandRunPermission
import com.pandulapeter.kubrikoCreator.commands.ProjectRunner
import com.pandulapeter.kubrikoCreator.commands.project.toJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * What a command that builds and starts the game answers: whether it started, with what the console showed, or why
 * [permission] was refused once the project was built, in which case the game never ran ([ActionCommand.run]).
 *
 * @param start Starts the game with [permission].
 */
internal suspend fun startUnlessRejected(permission: CommandRunPermission, start: suspend () -> ProjectRunner.RunResult): CommandOutcome {
    val result = start()
    permission.rejection?.let { return CommandOutcome.Rejected(it) }
    return CommandOutcome.Success(
        buildJsonObject {
            put("hasStarted", result.isSuccessful)
            put("console", result.console.toJsonArray())
        },
    )
}
