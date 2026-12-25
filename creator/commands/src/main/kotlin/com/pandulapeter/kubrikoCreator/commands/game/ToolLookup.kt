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

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * What a command about one of the project's own tools found for the name its input gave.
 */
internal sealed interface ToolLookup {
    data class Found(val name: String) : ToolLookup

    data class Missing(val outcome: CommandOutcome.Rejected) : ToolLookup

    companion object {
        /**
         * The tool called [name] if it runs, whatever the project says about it by now, or else what [of] finds.
         */
        suspend fun ofRunning(context: CommandContext, name: String): ToolLookup =
            context.runner.runningTools().firstOrNull { it == name.removePrefix(":") }?.let(::Found) ?: of(context, name)

        /**
         * The tool called [name], which may be a Gradle path with the colon it starts with, or why there is none, naming those there are.
         */
        suspend fun of(context: CommandContext, name: String): ToolLookup {
            val tools = context.runner.tools()
            val found = tools?.firstOrNull { it == name.removePrefix(":") }
            return when {
                found != null -> Found(found)
                tools == null -> Missing(CommandOutcome.Rejected(Rejection(CommandProblem.TOOLS_UNKNOWN)))
                tools.isEmpty() -> Missing(CommandOutcome.Rejected(Rejection(CommandProblem.NO_TOOLS)))
                else -> Missing(CommandOutcome.Rejected(Rejection(CommandProblem.TOOL_MISSING, name, tools.joinToString())))
            }
        }
    }
}
