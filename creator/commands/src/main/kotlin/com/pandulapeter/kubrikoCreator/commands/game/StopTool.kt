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
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.project.toJsonArray
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

public object StopTool : ActionCommand<StopTool.Input> {
    override val name: String = "stop_tool"
    override val description: String = "Stops a tool run_tool started, and returns whether it was running."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    @Serializable
    public data class Input(
        @Description("The tool's name, such as tools:editor.")
        val tool: String,
    )

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Project

    override suspend fun run(context: CommandContext, input: Input): CommandOutcome = when (val lookup = ToolLookup.ofRunning(context, input.tool)) {
        is ToolLookup.Found -> {
            val result = context.runner.stopTool(lookup.name)
            CommandOutcome.Success(
                buildJsonObject {
                    put("wasRunning", result.isSuccessful)
                    put("console", result.console.toJsonArray())
                },
            )
        }
        is ToolLookup.Missing -> lookup.outcome
    }
}
