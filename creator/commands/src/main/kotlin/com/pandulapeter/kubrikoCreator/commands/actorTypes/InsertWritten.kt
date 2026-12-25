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
import com.pandulapeter.kubrikoCreator.actors.BeatNaming
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberNaming
import com.pandulapeter.kubrikoCreator.actors.ConversationNaming
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.asNewWith
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.actors.withBlocksReplaced
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockCalls
import com.pandulapeter.kubrikoCreator.actors.withEventInserted
import com.pandulapeter.kubrikoCreator.actors.withNames
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceDefinitions
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.cast.validateTypeOfCastMember
import com.pandulapeter.kubrikoCreator.commands.conversations.takenEventNames
import com.pandulapeter.kubrikoCreator.commands.conversations.validateFitting
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What was written on a type's page, added in one undo step: Blocks at a place of an Event, whole Events after the others, such as
 * the custom Block those Blocks call, and who joins the cast to speak in them. A custom Block, a routine, a beat, a conversation, or
 * a member of the cast whose name is taken gets a free one, which what is added with it names it by. It has no description, since an
 * agent writes in the type's file.
 */
@OptIn(EditorMutation::class)
public object InsertWritten : WriteCommand<InsertWritten.Input> {
    override val name: String = "insert_written"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? =
        CommandTarget.BlockType(input.actorType, eventIndex = input.eventIndex ?: context.blockTypes?.get(input.actorType)?.events?.size, blockIndex = input.index.takeIf { input.eventIndex != null })

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = setOfNotNull(target(context, input)) + input.cast.map { CommandTarget.CastMember(it.name) }

