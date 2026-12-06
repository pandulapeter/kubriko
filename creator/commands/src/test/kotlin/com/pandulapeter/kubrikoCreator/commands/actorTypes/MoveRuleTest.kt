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
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MoveRuleTest {
    private val night = BlockDefinition.If(ConditionDefinition.Paused())
    private val animal = ActorTypeDefinition(
        name = "Animal",
        states = listOf("wandering", "sleeping", "fleeing"),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = listOf(night, BlockDefinition.SwitchState("sleeping"), BlockDefinition.End, BlockDefinition.SwitchState("wandering")),
            ),
            EventDefinition(EventType.EVERY_FRAME),
            EventDefinition(
                EventType.DECIDE_STATE,
                group = "danger",
                locals = listOf(PropertyDefinition.Number("fear")),
                blocks = listOf(BlockDefinition.SetNumber("fear", NumberValue.Fixed(1f)), BlockDefinition.SwitchState("fleeing")),
            ),
        ),
    )

    @Test
    fun aRuleMovesWithItsSectionAndUndoPutsItBack() = runTest {
        val context = commandContext(animal)
        val after = context.assertRoundTrip(Invocation(MoveRule, MoveRule.Input("Animal", 0, 3, 0, 1))) { context.blockTypes!!.actorType("Animal")!!.events[0].blocks }
        assertEquals(listOf(BlockDefinition.SwitchState("wandering"), night, BlockDefinition.SwitchState("sleeping"), BlockDefinition.End), after)
    }

    @Test
    fun aRuleMovesIntoAnotherDecideTheStateEventOnlyWhereItsBlocksFit() = runTest {
        val context = commandContext(animal)
        val after = context.assertRoundTrip(Invocation(MoveRule, MoveRule.Input("Animal", 0, 1, 2, 1))) { context.blockTypes!!.actorType("Animal")!!.events.map { it.blocks.size } }
        assertEquals(listOf(1, 0, 5), after)
        assertNotNull(Invocation(MoveRule, MoveRule.Input("Animal", 2, 1, 0, null)).validate(context), "Its fear is a local value of its own Event.")
        assertNull(Invocation(MoveRule, MoveRule.Input("Animal", 0, 0, 2, null)).validate(context))
    }

    @Test
    fun aMoveThatWouldChangeWhatARuleChecksIsRefused() = runTest {
        val context = commandContext(
            animal.copy(
                events = listOf(
                    EventDefinition(
                        EventType.DECIDE_STATE,
                        blocks = listOf(night, BlockDefinition.SwitchState("sleeping"), BlockDefinition.SwitchState("fleeing"), BlockDefinition.End, BlockDefinition.SwitchState("wandering"), night, BlockDefinition.SwitchState("fleeing")),
                    ),
                    EventDefinition(EventType.EVERY_FRAME),
                ),
            ),
        )
        assertEquals(Rejection(CommandProblem.RULE_OTHER_SECTIONS), Invocation(MoveRule, MoveRule.Input("Animal", 0, 4, 0, 2)).validate(context))
        assertEquals(Rejection(CommandProblem.RULE_ALREADY_THERE), Invocation(MoveRule, MoveRule.Input("Animal", 0, 4, 0, 6)).validate(context))
        assertEquals(Rejection(CommandProblem.RULE_SECTION_UNENDED_NOT_LAST), Invocation(MoveRule, MoveRule.Input("Animal", 0, 6, 0, 4)).validate(context))
        assertEquals(Rejection(CommandProblem.RULE_UNKNOWN), Invocation(MoveRule, MoveRule.Input("Animal", 0, 3, 0, null)).validate(context))
        assertEquals(Rejection(CommandProblem.RULE_TARGET_NOT_DECIDING), Invocation(MoveRule, MoveRule.Input("Animal", 0, 4, 1, null)).validate(context))
        assertNotNull(Invocation(MoveRule, MoveRule.Input("Animal", 0, 9, 0, null)).validate(context))
    }
}
