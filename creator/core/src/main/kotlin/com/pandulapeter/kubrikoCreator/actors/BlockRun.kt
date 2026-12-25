/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * Whole sections of an Event's Blocks, one after another, which a custom Block can hold instead.
 *
 * @param captured The Event's own values (local values, and parameters) the Blocks use, which the custom Block takes as parameters.
 * @param moved The Event's local values only these Blocks use, which become the custom Block's.
 * @param otherActorType The Actor type of the other Actor the Blocks reach, which the custom Block has to be given, or null if they
 *   reach none or it may be any Actor.
 * @param event The Event with only these Blocks.
 */
public class BlockRun private constructor(
    public val indexes: IntRange,
    public val blocks: List<BlockDefinition>,
    public val captured: List<PropertyDefinition>,
    public val moved: List<PropertyDefinition>,
    public val otherActorType: String?,
    private val event: EventDefinition,
) {
    /**
     * Whether the Blocks use a value called [name] that isn't one of the Event's own: a Property of the type, or whatever Kotlin names so.
     */
    internal fun usesOfType(name: String): Boolean = (captured + moved).none { it.name == name } && event.usesOwnValue(name)

    /**
     * Why Blocks can't be a [BlockRun].
     */
    public sealed interface Problem {

        /**
         * They start or end in the middle of a section.
         */
        public data object PartOfSection : Problem

        /**
         * They change the Event's own value [name], which it uses outside them too, so a custom Block's copy wouldn't do.
         */
        public data class ChangesValue(val name: String) : Problem

        /**
         * They change the Event's own value [name] in a section that repeats them, from one repetition to the next, which a custom
         * Block's own, new at every call, wouldn't do.
         */
        public data class KeepsValue(val name: String) : Problem

        /**
         * They use the Event's own value [name], of a kind no parameter can be.
         */
        public data class UsesValue(val name: String) : Problem

        /**
         * Their Kotlin returns from the Event, which it couldn't from a custom Block.
         */
        public data object Returns : Problem

        /**
         * They run what the Event's parent does in it, which a custom Block has none of.
         */
        public data object RunsParentEvent : Problem

        /**
         * They are rules of a Decide the state Event, which decide differently from anywhere else.
         */
        public data object Decides : Problem

        /**
         * Their Kotlin names [name], which only the function of the Event has.
         */
        public data class NamesEventValue(val name: String) : Problem

        /**
         * One of their conditions is checked only now and then, as only one of an every frame Event can be.
         */
        public data object ChecksNowAndThen : Problem
    }

    public companion object {

        /**
         * The run of [event]'s Blocks at [indexes], if they can be one, in the [scope] of its type.
         */
        public fun of(event: EventDefinition, indexes: IntRange, scope: BlockScope): Outcome {
            val blocks = event.blocks.slice(indexes)
            val (nesting, open) = BlockNesting.of(blocks)
            if (blocks.isEmpty() || nesting.any { it.role == BlockNesting.Role.STRAY } || (open > 0 && indexes.last != event.blocks.lastIndex)) return Outcome.Refused(Problem.PartOfSection)
            if (blocks.any { it.returnsInKotlin }) return Outcome.Refused(Problem.Returns)
            if (BlockDefinition.RunParentEvent in blocks) return Outcome.Refused(Problem.RunsParentEvent)
            if (event.type == EventType.DECIDE_STATE && blocks.any { it is BlockDefinition.SwitchState }) return Outcome.Refused(Problem.Decides)
            val scopes = scope.forEvent(event).scopesOf(event.blocks)
            val around = scopes[indexes.first]
            val inside = event.copy(blocks = blocks)
            val otherActorType = around.otherActor?.actorType?.takeIf { it in scope.actorTypeNames && inside.reachesItsOther(scope.actorTypeNames, around) }
            namedEventValueIn(blocks, hasOther = otherActorType != null)?.let { return Outcome.Refused(Problem.NamesEventValue(it)) }
            if (indexes.any { index -> (event.blocks[index] as? BlockDefinition.If)?.let(scopes[index]::checkCadenceOf) != null }) return Outcome.Refused(Problem.ChecksNowAndThen)
            val outside = event.copy(blocks = event.blocks.filterIndexed { index, _ -> index !in indexes })
            val isRepeated = isRepeatedAround(event.blocks, indexes.first)
            val captured = mutableListOf<PropertyDefinition>()
            val moved = mutableListOf<PropertyDefinition>()
            scope.ownValuesOf(event).filter { value -> inside.usesOwnValue(value.name) }.forEach { value ->
                val isUsedOutside = outside.usesOwnValue(value.name)
                val isOnlyHere = !isRepeated && !isUsedOutside
                when {
                    isOnlyHere && value in event.locals -> moved += value
                    !isOnlyHere && inside.changesOwnValue(value.name) -> return Outcome.Refused(if (isUsedOutside) Problem.ChangesValue(value.name) else Problem.KeepsValue(value.name))
                    PropertyKind.of(value) !in BlockArgument.PARAMETER_KINDS -> return Outcome.Refused(Problem.UsesValue(value.name))
                    else -> captured += value
                }
            }
            return Outcome.Found(BlockRun(indexes, blocks, captured, moved, otherActorType, inside))
        }
    }

    public sealed interface Outcome {
        public data class Found(val run: BlockRun) : Outcome

        public data class Refused(val problem: Problem) : Outcome
    }
}

