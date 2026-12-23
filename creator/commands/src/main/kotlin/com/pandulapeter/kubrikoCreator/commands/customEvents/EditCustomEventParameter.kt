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

import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.withCustomEventParameterRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object EditCustomEventParameter : WriteCommand<EditCustomEventParameter.Input> {
    override val name: String = "edit_custom_event_parameter"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CustomEvent(input.customEvent)

    override fun mergeKey(input: Input): Any? = if (input.isTyped && input.newParameter.name == input.parameter) input.customEvent to input.parameter else null

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomEventParameter(input.customEvent, input.parameter) ?: run {
        val parameters = context.requireCustomEvent(input.customEvent).parameters
        if (PropertyKind.of(parameters.first { it.name == input.parameter }) != PropertyKind.of(input.newParameter)) {
            Rejection(CommandProblem.PROPERTY_KIND_CHANGED)
        } else {
            context.validateCustomEventParameters(input.customEvent, parameters.map { if (it.name == input.parameter) input.newParameter else it }, previous = parameters)
        }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val event = context.requireCustomEvent(input.customEvent)
        val changed = event.copy(parameters = event.parameters.map { if (it.name == input.parameter) input.newParameter else it })
        val newName = input.newParameter.name
        if (newName == input.parameter) return context.changeCustomEvent(changed)
        val following = following(input.parameter, newName) { from, to -> FollowedPlaces(types = typesChangedBy { it.withCustomEventParameterRenamed(input.customEvent, from, to) }) }
        return context.undoneByFollowing(following) { context.changeCustomEvent(changed) { it.withCustomEventParameterRenamed(input.customEvent, input.parameter, newName) } }
    }

    /**
     * @param isTyped Whether the change is typed, which merges with what was typed into the same field before it, unlike a
     *   choice, each of which is a step; the editor says which, and the AI's edits count as typed.
     */
    @Serializable
    public data class Input(
        @SerialName("customEvent") val customEvent: String,
        @SerialName("parameter") val parameter: String,
        @SerialName("newParameter") val newParameter: PropertyDefinition,
        @Transient val isTyped: Boolean = true,
    )
}
