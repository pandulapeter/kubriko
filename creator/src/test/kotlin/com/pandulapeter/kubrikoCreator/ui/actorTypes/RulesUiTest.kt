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

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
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
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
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
                parent = "Animal",
                selectedEventIndex = 0,
                onRuleSelected = { selected += it },
                onMoved = { rule, drop -> moves += rule.blockIndex to drop },
                scrollState = rememberLazyListState(),
            )
        }
        onNodeWithText("Switch to fleeing, kept for a minimum time").assertExists()
        onNodeWithText("If the distance to the nearest Actor of Goblin is less than 100").assertExists()
        onNodeWithText("Unless the game is paused").assertExists()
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
    fun anOpenMenuStaysWithItsRuleWhileOneIsAddedAboveIt() = uiTest(width = 420, height = 360) {
        fun dogSwitchingTo(vararg states: String) = ActorTypeDefinition(
            name = "Dog",
            states = listOf("wandering", "sleeping", "fleeing"),
            events = listOf(EventDefinition(EventType.DECIDE_STATE, blocks = states.map { BlockDefinition.SwitchState(it) })),
        )
        var shown by mutableStateOf(dogSwitchingTo("sleeping", "wandering"))
        val moves = mutableListOf<Pair<Int, RuleDrop>>()
        showing {
            RulesSection(
                groups = RuleList.of(shown, null),
                definition = shown,
                parent = null,
                selectedEventIndex = null,
                onRuleSelected = {},
                onMoved = { rule, drop -> moves += rule.blockIndex to drop },
                scrollState = rememberLazyListState(),
            )
        }
        onAllNodesWithContentDescription("More options")[1].performClick()
        onNodeWithText("Move down").assertIsNotEnabled()
        shown = dogSwitchingTo("fleeing", "sleeping", "wandering")
        waitForIdle()
        onNodeWithText("Move up").performClick()
        assertEquals(listOf(2 to RuleDrop(0, 1, isAfter = false)), moves)
    }

    @Test
    fun aRuleAmongActorsSaysWhichOnes() = uiTest(width = 420, height = 360) {
        fun among(actors: BlockDefinition.WithActors) = listOf(actors, BlockDefinition.SwitchState("fleeing"), BlockDefinition.End)
        val dog = ActorTypeDefinition(
            name = "Dog",
            states = listOf("fleeing"),
            events = listOf(
                EventDefinition(
                    EventType.DECIDE_STATE,
                    blocks = among(BlockDefinition.WithActors("Wolf")) +
                        among(BlockDefinition.WithActors("Wolf", WhichActors.NEAREST)) +
                        among(BlockDefinition.WithActors("", WhichActors.RANDOM)) +
                        among(BlockDefinition.WithActors("Wolf", WhichActors.NAMED, TextValue.Fixed("Fang"))) +
                        among(BlockDefinition.WithActors("Wolf", WhichActors.NAMED, TextValue.Fixed(""))),
                ),
            ),
        )
        showing { RulesSection(groups = RuleList.of(dog, null), definition = dog, parent = null, selectedEventIndex = null, onRuleSelected = {}, onMoved = { _, _ -> }, scrollState = rememberLazyListState()) }
        listOf(
            "With every Actor of Wolf",
            "With the nearest Actor of Wolf",
            "With a random Actor of …",
            "With the named Actors of Wolf called “Fang”",
            "With the named Actors of Wolf called …",
        ).forEach { onNodeWithText(it).assertExists() }
        saveSnapshot("rules-section-among-actors")
    }

    @Test
    fun aRuleCheckingTheOtherActorsStateNamesItsType() = uiTest(width = 420, height = 200) {
        val goblin = ActorTypeDefinition(name = "Goblin", states = listOf("angry"))
        val guard = ActorTypeDefinition(
            name = "Guard",
            states = listOf("idle", "fleeing"),
            events = listOf(
                EventDefinition(
                    EventType.DECIDE_STATE,
                    blocks = listOf(
                        BlockDefinition.WithActors("Goblin"),
                        BlockDefinition.If(ConditionDefinition.InState("angry", actorType = "Goblin")),
                        BlockDefinition.SwitchState("fleeing"),
                        BlockDefinition.End,
                        BlockDefinition.End,
                    ),
                ),
            ),
        )
        showing {
            RulesSection(
                groups = RuleList.of(guard, ActorTypeFamily(listOf(goblin, guard))),
                definition = guard,
                parent = null,
                selectedEventIndex = null,
                onRuleSelected = {},
                onMoved = { _, _ -> },
                scrollState = rememberLazyListState(),
            )
        }
        onNodeWithText("If the other Actor is of Goblin, in the state angry", substring = true).assertExists()
    }

    @Test
    fun aRuleCheckingWhatTheActorCanSeeNamesTheTypeItLooksFor() = uiTest(width = 420, height = 200) {
        val goblin = ActorTypeDefinition(name = "Goblin")
        val guard = ActorTypeDefinition(
            name = "Guard",
            states = listOf("idle", "chasing"),
            events = listOf(
                EventDefinition(
                    EventType.DECIDE_STATE,
                    blocks = listOf(BlockDefinition.If(ConditionDefinition.CanSee("Goblin")), BlockDefinition.SwitchState("chasing"), BlockDefinition.End),
                ),
            ),
        )
        showing {
            RulesSection(
                groups = RuleList.of(guard, ActorTypeFamily(listOf(goblin, guard))),
                definition = guard,
                parent = null,
                selectedEventIndex = null,
                onRuleSelected = {},
                onMoved = { _, _ -> },
                scrollState = rememberLazyListState(),
            )
        }
        onNodeWithText("If it can see an Actor of Goblin within 300", substring = true).assertExists()
    }

    @Test
    fun aRuleDropsOnlyWhereItKeepsWhatItChecks() {
        val rules = RuleList.of(villager, family).flatMap { it.rules }
        assertEquals(RuleDrop(0, 6, isAfter = true), RuleDrops(rules, villager).of(0, 3), "After the night's section, which the parent's rules end.")
        assertNull(RuleDrops(rules, villager).of(0, 2), "Between the two rules of the night's section.")
        assertNull(RuleDrops(rules, villager).of(0, 1), "Where it is.")
        assertNull(RuleDrops(rules, villager).of(1, 0), "Sleeping stays in the night's section.")
        assertNull(RuleDrops(rules, villager).of(1, 3), "Sleeping stays in the if part of the night's section.")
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
        assertEquals(RuleDrop(0, 1, isAfter = true), RuleDrops(rules, dog).of(0, 2))
        assertNull(RuleDrops(rules, dog).of(2, 0), "The danger group's rule stays in it.")
    }

    @Test
    fun decideTheStateEventsWithoutRulesSayWhatRulesAre() = uiTest(width = 420, height = 260) {
        val dog = ActorTypeDefinition(
            name = "Dog",
            states = listOf("wandering", "fleeing"),
            events = listOf(EventDefinition(EventType.DECIDE_STATE), EventDefinition(EventType.DECIDE_STATE, group = "danger")),
        )
        var shown by mutableStateOf(dog)
        showing { RulesSection(groups = RuleList.of(shown, null), definition = shown, parent = null, selectedEventIndex = null, onRuleSelected = {}, onMoved = { _, _ -> }, scrollState = rememberLazyListState()) }
        onNodeWithText("Rules decide the state on every frame", substring = true).assertExists()
        shown = dog.copy(events = dog.events + EventDefinition(EventType.DECIDE_STATE, group = "danger", blocks = listOf(BlockDefinition.SwitchState("fleeing"))))
        onNodeWithText("No rules yet", substring = true).assertExists()
        onNodeWithText("Rules decide the state on every frame", substring = true).assertDoesNotExist()
        saveSnapshot("rules-section-group-without-rules")
    }
}
