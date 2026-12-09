/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.customEvents

import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.withCustomEventRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RenameCustomEvent : WriteCommand<RenameCustomEvent.Input> {
    override val name: String = "rename_custom_event"
    override val description: String = "Renames a custom Event, with every sendEvent Block sending it, every customEvent Event receiving it, and the Kotlin Blocks calling its " +
        "generated functions (on<Name>Received, send<Name>, queue<Name>); hand-written Kotlin files are left as they are."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CustomEvent(input.newName)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomEvent(input.oldName)
        ?: validateRenamed(input.oldName, input.newName, isCaseOnlyRefused = true)
        ?: CustomEventNaming.validate(input.newName, context.requireBlockTypes.takenNames.filter { it != input.oldName })?.let(::Rejection)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.changeCustomEvent(
        customEvent = context.requireCustomEvent(input.oldName).copy(name = input.newName),
        replacedName = input.oldName,
    ) { it.withCustomEventRenamed(input.oldName, input.newName) }

    @Serializable
    public data class Input(
        @Description("The custom Event's current name.")
        @SerialName("oldName") val oldName: String,
        @Description("Its new name: an uppercase letter, then letters and digits.")
        @SerialName("newName") val newName: String,
    )
}
