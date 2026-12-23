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
 * The rules of an Actor type as the editor lists them: its own Decide the state Events' Switch to Blocks, and the Run the
 * parent's Event Blocks standing for its parent's rules, by group in the order its Actors read them
 * ([ActorTypeFamily.ruleGroupsOf]). A rule moves with the sections around it that hold no other rule, which are its
 * conditions, so moving it keeps what it checks: it stays in the sections it doesn't move with, which for a rule outside
 * every section lets it go into any of the type's Decide the state Events of its group, never another group's, which a
 * child's Events of the group replace its parent's by.
 */
public object RuleList {

    /**
     * The groups of rules of [definition], read through [family] when it has one.
     */
    public fun of(definition: ActorTypeDefinition, family: ActorTypeFamily?): List<RuleGroup> {
        val parent = family?.parentOf(definition.name)
        val groups = family?.ruleGroupsOf(definition.name) ?: definition.events.filter { it.type == EventType.DECIDE_STATE }.map { it.trigger.group }.distinct()
        return groups.map { group ->
            val events = definition.events.indices.filter { definition.events[it].type == EventType.DECIDE_STATE && definition.events[it].trigger.group == group }
            RuleGroup(
                group = group,
                rules = events.flatMap { rulesOf(definition.events[it].blocks, it, hasParent = parent != null) },
                inheritedFrom = parent.takeIf { events.isEmpty() },
            )
        }
    }

    /**
     * [definition] with the rule whose Block is at [blockIndex] of its Event at [eventIndex] moved before, or ([isAfter])
     * after, the rule whose Block is at [targetBlockIndex] of the Event at [targetEventIndex], or why it can't be. It stays
     * in the sections it shares with the rules it trades places with, so it goes before or after what holds the target at
     * that level: the target's own Blocks, or a section holding it with other rules, which the target has to start
     * (before) or end (after). Without a target, a rule outside every section goes to the end of that Event.
     */
    public fun moved(
        definition: ActorTypeDefinition,
        family: ActorTypeFamily?,
        eventIndex: Int,
        blockIndex: Int,
        targetEventIndex: Int,
        targetBlockIndex: Int?,
        isAfter: Boolean = false,
    ): Move = moved(definition, of(definition, family).flatMap(RuleGroup::rules), eventIndex, blockIndex, targetEventIndex, targetBlockIndex, isAfter)

    /**
     * [moved] for a caller that already has the [rules] of [definition] ([of], every group's in order).
     */
    public fun moved(
        definition: ActorTypeDefinition,
        rules: List<ListedRule>,
        eventIndex: Int,
        blockIndex: Int,
        targetEventIndex: Int,
        targetBlockIndex: Int?,
        isAfter: Boolean = false,
    ): Move {
        val rule = rules.firstOrNull { it.eventIndex == eventIndex && it.blockIndex == blockIndex } ?: return Move.Refused(MoveProblem.NOT_A_RULE)
        if (definition.events.getOrNull(targetEventIndex)?.type != EventType.DECIDE_STATE) return Move.Refused(MoveProblem.TARGET_NOT_DECIDING)
        if (definition.events[targetEventIndex].trigger.group != definition.events[eventIndex].trigger.group) return Move.Refused(MoveProblem.OTHER_GROUP)
        val targetBlocks = definition.events[targetEventIndex].blocks
        val insertAt = if (targetBlockIndex != null) {
            val target = rules.firstOrNull { it.eventIndex == targetEventIndex && it.blockIndex == targetBlockIndex } ?: return Move.Refused(MoveProblem.TARGET_NOT_A_RULE)
            when (val place = placeBeside(rule, target, rules, targetBlocks, isAfter)) {
                is Place.At -> place.index
                is Place.Refused -> return Move.Refused(place.problem)
            }
        } else {
            if (rule.outside.isNotEmpty()) return Move.Refused(MoveProblem.OTHER_SECTIONS)
            if (BlockNesting.of(targetBlocks).second > 0) return Move.Refused(MoveProblem.UNENDED_NOT_LAST)
            targetBlocks.size
        }
        if (rule.isUnended && (targetEventIndex == eventIndex || insertAt != targetBlocks.size)) return Move.Refused(MoveProblem.UNENDED_NOT_LAST)
        if (targetEventIndex == eventIndex && insertAt in rule.blocks.first..rule.blocks.last + 1) return Move.Refused(MoveProblem.ALREADY_THERE)
        val count = rule.blocks.count()
        if (targetEventIndex != eventIndex) {
            return Move.Moved(definition.withBlocksMovedToEvent(eventIndex, rule.blocks, targetEventIndex, insertAt) as ActorTypeDefinition, insertAt until insertAt + count)
        }
        val at = if (insertAt > rule.blocks.first) insertAt - count else insertAt
        val moved = definition.withEvent(eventIndex) { event ->
            event.withBlocks(event.blocks.withMoved(rule.blocks, at)) { it.withMoved(rule.blocks, at) }
        }
        return Move.Moved(moved as ActorTypeDefinition, at until at + count)
    }

    private fun <T> List<T>.withMoved(range: IntRange, at: Int): List<T> {
        val rest = filterIndexed { index, _ -> index !in range }
        return rest.subList(0, at) + slice(range) + rest.subList(at, rest.size)
    }

