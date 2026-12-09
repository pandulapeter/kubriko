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
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.routineNames
import com.pandulapeter.kubrikoCreator.actors.withRoutineRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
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

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        // A type whose Kotlin alone uses the routine's generated members changes too.
        val originals = context.timerSharersOf(input.actorType).map(context::requireType).filter { definition ->
            val renamed = definition.withRoutineRenamed(input.oldName, input.newName)
            (renamed != definition).also { if (it) context.requireBlockTypes.put(renamed) }
        }
        // Renaming back would fill in a name that was missing, so a name that wasn't one is undone by the types as they were.
        val inverse = if (RoutineNaming.validate(input.oldName) == null || originals.isEmpty()) {
            Invocation(RenameRoutine, input.copy(oldName = input.newName, newName = input.oldName))
        } else {
            Invocation(ReplaceTypes, ReplaceTypes.Input(originals))
        }
        return Applied(inverse = inverse)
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
