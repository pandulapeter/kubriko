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

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.ReadCommand
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonPrimitive

public object CheckProject : ReadCommand<NoInput> {
    override val name: String = "check_project"
    override val description: String = "Reads the files in .kubriko/ and the Scenes again and lists every mistake in them, by file and place. Use it after editing them."
    override val inputSerializer: KSerializer<NoInput> = NoInput.serializer()

    override suspend fun read(context: CommandContext, input: NoInput): CommandOutcome {
        // The agent checks right after editing, before the watcher has seen its edits.
        context.rescanFiles()
        context.reloadTypes()
        val mistakes = withContext(context.ioDispatcher) { context.projectMistakes() }
        return CommandOutcome.Success(JsonPrimitive(mistakes.joinToString("\n").ifEmpty { "No mistakes." }))
    }
}