    /**
     * Where [rule] goes before, or ([isAfter]) after, [target], among [rules], in the Event whose Blocks are [targetBlocks].
     */
    private fun placeBeside(rule: ListedRule, target: ListedRule, rules: List<ListedRule>, targetBlocks: List<BlockDefinition>, isAfter: Boolean): Place {
        val level = rule.outside.size
        if (target == rule) return Place.Refused(MoveProblem.ALREADY_THERE)
        if (target.sections.take(level) != rule.outside || (target.eventIndex != rule.eventIndex && level > 0)) return Place.Refused(MoveProblem.OTHER_SECTIONS)
        val holder = if (target.sections.size > level) {
            val opener = target.sections[level].index
            val end = sectionsOf(targetBlocks).second[opener]
            HeldBy(opener..(end ?: targetBlocks.lastIndex), isUnended = end == null)
        } else {
            HeldBy(target.blocks, target.isUnended)
        }
        val others = rules.filter { it != rule && it.eventIndex == target.eventIndex && it.blockIndex in holder.blocks }
        return when {
            isAfter && others.last() != target -> Place.Refused(MoveProblem.OTHER_SECTIONS)
            !isAfter && others.first() != target -> Place.Refused(MoveProblem.OTHER_SECTIONS)
            isAfter && holder.isUnended -> Place.Refused(MoveProblem.UNENDED_NOT_LAST)
            else -> Place.At(if (isAfter) holder.blocks.last + 1 else holder.blocks.first)
        }
    }

    private class HeldBy(val blocks: IntRange, val isUnended: Boolean)

    private sealed interface Place {
        class At(val index: Int) : Place

        class Refused(val problem: MoveProblem) : Place
    }

    private fun rulesOf(blocks: List<BlockDefinition>, eventIndex: Int, hasParent: Boolean): List<ListedRule> {
        val (sections, ends) = sectionsOf(blocks)
        val ruleIndexes = blocks.indices.filter { blocks[it] is BlockDefinition.SwitchState || (hasParent && blocks[it] == BlockDefinition.RunParentEvent) }
        return ruleIndexes.map { index ->
            val around = sections[index]
            var first = index
            var last = index
            var outside = around.size
            var isUnended = false
            for (depth in around.indices.reversed()) {
                val opener = around[depth].index
                val end = ends[opener]
                val sectionEnd = end ?: blocks.lastIndex
                if (ruleIndexes.countIn(opener..sectionEnd) > 1) break
                first = opener
                last = sectionEnd
                outside = depth
                isUnended = end == null
            }
            ListedRule(eventIndex, index, first..last, around, around.take(outside), isUnended, blocks[index] == BlockDefinition.RunParentEvent)
        }
    }

    /**
     * How many of these indexes, in increasing order, are in [range].
     */
    private fun List<Int>.countIn(range: IntRange) = insertionPointOf(range.last + 1) - insertionPointOf(range.first)

    private fun List<Int>.insertionPointOf(index: Int) = binarySearch(index).let { if (it < 0) -it - 1 else it }

    /**
     * The sections each of [blocks] is in, outermost first, and the index of each section's end Block by its opener's.
     */
    private fun sectionsOf(blocks: List<BlockDefinition>): Pair<List<List<RuleSection>>, Map<Int, Int>> {
        val nesting = BlockNesting.of(blocks).first
        val open = ArrayList<RuleSection>()
        val ends = HashMap<Int, Int>()
        val sections = blocks.indices.map { index ->
            val around = open.toList()
            when (nesting[index].role) {
                BlockNesting.Role.OPENS -> open.add(RuleSection(index, isOtherwise = false))
                BlockNesting.Role.ELSE -> open[open.lastIndex] = open.last().copy(isOtherwise = true)
                BlockNesting.Role.CLOSES -> ends[open.removeAt(open.lastIndex).index] = index
                BlockNesting.Role.PLAIN, BlockNesting.Role.STRAY -> Unit
            }
            around
        }
        return sections to ends
    }

    /**
     * What [moved] gives: the type with the rule moved and where its Blocks are now in the Event it moved to, or why it
     * can't move.
     */
    public sealed interface Move {
        public data class Moved(val definition: ActorTypeDefinition, val movedTo: IntRange) : Move

        public data class Refused(val problem: MoveProblem) : Move
    }

    /**
     * Why a rule can't move where [moved] was asked to move it.
     */
    public enum class MoveProblem {
        NOT_A_RULE,
        TARGET_NOT_A_RULE,
        TARGET_NOT_DECIDING,

        /**
         * The place is in other sections than the rule's, so moving it there would change what it checks.
         */
        OTHER_SECTIONS,

        /**
         * A section without an end Block runs to the end of its Event, so nothing can follow it.
         */
        UNENDED_NOT_LAST,

        /**
         * The rule would stay where it is.
         */
        ALREADY_THERE,

        /**
         * The place is in an Event of another group of rules, which a child's Events replace its parent's by.
         */
        OTHER_GROUP,
    }
}

/**
 * The rules of one group ([EventDefinition.group]) of an Actor type: its own, or, while it has no Decide the state Event of
 * the group, those of its parent [inheritedFrom].
 */
public data class RuleGroup(
    val group: String?,
    val rules: List<ListedRule>,
    val inheritedFrom: String?,
)

/**
 * A section a rule is in: the Block opening it at [index], and whether the rule is in its else part ([isOtherwise]).
 */
public data class RuleSection(
    val index: Int,
    val isOtherwise: Boolean,
)

/**
 * A rule as [RuleList] lists it.
 *
 * @param blockIndex Its Switch to Block, or the Run the parent's Event Block standing for the parent's rules ([isParentRules]).
 * @param blocks The Blocks that move with it: its own, with the sections around it that hold no other rule.
 * @param sections The sections it is in, outermost first: what it checks.
 * @param outside Those of [sections] that don't move with it, which it stays in when it moves.
 * @param isUnended Whether [blocks] is a section without an end Block, which runs to the end of its Event.
 */
public data class ListedRule(
    val eventIndex: Int,
    val blockIndex: Int,
    val blocks: IntRange,
    val sections: List<RuleSection>,
    val outside: List<RuleSection>,
    val isUnended: Boolean,
    val isParentRules: Boolean,
)
