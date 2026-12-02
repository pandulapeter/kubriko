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

import com.pandulapeter.kubrikoCreator.actors.CustomEvents
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.DeletingCommand
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.deleteWithUsages
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object DeleteCustomEvent : DeletingCommand<DeleteCustomEvent.Input> {
    override val name: String = "delete_custom_event"
    override val description: String = "Deletes a custom Event, with every sendEvent Block sending it and every customEvent Event receiving it. Kotlin calling its generated " +
        "functions is left as it is and listed. " + Descriptions.DELETE_CLEANUP
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun subject(input: Input): RelationSubject = RelationSubject.CustomEvent(input.name)

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(CustomEvents.EDITOR_NAME)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomEvent(input.name)

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.deleteWithUsages(subject(input), delete = Invocation(ReplaceCustomEvents, ReplaceCustomEvents.Input(delete = listOf(input.name))))

    @Serializable
    public data class Input(
        @Description("The custom Event's name.")
        @SerialName("name") val name: String,
    )
}
