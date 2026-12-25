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
 * Chooses which entry point of a kind everyone working on the project plays, unless they chose another on their computer.
 */
@OptIn(EditorMutation::class)
public object SetDefaultEntryPoint : WriteCommand<SetDefaultEntryPoint.Input> {
    override val name: String = "set_default_entry_point"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.File(EntryPointSettings.FILE)

    override fun validate(context: CommandContext, input: Input): Rejection? = null

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.changeSettingsFile(
        path = EntryPointSettings.FILE,
        serializer = EntryPointSettings.serializer(),
        defaults = EntryPointSettings(),
        change = { it.withDefault(input.kind, input.id) },
        inverse = { Invocation(SetDefaultEntryPoint, input.copy(id = it.defaultOf(input.kind))) },
    )

    /**
     * @param kind The kind of entry point it is about, as their names start.
     * @param id The name of the one to play, or null for the first one of the game's.
     */
    @Serializable
    public data class Input(
        @SerialName("kind") val kind: String,
        @SerialName("id") val id: String? = null,
    )
}
