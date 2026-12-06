/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.RuleList
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class RulesUiTest {
    private val night = BlockDefinition.If(ConditionDefinition.Paused())
    private val animal = ActorTypeDefinition(
        name = "Animal",
        states = listOf("wandering", "sleeping", "fleeing"),
        events = listOf(EventDefinition(EventType.DECIDE_STATE, group = "calm", blocks = listOf(BlockDefinition.SwitchState("wandering")))),
    )
    private val villager = ActorTypeDefinition(
        name = "Villager",
        parent = "Animal",
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Distance(ActorTypeValue.Fixed("Goblin"))),
                    BlockDefinition.SwitchState("fleeing", minimumSeconds = NumberValue.Fixed(2f)),
                    BlockDefinition.End,
                    night,
                    BlockDefinition.SwitchState("sleeping"),
                    BlockDefinition.Else,
                    BlockDefinition.RunParentEvent,
                    BlockDefinition.End,
                ),
            ),
        ),
    )
    private val family = ActorTypeFamily(listOf(animal, villager))

    @Test
    fun theRulesReadAsWhatTheySwitchToAndWhenByGroup() = uiTest(width = 420, height = 360) {
        val selected = mutableListOf<Int>()
        val moves = mutableListOf<Pair<Int, RuleDrop>>()
        showing {
            RulesSection(
                groups = RuleList.of(villager, family),
                definition = villager,
                family = family,
                selectedEventIndex = 0,
                onRuleSelected = { selected += it },
                onMoved = { rule, drop -> moves += rule.blockIndex to drop },
            )
        }
        onNodeWithText("Switch to fleeing, kept for a minimum time").assertExists()
        onNodeWithText("If the distance to the nearest Actor of Goblin").assertExists()
        onNodeWithText("Unless the game").assertExists()
        onNodeWithText("Group calm").assertExists()
        assertEquals(2, onAllNodesWithText("The rules of Animal", substring = true).fetchSemanticsNodes().size, "Where Run the parent's Event stands, and for the group the child has no rules of.")
        saveSnapshot("rules-section")
        onNodeWithText("Switch to sleeping").performClick()
        assertEquals(listOf(0), selected)
        onAllNodesWithContentDescription("More options")[0].performClick()
        onNodeWithText("Move down").performClick()
        assertEquals(listOf(1 to RuleDrop(0, 6, isAfter = true)), moves, "Past the night's section, which holds two rules.")
    }

    @Test
    fun aRuleDropsOnlyWhereItKeepsWhatItChecks() {
        val rules = RuleList.of(villager, family).flatMap { it.rules }
        assertEquals(RuleDrop(0, 6, isAfter = true), ruleDropOf(rules, 0, 3, villager, family), "After the night's section, which the parent's rules end.")
        assertNull(ruleDropOf(rules, 0, 2, villager, family), "Between the two rules of the night's section.")
        assertNull(ruleDropOf(rules, 0, 1, villager, family), "Where it is.")
        assertNull(ruleDropOf(rules, 1, 0, villager, family), "Sleeping stays in the night's section.")
        assertNull(ruleDropOf(rules, 1, 3, villager, family), "Sleeping stays in the if part of the night's section.")
    }

    @Test
    fun aRuleDroppedAtTheEndOfItsGroupStaysInIt() {
        val dog = ActorTypeDefinition(
            name = "Dog",
            states = listOf("wandering", "sleeping", "fleeing"),
            events = listOf(
                EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState("sleeping"), BlockDefinition.SwitchState("wandering"))),
                EventDefinition(EventType.DECIDE_STATE, group = "danger", blocks = listOf(BlockDefinition.SwitchState("fleeing"))),
            ),
        )
        val rules = RuleList.of(dog, null).flatMap { it.rules }
        assertEquals(RuleDrop(0, 1, isAfter = true), ruleDropOf(rules, 0, 2, dog, null))
        assertNull(ruleDropOf(rules, 2, 0, dog, null), "The danger group's rule stays in it.")
    }
}