    override fun validate(context: CommandContext, input: Input): Rejection? = validatePlace(context, input)
        ?: validateFitting(input.actorType, input.events.map { it.type })
        ?: input.events.firstOrNull { it.kotlinBody }?.let { Rejection(CommandProblem.KOTLIN_BODY_NOT_COPIED, it.name.orEmpty()) }
        ?: context.withFreeCastNames(input).let { named -> context.validateCast(named.cast) ?: validateWritten(context, named) }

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
        val model = context.model.withType(changed)
        val scope = context.scopeOf(changed, if (written.cast.isEmpty()) model else model.copy(definitions = model.definitions.with(DefinitionKinds.CAST, model.cast + written.cast)))
        return written.events.withIndex().firstNotNullOfOrNull { (index, event) ->
            val before = written.events.take(index)
            validateEvent(event, scope, context.takenEventNames(type.name, event.type) + before.filter { it.type == event.type }.mapNotNull { it.name })
                ?: context.validateLocalValuesIn(type, event)
                ?: validateOneRoutinePerState(event, type.events + before, type.name)
                ?: if (event.type.isCustomBlock) validateCustomBlockDetails(event) else null
        }
            ?: written.eventIndex?.takeIf { written.blocks.isNotEmpty() }?.let { validateBlocks(changed.events[it], written.index until written.index + written.blocks.size, scope) }
            ?: scope.whyNotTakingTimeSince(context.scopeOf(type))
            ?: validateWatchingKept(type, changed, scope)
            ?: (changed as? ActorTypeDefinition)?.let { context.validateFamilyWith(listOf(it), it.name) }
    }

    override fun followed(input: Input, type: FollowedType): Input? {
        val named = input.copy(actorType = type.now.name)
        val eventIndex = input.eventIndex ?: return named
        return type.blockGap(eventIndex, input.index)?.let { named.copy(eventIndex = it.eventIndex, index = it.blockIndex) }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        if (input.cast.isNotEmpty()) {
            val named = context.withFreeCastNames(input)
            val adding = Invocation(ReplaceDefinitions, ReplaceDefinitions.Input(put = DefinitionSets.EMPTY.with(DefinitionKinds.CAST, named.cast)))
            return CompositeCommand.apply(context, CompositeCommand.Input(listOf(adding, Invocation(InsertWritten, named.copy(cast = emptyList()))), mainIndex = 1))
        }
        return context.keepingTypes { context.requireBlockTypes.put(context.requireType(input.actorType).withWritten(context.withFreeNames(input))) }
    }

    /**
     * Why [cast] can't be added to the project's, one after another.
     */
    private fun CommandContext.validateCast(cast: List<CastMemberDefinition>): Rejection? = cast.withIndex().firstNotNullOfOrNull { (index, member) ->
        CastMemberNaming.validate(member.name, takenTypeNames() + cast.take(index).map { it.name })?.let(::Rejection) ?: validateTypeOfCastMember(member.actorType)
    }

    /**
     * [input] with each new member of the cast called as nothing it would clash with is, also where it speaks.
     */
    private fun CommandContext.withFreeCastNames(input: Input): Input {
        if (input.cast.isEmpty()) return input
        val names = FreeNames(takenTypeNames().toList(), { CastMemberNaming.validate(it, emptyList()) }, CastMemberNaming::freeName)
        val cast = input.cast.map { it.copy(name = names.of(it.name)) }
        val renaming = renaming(NamedKind.TYPE, names.given)
        return input.copy(cast = cast).withEveryBlock { it.withNames(renaming) }
    }

    private fun BlockTypeDefinition.withWritten(input: Input): BlockTypeDefinition {
        val eventIndex = input.eventIndex
        val withBlocks = if (eventIndex == null || input.blocks.isEmpty()) this else withBlocksReplaced(eventIndex, input.index, count = 0, input.blocks)
        return input.events.fold(withBlocks) { type, event -> type.withEventInserted(type.events.size, event) }
    }

    /**
     * [input] with each of its custom Blocks, routines, beats, and conversations named as nothing it would clash with is, nor one
     * written before it, which is the one what is written names when two are written with one name.
     */
    private fun CommandContext.withFreeNames(input: Input): Input {
        fun taken(type: EventType) = takenEventNames(input.actorType, type)
        val customBlocks = FreeNames(taken(EventType.CUSTOM_BLOCK), { CustomBlockNaming.validate(it, emptyList()) }, CustomBlockNaming::freeName)
        val routines = FreeNames(scopeOf(requireType(input.actorType)).routineNames, RoutineNaming::validate) { wanted, taken -> RoutineNaming.freeName(taken, base = wanted) }
        val beats = FreeNames(taken(EventType.BEAT), { BeatNaming.validate(it, emptyList()) }, BeatNaming::freeName)
        val conversations = FreeNames(taken(EventType.CONVERSATION), { ConversationNaming.validate(it, emptyList()) }, ConversationNaming::freeName)
        val events = input.events.map { event ->
            when (event.type) {
                EventType.ROUTINE -> event.copy(routine = event.routine?.let(routines::of))
                EventType.CUSTOM_BLOCK -> event.copy(name = customBlocks.of(event.name ?: CustomBlockNaming.DEFAULT_NAME))
                EventType.BEAT -> event.copy(name = beats.of(event.name ?: BeatNaming.DEFAULT_NAME))
                EventType.CONVERSATION -> event.copy(name = conversations.of(event.name ?: ConversationNaming.DEFAULT_NAME))
                else -> event
            }
        }
        fun BlockDefinition.renamed() = withNames(renaming(NamedKind.ROUTINE, routines.given)).withNames(renaming(NamedKind.BEAT, beats.given)).withNames(renaming(NamedKind.CONVERSATION, conversations.given))
            .withCustomBlockCalls { call, _ -> if (call.manager == null) call.copy(block = customBlocks.given[call.block] ?: call.block) else call }
        return input.copy(events = events).withEveryBlock { it.renamed() }
    }

    private fun Input.withEveryBlock(change: (BlockDefinition) -> BlockDefinition): Input =
        copy(blocks = blocks.map(change), events = events.map { event -> event.asNewWith(event.blocks.map(change)) })

    /**
     * Names what is written, none after another of its kind.
     */
    private class FreeNames(taken: List<String>, private val validate: (String) -> NameProblem?, private val freeName: (wanted: String, taken: List<String>) -> String) {
        private val taken = taken.toMutableList()

        /**
         * What the first written with each name is called.
         */
        val given = HashMap<String, String>()

        /**
         * [wanted], or a name like it nothing has. One that can't be a name at all is left as it is, for the validation to say why.
         */
        fun of(wanted: String): String {
            if (validate(wanted) != null) return wanted
            val free = freeName(wanted, taken)
            taken += free
            given.putIfAbsent(wanted, free)
            return free
        }
    }

    private const val NO_EVENT = -1

    /**
     * @param eventIndex The Event [blocks] go into, at [index], or null while there are only [events].
     * @param cast The members the cast gets for what is written, which names them.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int? = null,
        @SerialName("index") val index: Int = 0,
        @SerialName("blocks") val blocks: List<BlockDefinition> = emptyList(),
        @SerialName("events") val events: List<EventDefinition> = emptyList(),
        @SerialName("cast") val cast: List<CastMemberDefinition> = emptyList(),
    )
}
