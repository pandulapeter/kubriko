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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.ValueTransform
import com.pandulapeter.kubrikoCreator.actors.numberValues
import com.pandulapeter.kubrikoCreator.actors.withFixedNumbersWithinLimits
import com.pandulapeter.kubrikoCreator.actors.withValues
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Holds what the commands check of each number and what a delete leaves of it to what its field takes ([NumberRole]), for
 * every number of every Block of [EveryBlockTypes].
 */
class NumberRoleTest {

    @Test
    fun everyNumberFieldIsHeldToItsLimits() {
        val disagreements = sortedSetOf<String>()
        val tried = HashSet<NumberRole>()
        forEveryNumber { block, index, role, problemOf ->
            tried += role
            fun check(number: NumberValue, isTaken: Boolean, what: String) {
                val changed = block.withNumber(index, number)
                // A list's position is made whole as it is set, so not every number can be tried there.
                if (number !in changed.numberValues) return
                val problem = problemOf(changed)?.reason
                val isAsSaid = if (isTaken) problem == null else problem in NUMBER_PROBLEMS
                if (!isAsSaid) disagreements += "${block.javaClass.simpleName} $role: $what gives $problem"
            }
            fun checkLeft(number: Float, left: Float) {
                val expected = block.withNumber(index, NumberValue.Fixed(left)).withFixedNumbersWithinLimits()
                if (block.withNumber(index, NumberValue.Fixed(number)).withFixedNumbersWithinLimits() != expected) disagreements += "${block.javaClass.simpleName} $role: a delete leaves $number"
            }
            listOfNotNull(role.limits.minimum.takeIf { it.isFinite() }?.let { it to it - 1f }, role.limits.maximum.takeIf { it.isFinite() }?.let { it to it + 1f }).forEach { (limit, beyond) ->
                check(NumberValue.Fixed(limit), isTaken = true, "its limit")
                check(NumberValue.Fixed(beyond), isTaken = false, "a number beyond its limits")
                checkLeft(beyond, left = limit)
            }
            check(NumberValue.Fixed(Float.NaN), isTaken = false, "no number")
            check(NumberValue.Fixed(2.5f), isTaken = !role.isWhole, "a fraction")
            if (role.isWhole) checkLeft(2.6f, left = 3f)
            check(NumberValue.Edge(SceneEdge.LEFT), isTaken = role.edges == NumberRole.Edges.ANY || role.edges == NumberRole.Edges.HORIZONTAL, "the left edge")
            check(NumberValue.Edge(SceneEdge.TOP), isTaken = role.edges == NumberRole.Edges.ANY || role.edges == NumberRole.Edges.VERTICAL, "the top edge")
            check(NumberValue.BetweenEdges(from = SceneEdge.LEFT, to = SceneEdge.TOP), isTaken = false, "between two edges across")
        }
        assertEquals(NumberRole.entries.toSet(), tried)
        assertEquals(emptyList(), disagreements.toList())
    }

    /**
     * Each number of the Blocks that can be where they are, by its index among those of its Block, with what is wrong with
     * the Block changed into another.
     */
    private fun forEveryNumber(action: (block: BlockDefinition, index: Int, role: NumberRole, problemOf: (BlockDefinition) -> Rejection?) -> Unit) = EveryBlockTypes.all.forEach { type ->
        val scope = BlockScope.of(type, EveryBlockTypes.all, projectBlocks = EveryBlockTypes.projectBlocks, customEvents = EveryBlockTypes.customEvents, conversations = EveryBlockTypes.conversations)
        type.events.forEach { event ->
            event.blocks.forEachIndexed { blockIndex, block ->
                fun problemOf(changed: BlockDefinition) = validateBlocks(event.copy(blocks = event.blocks.toMutableList().also { it[blockIndex] = changed }), listOf(blockIndex), scope)
                if (problemOf(block) == null) block.numberRoles().forEachIndexed { index, role -> action(block, index, role, ::problemOf) }
            }
        }
    }

    private fun BlockDefinition.numberRoles() = buildList {
        withValues(
            object : ValueTransform {
                override fun number(value: NumberValue, role: NumberRole) = value.also { add(role) }
            },
        )
    }

    private fun BlockDefinition.withNumber(index: Int, number: NumberValue): BlockDefinition {
        var next = 0
        return withValues(
            object : ValueTransform {
                override fun number(value: NumberValue, role: NumberRole) = if (next++ == index) number else value
            },
        )
    }

    private companion object {
        val NUMBER_PROBLEMS = setOf(
            CommandProblem.NUMBER_INVALID, CommandProblem.NUMBER_EDGE_ACROSS, CommandProblem.NUMBER_EDGE_NOT_TAKEN, CommandProblem.OPACITY_OUT_OF_RANGE,
            CommandProblem.SIZE_NEGATIVE, CommandProblem.SCALE_NEGATIVE, CommandProblem.VOLUME_OUT_OF_RANGE, CommandProblem.ZOOM_OUT_OF_RANGE, CommandProblem.SHAKE_NEGATIVE,
        )
    }
}
