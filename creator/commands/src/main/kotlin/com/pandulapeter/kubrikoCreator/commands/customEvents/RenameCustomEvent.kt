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
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RenameCustomEvent : WriteCommand<RenameCustomEvent.Input> {
    override val name: String = "rename_custom_event"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CustomEvent(input.newName)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = setOf(CommandTarget.CustomEvent(input.oldName), CommandTarget.CustomEvent(input.newName))

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomEvent(input.oldName)
        ?: validateRenamed(input.oldName, input.newName)
        ?: CustomEventNaming.validate(input.newName, context.requireBlockTypes.takenNames.filter { it != input.oldName })?.let(::Rejection)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.undoneByFollowing(following(input.oldName, input.newName) { from, to -> FollowedPlaces(types = typesChangedBy { it.withCustomEventRenamed(from, to) }) }) {
            context.changeCustomEvent(
                customEvent = context.requireCustomEvent(input.oldName).copy(name = input.newName),
                replacedName = input.oldName,
            ) { it.withCustomEventRenamed(input.oldName, input.newName) }
        }

    @Serializable
    public data class Input(
        @SerialName("oldName") val oldName: String,
        @SerialName("newName") val newName: String,
    )
}
