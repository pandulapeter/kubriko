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
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.context.HealthChecks
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.ProjectRelations
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The number reading how long an Actor has been in its state: where it can be, and what renaming or deleting the Actor type
 * whose time it reads does to it.
 */
class TimeInStateValueTest {
    private val animal = ActorTypeDefinition(name = "Animal", states = listOf("idle", "fleeing"))
    private val dog = ActorTypeDefinition(name = "Dog", parent = "Animal")
    private val stranger = ActorTypeDefinition(name = "Stranger")
    private val hunter = ActorTypeDefinition(
        name = "Hunter",
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.WithActors("Animal"), BlockDefinition.SetVelocity(x = NumberValue.TimeInState("Dog")), BlockDefinition.End),
            ),
        ),
    )
    private val game = ManagerTypeDefinition(
        name = "Game",
        properties = listOf(PropertyDefinition.Number("speed")),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.WithActors("Animal"), BlockDefinition.End))),
    )

    private fun reading(actorType: String?) = BlockDefinition.SetNumber("speed", NumberValue.TimeInState(actorType), manager = null)

    @Test
    fun theTimeIsReadOnlyWhereTheActorOrTheOtherOneCanHaveIt() = runTest {
        val context = commandContext(animal, dog, stranger, hunter, game)
        fun validate(type: String, block: BlockDefinition, index: Int) = Invocation(AddBlock, AddBlock.Input(type, 0, block, index)).validate(context)
        val velocity = { actorType: String? -> BlockDefinition.SetVelocity(x = NumberValue.TimeInState(actorType)) }
        assertNull(validate("Hunter", velocity(null), 0), "An Actor type without states reads 0.")
        assertEquals(Rejection(PlacementProblem.OTHER_STATE_WITHOUT_OTHER, "Animal"), validate("Hunter", velocity("Animal"), 0))
        assertEquals(Rejection(PlacementProblem.OTHER_STATE_OF_OTHER_TYPE, "Stranger", "Animal"), validate("Hunter", velocity("Stranger"), 1))
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_MISSING, "Wolf"), validate("Hunter", velocity("Wolf"), 1))
        assertNull(validate("Hunter", velocity("Animal"), 1))
        assertEquals(Rejection(PlacementProblem.TIME_IN_STATE_IN_MANAGER_TYPE), validate("Game", reading(null), 1))
        assertNull(validate("Game", reading("Animal"), 1), "A Manager type reads the other Actor's time.")
    }

    @Test
    fun deletingTheTypeWhoseTimeIsReadMakesItAFixedZeroAndRenamingItFollows() = runTest {
        val context = commandContext(animal, dog, stranger, hunter)
        assertEquals(
            listOf(Usage(UsagePlace.InModel(RelationPlace.Type("Hunter", 0, 1)), RelationKind.READS_TIME_IN_STATE_OF, RelationSubject.Type("Dog"), UsageEffect.VALUE_TO_FIXED)),
            context.usagesOf(RelationSubject.Type("Dog")),
        )
        fun read() = context.blockTypes!!.actorType("Hunter")!!.events.single().blocks[1]
        assertEquals(BlockDefinition.SetVelocity(x = NumberValue.TimeInState("Hound")), context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Dog", "Hound")), ::read))
        assertEquals(BlockDefinition.SetVelocity(x = NumberValue.Fixed(0f)), context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Hound")), ::read))
    }

    @Test
    fun renamingTheTypeACountComparesWithTheTimeOfFollowsBoth() = runTest {
        val counter = ActorTypeDefinition(
            name = "Counter",
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(BlockDefinition.WithActors("Dog"), BlockDefinition.If(ConditionDefinition.ActorCount("Dog", value = NumberValue.TimeInState("Dog"))), BlockDefinition.End, BlockDefinition.End),
                ),
            ),
        )
        val context = commandContext(animal, dog, counter)
        val renamed = context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Dog", "Hound"))) { context.blockTypes!!.actorType("Counter")!!.events.single().blocks[1] }
        assertEquals(BlockDefinition.If(ConditionDefinition.ActorCount("Hound", value = NumberValue.TimeInState("Hound"))), renamed)
    }

    @Test
    fun aTextsConditionReadingTheTimeIsAUsageOfTheTypeAndDeletingItMakesTheValueFixed() = runTest {
        val shownWhen = { value: NumberValue -> ConditionDefinition.Number("speed", value = value) }
        val hud = ManagerTypeDefinition(
            name = "Hud",
            properties = listOf(PropertyDefinition.Number("speed")),
            texts = listOf(ScreenTextDefinition(text = "Fast", shownWhen = shownWhen(NumberValue.TimeInState("Dog")))),
        )
        val context = commandContext(animal, dog, hud)
        assertEquals(
            listOf(Usage(UsagePlace.InModel(RelationPlace.Text("Hud", 0, isCondition = true)), RelationKind.READS_TIME_IN_STATE_OF, RelationSubject.Type("Dog"), UsageEffect.VALUE_TO_FIXED)),
            context.usagesOf(RelationSubject.Type("Dog")),
        )
        val deleted = context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Dog"))) { (context.blockTypes!!.types.value.single { it.name == "Hud" } as ManagerTypeDefinition).texts.single().shownWhen }
        assertEquals(shownWhen(NumberValue.Fixed(0f)), deleted)
    }

    @Test
    fun anOtherActorWhoseTypeIsNotChosenYetIsUnfinishedNotMissing() = runTest {
        val context = commandContext(animal, dog, hunter)
        val unchosen = listOf(
            BlockDefinition.SetVelocity(x = NumberValue.TimeInState("")),
            BlockDefinition.If(ConditionDefinition.InState("idle", actorType = "")),
        )
        unchosen.forEach { block -> assertNull(Invocation(AddBlock, AddBlock.Input("Hunter", 0, block, 1)).validate(context), "$block") }
        val withUnchosen = hunter.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.WithActors("Animal")) + unchosen + BlockDefinition.End + BlockDefinition.End)))
        assertEquals(emptyList(), HealthChecks.of(listOf(animal, dog, withUnchosen), ProjectRelations(listOf(animal, dog, withUnchosen), emptyMap()), emptySet()).filter { it.kind == HealthFinding.Kind.REFERENCE_MISSING })
    }
}
