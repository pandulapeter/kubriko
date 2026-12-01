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

import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.withParameterInserted
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object AddParameter : WriteCommand<AddParameter.Input> {
    override val name: String = "add_parameter"
    override val description: String = "Adds a parameter to a custom Block of a block-built Actor type or Manager type: a value each call gives it, which its Blocks read like a Property. " +
        "Calls giving it nothing give it its initialValue, so existing calls keep working."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomBlock(input.actorType, input.customBlock) ?: run {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        target.declarers.firstNotNullOfOrNull { declarer ->
            val parameters = context.declarationOf(target).parameters
            validateParameters(parameters + input.parameter, context.scopeOf(context.requireType(declarer)))
        } ?: context.validateParameterAgainstLocals(target, input.parameter.name) ?: context.validateParameterAgainstFamily(input.actorType, input.parameter.name)
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        val index = input.index ?: context.declarationOf(target).parameters.size
        return context.changeCustomBlock(target) { type -> if (type.name in target.declarers) type.withParameterInserted(input.customBlock, index, input.parameter) else type }
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The custom Block's name.")
        @SerialName("customBlock") val customBlock: String,
        @Description("The parameter: a number, text, toggle, color, Actor type, sound, music, Scene, or key, named like a Property (but not like one of the type's), with the initialValue calls that leave it out give it.")
        @SerialName("parameter") val parameter: PropertyDefinition,
        @Description("Where it goes among the parameters, from 0. Last if left out.")
        @SerialName("index") val index: Int? = null,
    )
}
