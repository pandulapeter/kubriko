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
import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandRunPermission
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

public object RunTool : ActionCommand<RunTool.Input> {
    override val name: String = "run_tool"
    override val description: String = "Builds one of the project's own tools (a level editor), a desktop module beside the game's, and runs it in a window of its own. " +
        "Returns whether it started, with what the console showed."
    override val inputSerializer: KSerializer<Input> = Input.serializer()
    override val runsProjectCode: Boolean = true

    @Serializable
    public data class Input(
        @Description("The tool's name, such as tools:editor.")
        val tool: String,
    )

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Project

    override suspend fun run(context: CommandContext, input: Input): CommandOutcome = run(context, input, origin = null, CommandRunPermission.given())

    override suspend fun run(context: CommandContext, input: Input, origin: AiStepOrigin?, permission: CommandRunPermission): CommandOutcome =
        when (val lookup = ToolLookup.of(context, input.tool)) {
            is ToolLookup.Found -> startUnlessRejected(permission) { context.runner.runTool(lookup.name, permission) }
            is ToolLookup.Missing -> lookup.outcome
        }
}
