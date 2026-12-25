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
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.EntryPointSettings
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Says whether a desktop entry point is a tool beside the game or the game itself, where the build suggests it wrong.
 */
@OptIn(EditorMutation::class)
public object SetEntryPointRole : WriteCommand<SetEntryPointRole.Input> {
    override val name: String = "set_entry_point_role"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.File(EntryPointSettings.FILE)

    override fun validate(context: CommandContext, input: Input): Rejection? = null

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.changeSettingsFile(
        path = EntryPointSettings.FILE,
        serializer = EntryPointSettings.serializer(),
        defaults = EntryPointSettings(),
        change = { it.withTool(input.id, input.isTool) },
        inverse = { Invocation(SetEntryPointRole, input.copy(isTool = it.tools[input.id])) },
    )

    /**
     * @param id The name of the entry point.
     * @param isTool Whether it is a tool, or null for what the build suggests.
     */
    @Serializable
    public data class Input(
        @SerialName("id") val id: String,
        @SerialName("isTool") val isTool: Boolean? = null,
    )
}
