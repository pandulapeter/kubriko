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
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.isInProject
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StateCommandsTest {
    private val animal = ActorTypeDefinition(
        name = "Animal",
        states = listOf("idle", "fleeing"),
        events = listOf(
            EventDefinition(EventType.STATE_STARTED, state = "fleeing", blocks = listOf(BlockDefinition.Log("Run"))),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.InState("fleeing")),
                    BlockDefinition.Log("Away"),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.InState("fleeing"), ConditionDefinition.InState("idle")), isAll = false)),
                    BlockDefinition.SwitchState("fleeing"),
                    BlockDefinition.SwitchState("idle"),
                    BlockDefinition.End,
                ),
            ),
        ),
    )
    private val dog = ActorTypeDefinition(
        name = "Dog",
        parent = "Animal",
        states = listOf("sitting"),
        events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Animal", state = "fleeing"), EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("println(STATE_FLEEING)"), BlockDefinition.Kotlin("onCollisionWithAnimalWhileFleeing(this)")))),
    )
    private val stranger = ActorTypeDefinition(name = "Stranger", states = listOf("fleeing"), events = listOf(EventDefinition(EventType.STATE_ENDED, state = "fleeing")))
    private val hud = ManagerTypeDefinition(name = "Hud")

    @Test
    fun aNewStateIsNamedUnlikeTheFamilysAndRemovedByUndo() = runTest {
        val context = commandContext(animal, dog, hud)
        val after = context.assertRoundTrip(Invocation(AddState, AddState.Input("Dog", index = 0))) { context.blockTypes!!.actorType("Dog")!!.states }
        assertEquals(listOf("idle2", "sitting"), after)
        assertEquals(Rejection(NameProblem.STATE_TAKEN), Invocation(AddState, AddState.Input("Dog", "fleeing")).validate(context))
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_IS_MANAGER_TYPE, "Hud"), Invocation(AddState, AddState.Input("Hud")).validate(context))
    }

    @Test
    fun movingAStateChoosesTheOneActorsStartIn() = runTest {
        val context = commandContext(animal)
        val after = context.assertRoundTrip(Invocation(MoveState, MoveState.Input("Animal", "fleeing", 0))) { context.blockTypes!!.actorType("Animal")!!.states }
        assertEquals(listOf("fleeing", "idle"), after)
        assertEquals(Rejection(LookupProblem.STATE_UNKNOWN_SIMILAR, "Animal", "flee", "fleeing"), Invocation(MoveState, MoveState.Input("Animal", "flee", 0)).validate(context))
    }

    @Test
    fun anEventTakesOneOfItsTypesStatesWhereItCan() = runTest {
        val context = commandContext(animal, dog, stranger)
        assertEquals(Rejection(PlacementProblem.STATE_MISSING), Invocation(SetEventState, SetEventState.Input("Animal", 0, null)).validate(context))
        assertEquals(Rejection(LookupProblem.STATE_UNKNOWN, "Animal", "sitting"), Invocation(SetEventState, SetEventState.Input("Animal", 1, "sitting")).validate(context))
        assertNull(Invocation(SetEventState, SetEventState.Input("Dog", 0, "sitting")).validate(context))
        assertNull(Invocation(SetEventState, SetEventState.Input("Dog", 0, null)).validate(context))
        val after = context.assertRoundTrip(Invocation(SetEventState, SetEventState.Input("Animal", 1, "idle"))) { context.blockTypes!!.actorType("Animal")!!.events[1].state }
        assertEquals("idle", after)
        assertEquals(
            Rejection(PlacementProblem.STATE_NOT_ALLOWED),
            Invocation(AddEvent, AddEvent.Input("Animal", EventType.ADDED_TO_SCENE, state = "idle")).validate(context),
        )
        assertEquals(
            Rejection(LookupProblem.STATE_UNKNOWN, "Stranger", "idle"),
            Invocation(AddEvent, AddEvent.Input("Stranger", EventType.STATE_STARTED, state = "idle")).validate(context),
        )
        assertEquals(
            Rejection(LookupProblem.STATE_UNKNOWN_SIMILAR, "Stranger", "fleing", "fleeing"),
            Invocation(AddBlock, AddBlock.Input("Stranger", 0, BlockDefinition.SwitchState("fleing"))).validate(context),
        )
    }

    @Test
    fun theUsagesAreTheFamilysAndTheChecksDropOrTakeTheirSection() = runTest {
        val context = commandContext(animal, dog, stranger)
        val subject = RelationSubject.State("Animal", "fleeing")
        assertEquals(context.usagesOf(subject), context.usagesOf(RelationSubject.State("Dog", "fleeing")), "One state, whichever type of the family it is asked through.")
        fun usage(place: RelationPlace, effect: UsageEffect, kind: RelationKind = RelationKind.USES_STATE, blocksInside: Int = 0) =
            Usage(UsagePlace.InModel(place), kind, subject, effect, blocksInside = blocksInside)
        assertEquals(
            setOf(
                usage(RelationPlace.Type("Animal", 0), UsageEffect.EVENT_REMOVED),
                usage(RelationPlace.Type("Animal", 1, 0), UsageEffect.SECTION_REMOVED, blocksInside = 2),
                usage(RelationPlace.Type("Animal", 1, 3), UsageEffect.CONDITION_DROPPED),
                usage(RelationPlace.Type("Animal", 1, 4), UsageEffect.BLOCK_REMOVED),
                usage(RelationPlace.Type("Dog", 0), UsageEffect.EVENT_REMOVED),
                usage(RelationPlace.Type("Dog", 1, 0), UsageEffect.KOTLIN_TO_CHANGE, RelationKind.NAMES_IN_KOTLIN),
                usage(RelationPlace.Type("Dog", 1, 1), UsageEffect.KOTLIN_TO_CHANGE, RelationKind.NAMES_IN_KOTLIN),
            ),
            context.usagesOf(subject).toSet(),
        )
    }

    @Test
    fun deletingAStateRemovesItFromItsFamilyAloneAndIsUndoneExactly() = runTest {
        val context = commandContext(animal, dog, stranger)
        val after = context.assertRoundTrip(Invocation(DeleteState, DeleteState.Input("Dog", "fleeing"))) { context.blockTypes!!.types.value }.associateBy { it.name }
        val cleaned = after.getValue("Animal") as ActorTypeDefinition
        assertEquals(listOf("idle"), cleaned.states)
        assertEquals(
            listOf(BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.InState("idle")), isAll = false)), BlockDefinition.SwitchState("idle"), BlockDefinition.End),
            cleaned.events.single().blocks,
        )
        assertEquals(dog.events.drop(1), after.getValue("Dog").events)
        assertEquals(stranger, after.getValue("Stranger"))
    }

    @Test
    fun aStateIsInTheProjectOnlyWhereItsFamilyHasIt() = runTest {
        val context = commandContext(animal, dog, stranger)
        assertTrue(context.isInProject(RelationSubject.State("Dog", "sitting")))
        assertTrue(context.isInProject(RelationSubject.State("Stranger", "fleeing")))
        assertFalse(context.isInProject(RelationSubject.State("Stranger", "idle")))
    }

    @Test
    fun aParentWhoseFamilySpellsAStateOtherwiseIsRefused() = runTest {
        val cat = ActorTypeDefinition(name = "Cat", states = listOf("sItting"))
        val context = commandContext(animal, dog, cat, ActorTypeDefinition(name = "Lion", states = listOf("idle")))
        assertEquals(Rejection(CommandProblem.STATE_SPELLED_TWICE, "sitting", "sItting"), Invocation(SetParent, SetParent.Input("Cat", "Dog")).validate(context))
        assertNull(Invocation(SetParent, SetParent.Input("Lion", "Animal")).validate(context), "The same name is one state.")
    }
}
