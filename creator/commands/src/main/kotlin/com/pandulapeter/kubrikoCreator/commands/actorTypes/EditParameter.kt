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

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.withArgumentsRenamed
import com.pandulapeter.kubrikoCreator.actors.withParameterRenamed
import com.pandulapeter.kubrikoCreator.actors.withParameterReplaced
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.withChangesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object EditParameter : WriteCommand<EditParameter.Input> {
    override val name: String = "edit_parameter"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun mergeKey(input: Input): Any? = if (input.isTyped && input.newParameter.name == input.parameter) Triple(input.actorType, input.customBlock, input.parameter) else null

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateParameter(input.actorType, input.customBlock, input.parameter) ?: run {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        val parameters = context.declarationOf(target).parameters
        val previous = parameters.first { it.name == input.parameter }
        if (PropertyKind.of(previous) != PropertyKind.of(input.newParameter)) {
            Rejection(CommandProblem.PROPERTY_KIND_CHANGED)
        } else {
            target.declarers.firstNotNullOfOrNull { declarer ->
                validateParameters(parameters.map { if (it.name == input.parameter) input.newParameter else it }, context.scopeOf(context.requireType(declarer)), previous = parameters)
            } ?: (context.validateParameterAgainstLocals(target, input.newParameter.name) ?: context.validateParameterAgainstFamily(input.actorType, input.newParameter.name))
                .takeIf { input.newParameter.name != input.parameter }
        }
    }

    /**
     * What was changed in the parameter shown goes onto it as it is now, unless that is one of another kind.
     */
    override fun followed(input: Input, type: FollowedType): Input? {
        val shown = type.shownParameter(input.customBlock, input.parameter)
        val now = type.nowParameter(input.customBlock, input.parameter)
        val value = if (shown == null || now == null) input.newParameter else withChangesOf(PropertyDefinition.serializer(), shown, input.newParameter, now, type.isChangedByOthers) ?: return null
        return input.copy(actorType = type.now.name, newParameter = value)
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        val newName = input.newParameter.name
        val change = suspend {
            context.changeCustomBlock(target) { type ->
                var changed = type
                if (type.name in target.declarers) {
                    changed = changed.withParameterReplaced(input.customBlock, input.parameter, input.newParameter.withName(input.parameter))
                    if (newName != input.parameter) changed = changed.withParameterRenamed(input.customBlock, input.parameter, newName)
                }
                if (type.name in target.callerTypes && newName != input.parameter) changed = changed.withArgumentsRenamed(target.callers, input.parameter, newName)
                changed
            }
        }
        if (newName == input.parameter) return change()
        return context.undoneByFollowing(following(input.parameter, newName) { from, to -> placesGivingArgument(target.owner, target.name, from, to) }, change)
    }

    /**
     * The types giving the custom Block [customBlock] of [owner] an argument called [from], as they are once they call it
     * [to], as the parameter is called now.
     */
    private fun CommandContext.placesGivingArgument(owner: String, customBlock: String, from: String, to: String): FollowedPlaces {
        if (owner != ProjectCustomBlocks.TYPE_NAME && requireBlockTypes[owner] == null) return FollowedPlaces()
        val target = customBlockTarget(owner, customBlock)
        return FollowedPlaces(types = typesChangedBy { type -> if (type.name in target.callerTypes) type.withArgumentsRenamed(target.callers, from, to) else type })
    }

    /**
     * @param isTyped Whether the change is typed, which merges with what was typed into the same field before it, unlike a
     *   choice, each of which is a step; the editor says which, and the AI's edits count as typed.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("customBlock") val customBlock: String,
        @SerialName("parameter") val parameter: String,
        @SerialName("newParameter") val newParameter: PropertyDefinition,
        @Transient val isTyped: Boolean = true,
    )
}

/**
 * Why the custom Block [customBlock] of [typeName] has no parameter called [parameter] to change.
 */
internal fun CommandContext.validateParameter(typeName: String, customBlock: String, parameter: String): Rejection? = validateCustomBlock(typeName, customBlock) ?: run {
    val names = declarationOf(customBlockTarget(typeName, customBlock)).parameters.map { it.name }
    if (parameter in names) null else SimilarNames.rejection(LookupProblem.PARAMETER_UNKNOWN, LookupProblem.PARAMETER_UNKNOWN_SIMILAR, parameter, names, customBlock, parameter)
}
