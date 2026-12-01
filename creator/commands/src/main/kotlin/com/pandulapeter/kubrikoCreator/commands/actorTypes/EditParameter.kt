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
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.withArgumentsRenamed
import com.pandulapeter.kubrikoCreator.actors.withParameterRenamed
import com.pandulapeter.kubrikoCreator.actors.withParameterReplaced
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object EditParameter : WriteCommand<EditParameter.Input> {
    override val name: String = "edit_parameter"
    override val description: String = "Renames a parameter of a custom Block of a block-built Actor type or Manager type, or changes its initialValue. Renaming also updates the " +
        "custom Block's Blocks and Kotlin reading it and every call giving it a value. Its kind can't change: remove it and add a new one instead."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun mergeKey(input: Input): String = "$name:${input.actorType}:${input.customBlock}:${input.newParameter.name}"

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateParameter(input.actorType, input.customBlock, input.parameter) ?: run {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        val parameters = context.declarationOf(target).parameters
        val previous = parameters.first { it.name == input.parameter }
        if (PropertyKind.of(previous) != PropertyKind.of(input.newParameter)) {
            Rejection(CommandProblem.PROPERTY_KIND_CHANGED)
        } else {
            target.declarers.firstNotNullOfOrNull { declarer ->
                validateParameters(parameters.map { if (it.name == input.parameter) input.newParameter else it }, context.scopeOf(context.requireType(declarer)))
            } ?: (context.validateParameterAgainstLocals(target, input.newParameter.name) ?: context.validateParameterAgainstFamily(input.actorType, input.newParameter.name))
                .takeIf { input.newParameter.name != input.parameter }
        }
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        val newName = input.newParameter.name
        return context.changeCustomBlock(target) { type ->
            var changed = type
            if (type.name in target.declarers) {
                changed = changed.withParameterReplaced(input.customBlock, input.parameter, input.newParameter.withName(input.parameter))
                if (newName != input.parameter) changed = changed.withParameterRenamed(input.customBlock, input.parameter, newName)
            }
            if (type.name in target.callerTypes && newName != input.parameter) changed = changed.withArgumentsRenamed(target.callers, input.parameter, newName)
            changed
        }
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The custom Block's name.")
        @SerialName("customBlock") val customBlock: String,
        @Description("The parameter's current name.")
        @SerialName("parameter") val parameter: String,
        @Description("The parameter as it becomes, of the same kind: its new name and initialValue.")
        @SerialName("newParameter") val newParameter: PropertyDefinition,
    )
}

/**
 * Why the custom Block [customBlock] of [typeName] has no parameter called [parameter] to change.
 */
internal fun CommandContext.validateParameter(typeName: String, customBlock: String, parameter: String): Rejection? = validateCustomBlock(typeName, customBlock) ?: run {
    val names = declarationOf(customBlockTarget(typeName, customBlock)).parameters.map { it.name }
    if (parameter in names) null else SimilarNames.rejection(LookupProblem.PARAMETER_UNKNOWN, LookupProblem.PARAMETER_UNKNOWN_SIMILAR, parameter, names, customBlock, parameter)
}
