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
import kotlin.test.assertNull

class StateNamingTest {

    @Test
    fun aNameIsRefusedForTheRuleItBreaks() {
        assertNull(StateNaming.validate("fleeing", emptyList()))
        assertEquals(NameProblem.NAME_EMPTY, StateNaming.validate("", emptyList()))
        assertEquals(NameProblem.STATE_FIRST_CHARACTER, StateNaming.validate("Fleeing", emptyList()))
        assertEquals(NameProblem.STATE_CHARACTERS, StateNaming.validate("run away", emptyList()))
        assertEquals(NameProblem.NAME_LETTER_BEYOND_A_TO_Z, StateNaming.validate("alvás", emptyList()))
        assertEquals(NameProblem.NAME_KEYWORD, StateNaming.validate("when", emptyList()))
        assertEquals(NameProblem.STATE_TAKEN, StateNaming.validate("isAsleep", listOf("isasleep")))
    }

    @Test
    fun aFreeNameCountsUpPastTheTakenOnes() {
        assertEquals("idle", StateNaming.freeName("idle", listOf("fleeing")))
        assertEquals("idle3", StateNaming.freeName("idle", listOf("idle", "Idle2")))
    }

    @Test
    fun theConstantSplitsTheNameIntoWordsSoNoTwoNamesShareOne() {
        assertEquals("STATE_FLEEING", StateNaming.constantOf("fleeing"))
        assertEquals("STATE_IS_ASLEEP2", StateNaming.constantOf("isAsleep2"))
        assertEquals("STATE_A_B", StateNaming.constantOf("aB"))
        assertEquals("STATE_AB", StateNaming.constantOf("ab"))
        assertEquals(listOf("STATE_IS_ASLEEP", "onIsAsleepStarted", "onIsAsleepEnded", "routineWhileIsAsleep"), StateNaming.generatedNamesOf("isAsleep"))
    }

    @Test
    fun aFamilyLineHasItsAncestorsStatesFirst() {
        val family = ActorTypeFamily(
            listOf(
                ActorTypeDefinition("Animal", states = listOf("wandering", "fleeing")),
                ActorTypeDefinition("Dog", parent = "Animal", states = listOf("sitting", "fleeing")),
                ActorTypeDefinition("Cat", parent = "Animal", states = listOf("hiding")),
            ),
        )
        assertEquals(listOf("wandering", "fleeing", "sitting"), family.statesOf("Dog"))
        assertEquals(listOf("wandering", "fleeing", "hiding", "sitting"), family.familyStatesOf("Dog"))
    }

    @Test
    fun renamingAStateReachesEveryPlaceThatNamesIt() {
        val type = ActorTypeDefinition(
            name = "Dog",
            states = listOf("idle", "fleeing"),
            events = listOf(
                EventDefinition(EventType.STATE_STARTED, state = "fleeing"),
                EventDefinition(
                    EventType.EVERY_FRAME,
                    state = "fleeing",
                    blocks = listOf(
                        BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.InState("fleeing"), ConditionDefinition.InState("idle")))),
                        BlockDefinition.SwitchState("fleeing"),
                        BlockDefinition.End,
                        BlockDefinition.Kotlin("if (currentState == STATE_FLEEING) onFleeingStarted()"),
                        BlockDefinition.Kotlin("onEveryFrameWhileFleeing(0); whileKeyHeldAWhileFleeing(0); onEveryFrameWhileFleeingFast(0)"),
                    ),
                ),
            ),
        )
        val renamed = type.withStateRenamed("fleeing", "runningAway") as ActorTypeDefinition
        assertEquals(listOf("idle", "runningAway"), renamed.states)
        assertEquals(listOf("runningAway", "runningAway"), renamed.events.map { it.state })
        assertEquals(listOf("runningAway", "idle"), renamed.events.flatMap { it.nameUses }.filter { it.kind == NamedKind.STATE }.map { it.name }.distinct())
        assertEquals("if (currentState == STATE_RUNNING_AWAY) onRunningAwayStarted()", (renamed.events[1].blocks[3] as BlockDefinition.Kotlin).code)
        assertEquals(listOf("runningAway", "idle", "runningAway"), renamed.events[1].blocks.flatMap { it.nameUses }.filter { it.kind == NamedKind.STATE }.map { it.name })
        assertEquals("onEveryFrameWhileRunningAway(0); whileKeyHeldAWhileRunningAway(0); onEveryFrameWhileFleeingFast(0)", (renamed.events[1].blocks[4] as BlockDefinition.Kotlin).code)
    }

    @Test
    fun aDeletedParentsStatesComeFirstInItsChildren() {
        val family = ActorTypeFamily(
            listOf(
                ActorTypeDefinition("Animal", states = listOf("wandering")),
                ActorTypeDefinition("Dog", parent = "Animal", states = listOf("sitting")),
            ),
        )
        assertEquals(listOf("wandering", "sitting"), family.withoutParent("Dog", emptyList())?.states)
    }

    @Test
    fun renamingAStateLeavesTheCheckOfAnotherActorWhoseTypeIsNotChosenYet() {
        val check = BlockDefinition.If(ConditionDefinition.InState("fleeing", actorType = ""))
        val type = ActorTypeDefinition("Enemy", states = listOf("fleeing"), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(check, BlockDefinition.End))))
        assertEquals(check, type.withStateRenamed("fleeing", "runningAway").events.single().blocks.first())
    }
}
