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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class RuleListTest {
    private val near = BlockDefinition.If(ConditionDefinition.Chance())
    private val night = BlockDefinition.If(ConditionDefinition.Paused())
    private val log = BlockDefinition.Log("Deciding")

    private fun villager(vararg events: EventDefinition, parent: String? = null) = ActorTypeDefinition(
        name = "Villager",
        parent = parent,
        states = listOf("wandering", "fleeing", "sleeping").takeIf { parent == null }.orEmpty(),
        events = events.toList(),
    )

    private fun deciding(vararg blocks: BlockDefinition, group: String? = null) = EventDefinition(EventType.DECIDE_STATE, group = group, blocks = blocks.toList())

    private fun blocksOf(move: RuleList.Move, eventIndex: Int = 0) = assertIs<RuleList.Move.Moved>(move).definition.events[eventIndex].blocks

    @Test
    fun aRuleMovesWithTheSectionsHoldingOnlyIt() {
        val definition = villager(
            deciding(
                near,
                night,
                BlockDefinition.SwitchState("fleeing"),
                BlockDefinition.End,
                BlockDefinition.SwitchState("sleeping"),
                BlockDefinition.End,
                log,
                BlockDefinition.SwitchState("wandering"),
            ),
        )
        val rules = RuleList.of(definition, family = null).single().rules
        assertEquals(listOf(2, 4, 7), rules.map { it.blockIndex })
        assertEquals(listOf(1..3, 4..4, 7..7), rules.map { it.blocks })
        assertEquals(listOf(RuleSection(0, false), RuleSection(1, false)), rules[0].sections)
        assertEquals(listOf(RuleSection(0, false)), rules[0].outside)
        assertEquals(listOf(0..4, 6..6), RuleList.of(villager(deciding(*definition.events[0].blocks.filterIndexed { index, _ -> index != 4 }.toTypedArray())), null).single().rules.map { it.blocks })
    }

    @Test
    fun aRuleStaysInTheSectionsItDoesntMoveWith() {
        val definition = villager(
            deciding(
                near,
                BlockDefinition.SwitchState("fleeing"),
                BlockDefinition.Else,
                BlockDefinition.SwitchState("sleeping"),
                BlockDefinition.End,
                BlockDefinition.SwitchState("wandering"),
            ),
        )
        assertEquals(listOf(RuleSection(0, true)), RuleList.of(definition, null).single().rules[1].sections)
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.OTHER_SECTIONS), RuleList.moved(definition, null, 0, 1, 0, 3))
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.OTHER_SECTIONS), RuleList.moved(definition, null, 0, 1, 0, 5))
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.ALREADY_THERE), RuleList.moved(definition, null, 0, 5, 0, 3, isAfter = true))
    }

    @Test
    fun aRuleGoesBeforeOrAfterTheSectionHoldingTheTargetAtItsOwnLevel() {
        val definition = villager(
            deciding(
                BlockDefinition.SwitchState("wandering"),
                near,
                BlockDefinition.SwitchState("fleeing"),
                BlockDefinition.Else,
                BlockDefinition.SwitchState("sleeping"),
                BlockDefinition.End,
            ),
        )
        val section = listOf(near, BlockDefinition.SwitchState("fleeing"), BlockDefinition.Else, BlockDefinition.SwitchState("sleeping"), BlockDefinition.End)
        assertEquals(section + BlockDefinition.SwitchState("wandering"), blocksOf(RuleList.moved(definition, null, 0, 0, 0, 4, isAfter = true)))
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.OTHER_SECTIONS), RuleList.moved(definition, null, 0, 0, 0, 2, isAfter = true), "Fleeing doesn't end the section.")
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.OTHER_SECTIONS), RuleList.moved(definition, null, 0, 0, 0, 4), "Sleeping doesn't start it.")
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.ALREADY_THERE), RuleList.moved(definition, null, 0, 0, 0, 2))
    }

    @Test
    fun aRuleMovesBeforeAnotherOrAfterTheLastWithItsSections() {
        val definition = villager(deciding(night, BlockDefinition.SwitchState("sleeping"), BlockDefinition.End, log, BlockDefinition.SwitchState("wandering")))
        assertEquals(
            listOf(BlockDefinition.SwitchState("wandering"), night, BlockDefinition.SwitchState("sleeping"), BlockDefinition.End, log),
            blocksOf(RuleList.moved(definition, null, 0, 4, 0, 1)),
        )
        assertEquals(
            listOf(log, BlockDefinition.SwitchState("wandering"), night, BlockDefinition.SwitchState("sleeping"), BlockDefinition.End),
            blocksOf(RuleList.moved(definition, null, 0, 1, 0, null)),
        )
    }

    @Test
    fun aRuleOutsideEverySectionMovesToAnotherDecideTheStateEvent() {
        val definition = villager(
            deciding(night, BlockDefinition.SwitchState("sleeping"), BlockDefinition.End),
            EventDefinition(EventType.EVERY_FRAME),
            deciding(BlockDefinition.SwitchState("wandering")),
            deciding(BlockDefinition.SwitchState("fleeing"), group = "danger"),
        )
        val moved = assertIs<RuleList.Move.Moved>(RuleList.moved(definition, null, 0, 1, 2, 0))
        assertEquals(emptyList(), moved.definition.events[0].blocks)
        assertEquals(listOf(night, BlockDefinition.SwitchState("sleeping"), BlockDefinition.End, BlockDefinition.SwitchState("wandering")), moved.definition.events[2].blocks)
        assertEquals(0..2, moved.movedTo)
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.TARGET_NOT_DECIDING), RuleList.moved(definition, null, 0, 1, 1, null))
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.TARGET_NOT_A_RULE), RuleList.moved(definition, null, 0, 1, 2, 1))
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.NOT_A_RULE), RuleList.moved(definition, null, 0, 0, 2, null))
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.OTHER_GROUP), RuleList.moved(definition, null, 0, 1, 3, 0), "Another group's Event.")
    }

    @Test
    fun aSectionWithoutAnEndBlockStaysLast() {
        val definition = villager(
            deciding(BlockDefinition.SwitchState("wandering"), night, BlockDefinition.SwitchState("sleeping")),
            deciding(log),
        )
        assertEquals(true, RuleList.of(definition, null).single().rules[1].isUnended)
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.UNENDED_NOT_LAST), RuleList.moved(definition, null, 0, 2, 0, 0))
        assertEquals(RuleList.Move.Refused(RuleList.MoveProblem.UNENDED_NOT_LAST), RuleList.moved(definition, null, 0, 0, 0, null))
        assertEquals(listOf(log, night, BlockDefinition.SwitchState("sleeping")), blocksOf(RuleList.moved(definition, null, 0, 2, 1, null), eventIndex = 1))
    }

    @Test
    fun aChildListsItsParentsRulesWhereItRunsThemOrHasNoneOfTheGroup() {
        val animal = ActorTypeDefinition(name = "Animal", states = listOf("wandering", "fleeing"), events = listOf(deciding(BlockDefinition.SwitchState("fleeing")), deciding(BlockDefinition.SwitchState("wandering"), group = "Calm")))
        val dog = villager(deciding(BlockDefinition.SwitchState("fleeing"), BlockDefinition.RunParentEvent), parent = "Animal").copy(name = "Dog")
        val groups = RuleList.of(dog, ActorTypeFamily(listOf(animal, dog)))
        assertEquals(listOf(null, "Calm"), groups.map { it.group })
        assertEquals(listOf(false, true), groups[0].rules.map { it.isParentRules })
        assertEquals(listOf(null, "Animal"), groups.map { it.inheritedFrom })
        assertEquals(listOf(BlockDefinition.RunParentEvent, BlockDefinition.SwitchState("fleeing")), blocksOf(RuleList.moved(dog, ActorTypeFamily(listOf(animal, dog)), 0, 1, 0, 0)))
    }

    @Test
    fun theBlocksARuleLeavesBehindStayInTheSectionsTheyWereIn() {
        val source = listOf(
            night, BlockDefinition.SwitchState("sleeping"), BlockDefinition.End,
            BlockDefinition.WithActors("Goblin"), log, near, BlockDefinition.SwitchState("fleeing"), BlockDefinition.End, BlockDefinition.SwitchState("wandering"), log, BlockDefinition.End,
            log, near, log, BlockDefinition.SwitchState("wandering"),
        )
        val definition = villager(deciding(*source.toTypedArray()), deciding(log))
        val nesting = BlockNesting.of(source).first
        val leaving = RuleList.of(definition, null).single().rules.filter { it.outside.isEmpty() }
        assertEquals(listOf(0..2, 12..14), leaving.map { it.blocks })
        leaving.forEach { rule ->
            val left = assertIs<RuleList.Move.Moved>(RuleList.moved(definition, null, 0, rule.blockIndex, 1, null)).definition.events[0].blocks
            assertEquals(source.indices.filter { it !in rule.blocks }.map(nesting::get), BlockNesting.of(left).first, "So none of them needs checking again.")
        }
    }
}
