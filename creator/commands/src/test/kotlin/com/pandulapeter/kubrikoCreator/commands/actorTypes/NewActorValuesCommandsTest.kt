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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(EditorMutation::class)
class NewActorValuesCommandsTest {
    private val power = BlockArgument.Number("power", NumberValue.Property("power"))
    private val fuel = BlockArgument.Number("fuel", NumberValue.Fixed(5f))
    private val addRocket = BlockDefinition.AddActor(ActorTypeValue.Fixed("Rocket"), arguments = listOf(power, fuel))
    private val bullet = ActorTypeDefinition("Bullet", properties = listOf(PropertyDefinition.Number("power")))
    private val rocket = ActorTypeDefinition("Rocket", parent = "Bullet", properties = listOf(PropertyDefinition.Number("fuel")))

    private fun TestScope.context(vararg blocks: BlockDefinition, event: EventDefinition = EventDefinition(EventType.EVERY_FRAME)): CommandContext = commandContext(
        ActorTypeDefinition("Gun", properties = listOf(PropertyDefinition.Number("power")), events = listOf(event.copy(blocks = blocks.toList()))),
        bullet,
        rocket,
    )

    private fun CommandContext.gunBlocks() = blockTypes!!["Gun"]!!.events.first().blocks

    @Test
    fun theValuesAreForPropertiesTheNewActorHas() = runTest {
        val context = context()
        suspend fun problemWith(block: BlockDefinition) = AddBlock.validate(context, AddBlock.Input("Gun", 0, block))
        assertNull(problemWith(addRocket), "An inherited Property is the Rocket's too.")
        assertEquals(Rejection(LookupProblem.ACTOR_PROPERTY_MISSING, "Bullet", "fuel"), problemWith(BlockDefinition.AddActor(ActorTypeValue.Fixed("Bullet"), arguments = listOf(fuel))))
        assertEquals(Rejection(CommandProblem.NEW_ACTOR_VALUE_OF_OTHER_KIND, "power", "Rocket", "number"), problemWith(addRocket.copy(arguments = listOf(BlockArgument.Text("power")))))
        assertEquals(Rejection(CommandProblem.NEW_ACTOR_VALUE_REPEATED, "power"), problemWith(addRocket.copy(arguments = listOf(power, power))))
        assertEquals(Rejection(CommandProblem.NEW_ACTOR_VALUES_WITHOUT_TYPE), problemWith(addRocket.copy(actorType = ActorTypeValue.Fixed(""))))
        val across = BlockArgument.Number("power", NumberValue.BetweenEdges(from = SceneEdge.LEFT, to = SceneEdge.TOP))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_ACROSS), problemWith(addRocket.copy(arguments = listOf(across))))
    }

    @Test
    fun renamingAPropertyReachesWhatNewActorsAreGivenButNotTheOneAddingThem() = runTest {
        val context = context(addRocket)
        val renamed = context.assertRoundTrip(Invocation(EditProperty, EditProperty.Input("Bullet", "power", PropertyDefinition.Number("strength")))) { context.gunBlocks() }
        assertEquals(listOf<BlockDefinition>(addRocket.copy(arguments = listOf(power.copy(parameter = "strength"), fuel))), renamed)
        val own = context(addRocket)
        val ownRenamed = own.assertRoundTrip(Invocation(EditProperty, EditProperty.Input("Gun", "power", PropertyDefinition.Number("strength")))) { own.gunBlocks() }
        assertEquals(listOf<BlockDefinition>(addRocket.copy(arguments = listOf(power.copy(value = NumberValue.Property("strength")), fuel))), ownRenamed)
    }

    @Test
    fun deletingAPropertyTakesItsValueFromNewActors() = runTest {
        val context = context(addRocket)
        val usages = context.usagesOf(RelationSubject.Property("Rocket", "fuel"))
        assertEquals(listOf("Gun#0.0" to UsageEffect.NEW_ACTOR_VALUE_DROPPED), usages.map { it.place.toString() to it.effect })
        val left = context.assertRoundTrip(Invocation(RemoveProperty, RemoveProperty.Input("Rocket", "fuel"))) { context.gunBlocks() }
        assertEquals(listOf<BlockDefinition>(addRocket.copy(arguments = listOf(power))), left)
    }

    @Test
    fun aLocalValueOfTheSameNameHidesNothingANewActorIsGiven() = runTest {
        val context = commandContext(
            rocket.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, locals = listOf(PropertyDefinition.Number("fuel")), blocks = listOf(addRocket.copy(arguments = listOf(fuel)))))),
            bullet,
        )
        assertEquals(listOf("Rocket#0.0"), context.usagesOf(RelationSubject.Property("Rocket", "fuel")).map { it.place.toString() })
    }

    @Test
    fun aBlockAddingADeletedTypeIsOneUsageWhateverItGives() = runTest {
        val context = context(addRocket)
        assertEquals(listOf("Gun#0.0" to UsageEffect.BLOCK_REMOVED), context.usagesOf(RelationSubject.Type("Rocket")).map { it.place.toString() to it.effect })
    }

    @Test
    fun valuesTheNewActorLostThePropertiesForAreTakenOneAtATime() = runTest {
        val lost = BlockArgument.Number("speed")
        val context = context(addRocket.copy(arguments = listOf(power, lost, fuel)))
        SetParent.apply(context, SetParent.Input("Rocket", parent = null))
        suspend fun problemWith(vararg arguments: BlockArgument) = EditBlock.validate(context, EditBlock.Input("Gun", 0, 0, addRocket.copy(arguments = arguments.toList())))
        assertNull(problemWith(lost, fuel), "One of two can be taken.")
        assertNull(problemWith(power, lost, fuel.copy(value = NumberValue.Fixed(9f))), "What is still there can be changed.")
        assertEquals(Rejection(LookupProblem.ACTOR_PROPERTY_MISSING, "Rocket", "power"), problemWith(BlockArgument.Number("power", NumberValue.Fixed(1f))), "A lost one can't be given another value.")
    }
}
