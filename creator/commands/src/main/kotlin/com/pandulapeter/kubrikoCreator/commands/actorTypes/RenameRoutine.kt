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

import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.routineNames
import com.pandulapeter.kubrikoCreator.actors.withRoutineRenamed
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
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Renames a routine of a type in every routine Event, Start a routine, and Stop a routine Block naming it, and in the Kotlin
 * using its generated members, through the family that knows it by name. Not a tool: an agent edits the files.
 */
@OptIn(EditorMutation::class)
public object RenameRoutine : WriteCommand<RenameRoutine.Input> {
    override val name: String = "rename_routine"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType) ?: run {
        val routineNames = context.routineNamesOf(input.actorType)
        when {
            input.oldName !in routineNames && !context.namesARoutineEvent(input.actorType, input.oldName) ->
                SimilarNames.rejection(LookupProblem.ROUTINE_UNKNOWN, LookupProblem.ROUTINE_UNKNOWN_SIMILAR, input.oldName, routineNames, input.actorType, input.oldName)
            else -> validateRenamed(input.oldName, input.newName) ?: RoutineNaming.validate(input.newName)?.let(::Rejection) ?: if (input.newName in routineNames) Rejection(CommandProblem.ROUTINE_NAME_TAKEN, input.newName, input.actorType) else null
        }
    }

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val following = following(input.oldName, input.newName) { from, to ->
            // A name that isn't one is only ever fixed, so nothing follows it.
            if (RoutineNaming.validate(to) == null) placesInTimerSharers(input.actorType) { it.withRoutineRenamed(from, to) } else FollowedPlaces()
        }
        return context.undoneByFollowing(following) {
            context.keepingTypes {
                context.timerSharersOf(input.actorType).map(context::requireType).forEach { definition ->
                    // A type whose Kotlin alone uses the routine's generated members changes too.
                    definition.withRoutineRenamed(input.oldName, input.newName).takeIf { it != definition }?.let(context.requireBlockTypes::put)
                }
            }
        }
    }

    /**
     * @param oldName The routine's name, or what a routine Event whose name isn't one names instead ("" for none).
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("oldName") val oldName: String,
        @SerialName("newName") val newName: String,
    )
}

/**
 * Whether a routine Event of the types sharing [typeName]'s routines names [name], which isn't a routine's name ("" for
 * one naming none), so a name a file was given by hand can still be fixed.
 */
private fun CommandContext.namesARoutineEvent(typeName: String, name: String) = RoutineNaming.validate(name) != null &&
    timerSharersOf(typeName).any { sharer -> requireType(sharer).events.any { it.type == EventType.ROUTINE && it.routine.orEmpty() == name } }

/**
 * The routines [typeName] has, with those of every type sharing its Timers, which share its routines too.
 */
internal fun CommandContext.routineNamesOf(typeName: String): List<String> = timerSharersOf(typeName).flatMap { requireType(it).routineNames }.distinct()
