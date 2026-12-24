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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.asNewWith
import com.pandulapeter.kubrikoCreator.actors.withBlocksReplaced
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockCalls
import com.pandulapeter.kubrikoCreator.actors.withEventInserted
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What was written on a type's page, added in one undo step: Blocks at a place of an Event, and whole Events after the others,
 * such as the custom Block those Blocks call. A custom Block or a routine whose name is taken gets a free one, which what is
 * added with it names it by. It has no description, since an agent writes in the type's file.
 */
@OptIn(EditorMutation::class)
public object InsertWritten : WriteCommand<InsertWritten.Input> {
    override val name: String = "insert_written"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? =
        CommandTarget.BlockType(input.actorType, eventIndex = input.eventIndex ?: context.blockTypes?.get(input.actorType)?.events?.size, blockIndex = input.index.takeIf { input.eventIndex != null })

    override fun validate(context: CommandContext, input: Input): Rejection? = validatePlace(context, input)
        ?: Rejection(CommandProblem.PROJECT_TAKES_CUSTOM_BLOCKS).takeIf { input.actorType == ProjectCustomBlocks.TYPE_NAME && input.events.any { !it.type.isCustomBlock } }
        ?: input.events.firstOrNull { it.kotlinBody }?.let { Rejection(CommandProblem.KOTLIN_BODY_NOT_COPIED, it.name.orEmpty()) }
        ?: validateWritten(context, input)

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = validatePlace(context, input)

    private fun validatePlace(context: CommandContext, input: Input): Rejection? = when {
        input.blocks.isEmpty() && input.events.isEmpty() -> Rejection(CommandProblem.BLOCKS_NOTHING_TO_REPLACE)
        input.blocks.isEmpty() -> context.validateType(input.actorType, allowsProject = true)
        else -> ReplaceBlocks.validateRestoring(context, ReplaceBlocks.Input(input.actorType, input.eventIndex ?: NO_EVENT, input.index, blocks = input.blocks))
    }

    private fun validateWritten(context: CommandContext, input: Input): Rejection? {
        val type = context.requireType(input.actorType)
        val written = context.withFreeNames(input)
        val changed = type.withWritten(written)
        val scope = context.scopeOf(changed, context.model.withType(changed))
        val takenNames = context.familyCustomBlockNames(type.name)
        return written.events.withIndex().firstNotNullOfOrNull { (index, event) ->
            val before = written.events.take(index)
            validateEvent(event, scope, takenNames + before.mapNotNull { it.name })
                ?: context.validateLocalValuesIn(type, event)
                ?: validateOneRoutinePerState(event, type.events + before, type.name)
                ?: if (event.type.isCustomBlock) validateCustomBlockDetails(event) else null
        }
            ?: written.eventIndex?.takeIf { written.blocks.isNotEmpty() }?.let { validateBlocks(changed.events[it], written.index until written.index + written.blocks.size, scope) }
            ?: validateWatchingKept(type, changed, scope)
            ?: (changed as? ActorTypeDefinition)?.let { context.validateFamilyWith(listOf(it), it.name) }
    }

    override fun followed(input: Input, type: FollowedType): Input? {
        val named = input.copy(actorType = type.now.name)
        val eventIndex = input.eventIndex ?: return named
        return type.blockGap(eventIndex, input.index)?.let { named.copy(eventIndex = it.eventIndex, index = it.blockIndex) }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        context.requireBlockTypes.put(context.requireType(input.actorType).withWritten(context.withFreeNames(input)))
    }

    private fun BlockTypeDefinition.withWritten(input: Input): BlockTypeDefinition {
        val eventIndex = input.eventIndex
        val withBlocks = if (eventIndex == null || input.blocks.isEmpty()) this else withBlocksReplaced(eventIndex, input.index, count = 0, input.blocks)
        return input.events.fold(withBlocks) { type, event -> type.withEventInserted(type.events.size, event) }
    }

    /**
     * [input] with each of its custom Blocks named after none its type's family has, nor one written before it, which is the one
     * what is written calls when two are written with one name.
     */
    private fun CommandContext.withFreeNames(input: Input): Input {
        val taken = familyCustomBlockNames(input.actorType).toMutableList()
        val names = HashMap<String, String>()
        val takenRoutines = scopeOf(requireType(input.actorType)).routineNames.toMutableList()
        val routines = HashMap<String, String>()
        val events = input.events.map { event ->
            val routine = event.routine
            if (event.type == EventType.ROUTINE && routine != null) return@map event.copy(routine = freeRoutineName(routine, takenRoutines, routines))
            if (event.type != EventType.CUSTOM_BLOCK) return@map event
            val wanted = event.name ?: CustomBlockNaming.DEFAULT_NAME
            // One that can't be a name at all is left as it is, for the validation to say why.
            if (CustomBlockNaming.validate(wanted, emptyList()) != null) return@map event
            val free = CustomBlockNaming.freeName(wanted, taken)
            taken += free
            names.putIfAbsent(wanted, free)
            event.copy(name = free)
        }
        fun BlockDefinition.renamed() = when (this) {
            is RoutineBlock.StartRoutine -> copy(routine = routines[routine] ?: routine)
            is RoutineBlock.StopRoutine -> copy(routine = routines[routine] ?: routine)
            else -> withCustomBlockCalls { call, _ -> if (call.manager == null) call.copy(block = names[call.block] ?: call.block) else call }
        }
        return Input(input.actorType, input.eventIndex, input.index, input.blocks.map { it.renamed() }, events.map { event -> event.asNewWith(event.blocks.map { it.renamed() }) })
    }

    /**
     * [wanted], or a name none of the routines [taken] has, noted among [names].
     */
    private fun freeRoutineName(wanted: String, taken: MutableList<String>, names: HashMap<String, String>): String {
        if (RoutineNaming.validate(wanted) != null) return wanted
        val free = RoutineNaming.freeName(taken, base = wanted)
        taken += free
        names.putIfAbsent(wanted, free)
        return free
    }

    private const val NO_EVENT = -1

    /**
     * @param eventIndex The Event [blocks] go into, at [index], or null while there are only [events].
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int? = null,
        @SerialName("index") val index: Int = 0,
        @SerialName("blocks") val blocks: List<BlockDefinition> = emptyList(),
        @SerialName("events") val events: List<EventDefinition> = emptyList(),
    )
}
