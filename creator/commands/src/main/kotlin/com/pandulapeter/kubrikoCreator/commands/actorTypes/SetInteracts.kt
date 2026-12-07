/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.GamepadButtonChoice
import com.pandulapeter.kubrikoCreator.actors.Interactor
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Makes an Actor type the one that interacts, or no longer, and sets the key and the gamepad button it interacts by: what
 * the input leaves out stays as it is, and [Input.removesButton] takes the button away.
 */
@OptIn(EditorMutation::class)
public object SetInteracts : WriteCommand<SetInteracts.Input> {
    override val name: String = "set_interacts"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType)
        ?: context.requireActorType(input.actorType).let { definition ->
            val interacts = changed(definition, input)
            if (interacts == null && (input.key != null || input.button != null || input.removesButton)) return Rejection(CommandProblem.INTERACTOR_SETTING_WITHOUT_INTERACTING, input.actorType)
            validateInteractor(definition.copy(interacts = interacts), context.requireBlockTypes.actorTypes.value)
                ?: context.validateInteractorUnused(input.actorType).takeIf { interacts == null }
        }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireActorType(input.actorType)
        context.requireBlockTypes.put(definition.copy(interacts = changed(definition, input)))
        val previous = definition.interacts
        val inverse = if (previous == null) {
            Input(input.actorType, interacts = false)
        } else {
            Input(input.actorType, interacts = true, key = previous.key, button = previous.button, removesButton = previous.button == null)
        }
        return Applied(inverse = Invocation(SetInteracts, inverse))
    }

    private fun changed(definition: ActorTypeDefinition, input: Input): Interactor? = when (input.interacts ?: (definition.interacts != null)) {
        true -> Interactor(
            key = input.key ?: definition.interacts?.key ?: Interactor.DEFAULT_KEY,
            button = if (input.removesButton) null else input.button ?: definition.interacts?.button,
        )
        false -> null
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("interacts") val interacts: Boolean? = null,
        @SerialName("key") val key: KeyChoice? = null,
        @SerialName("button") val button: GamepadButtonChoice? = null,
        @SerialName("removesButton") val removesButton: Boolean = false,
    )
}