/**
 * What the functions of some Events have in scope and no custom Block's does.
 */
internal val EVENT_FUNCTION_VALUES: Set<String> =
    setOf("deltaTimeInMilliseconds", "kubriko", "isTouchingLeftEdge", "isTouchingRightEdge", "isTouchingTopEdge", "isTouchingBottomEdge", OtherActor.NAME)

/**
 * The first of [EVENT_FUNCTION_VALUES] the Kotlin among [blocks] names, but for the other Actor in a With Actors section of theirs, or
 * anywhere if they are given one ([hasOther]).
 */
private fun namedEventValueIn(blocks: List<BlockDefinition>, hasOther: Boolean): String? {
    val isAmongActors = amongActorsOf(blocks)
    return blocks.withIndex().firstNotNullOfOrNull { (index, block) ->
        (block as? BlockDefinition.Kotlin)?.let { kotlin ->
            KotlinIdentifiers.find(kotlin.code).firstOrNull { it.receiver == null && it.name in EVENT_FUNCTION_VALUES && !(it.name == OtherActor.NAME && (hasOther || isAmongActors[index])) }?.name
        }
    }
}

/**
 * Whether [this] is Kotlin that returns from the function it is in, rather than only from a lambda.
 */
internal val BlockDefinition.returnsInKotlin: Boolean
    get() = this is BlockDefinition.Kotlin && KotlinIdentifiers.find(code).any { it.name == "return" && code.getOrNull(it.range.last + 1) != '@' }

/**
 * The values [event]'s Blocks have beside those of the type [this] scope is about: its local values, and the parameters of the
 * custom Block or the custom Event.
 */
public fun BlockScope.ownValuesOf(event: EventDefinition): List<PropertyDefinition> = forEvent(event).properties.dropLast(properties.size)

/**
 * Whether a section around the Block at [index] of [blocks] runs its Blocks several times each time the Event does.
 */
internal fun isRepeatedAround(blocks: List<BlockDefinition>, index: Int): Boolean =
    (0 until index).any { opening -> blocks[opening].isRepeating && index <= (BlockNesting.endOf(blocks, opening) ?: blocks.lastIndex) }

/**
 * Whether a Block of [this] Event uses its own value [name] (a parameter or a local value), or Kotlin, which may, names it.
 */
internal fun EventDefinition.usesOwnValue(name: String): Boolean = changesOwnValue(name) || isOwnValueCheckedOrNamedInKotlin(this, name) || blocks.any { block ->
    (listOfNotNull(block.propertyReference) + block.checkedCondition?.propertyReferences.orEmpty() + block.valuePropertyReferences).any { it.manager == null && it.name == name } ||
        (block is TemplateBlock && PropertyPlaceholders.find(block.template).any { it.manager == null && it.name == name })
}
