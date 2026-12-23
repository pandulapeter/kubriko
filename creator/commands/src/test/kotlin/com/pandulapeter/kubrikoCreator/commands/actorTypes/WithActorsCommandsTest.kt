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
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.customEvents.SetCustomEventDetails
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(EditorMutation::class)
class WithActorsCommandsTest {
    private val withEnemies = BlockDefinition.WithActors("Enemy")
    private val hurt = BlockDefinition.ChangeNumber("hp", by = NumberValue.Fixed(-1f), manager = "Enemy")
    private val enemy = ActorTypeDefinition("Enemy", properties = listOf(PropertyDefinition.Number("hp", 3f)))
    private val boss = ActorTypeDefinition("Boss", parent = "Enemy", properties = listOf(PropertyDefinition.Number("rage")))
    private val game = ManagerTypeDefinition("Game", properties = listOf(PropertyDefinition.Number("score")), events = listOf(EventDefinition(EventType.EVERY_FRAME)))

    private fun TestScope.context(vararg blocks: BlockDefinition, event: EventDefinition = EventDefinition(EventType.EVERY_FRAME)): CommandContext =
        commandContext(ActorTypeDefinition("Bomb", events = listOf(event.copy(blocks = blocks.toList()))), enemy, boss, game, ActorTypeDefinition("Wall"))

    private fun CommandContext.bombBlocks() = blockTypes!!["Bomb"]!!.events.first().blocks

    @Test
    fun aBlockIsValidatedWhereItGoes() = runTest {
        val context = context(withEnemies, BlockDefinition.End)
        assertNull(AddBlock.validate(context, AddBlock.Input("Bomb", 0, BlockDefinition.RemoveOther, index = 1)))
        assertNull(AddBlock.validate(context, AddBlock.Input("Bomb", 0, hurt, index = 1)))
        assertNull(AddBlock.validate(context, AddBlock.Input("Bomb", 0, BlockDefinition.ChangeNumber("rage", manager = "Boss"), index = 1)), "An Enemy may be a Boss.")
        assertEquals(Rejection(PlacementProblem.BLOCK_REMOVE_OTHER_WITHOUT_OTHER), AddBlock.validate(context, AddBlock.Input("Bomb", 0, BlockDefinition.RemoveOther)))
        assertEquals(Rejection(PlacementProblem.OTHER_PROPERTY_WITHOUT_OTHER, "Enemy"), AddBlock.validate(context, AddBlock.Input("Bomb", 0, hurt)))
        val ofWalls = context(BlockDefinition.WithActors("Wall"), BlockDefinition.End)
        assertEquals(Rejection(PlacementProblem.OTHER_PROPERTY_OF_OTHER_TYPE, "Enemy", "Wall"), AddBlock.validate(ofWalls, AddBlock.Input("Bomb", 0, hurt, index = 1)))
        assertNull(ReplaceBlocks.validate(context, ReplaceBlocks.Input("Bomb", 0, 2, blocks = listOf(withEnemies, hurt, BlockDefinition.End))))
    }

    @Test
    fun aBlockActsOnTheOtherActorOnlyWhereThereIsOne() = runTest {
        val context = context(withEnemies, BlockDefinition.End)
        val stopOther = BlockDefinition.Stop(onOther = true)
        assertNull(AddBlock.validate(context, AddBlock.Input("Bomb", 0, stopOther, index = 1)))
        assertEquals(Rejection(PlacementProblem.BLOCK_ON_OTHER_WITHOUT_OTHER), AddBlock.validate(context, AddBlock.Input("Bomb", 0, stopOther)))
        assertNull(ReplaceBlocks.validate(context, ReplaceBlocks.Input("Game", 0, 0, blocks = listOf(withEnemies, stopOther, BlockDefinition.End))))
        assertEquals(
            Rejection(PlacementProblem.BLOCK_MOVEMENT_IN_MANAGER_TYPE),
            ReplaceBlocks.validate(context, ReplaceBlocks.Input("Game", 0, 0, blocks = listOf(withEnemies, BlockDefinition.Stop(), BlockDefinition.End))),
        )
    }

    @Test
    fun onlyAnActorHasANearestOne() = runTest {
        val context = context()
        assertEquals(Rejection(PlacementProblem.WITH_NEAREST_IN_MANAGER_TYPE), AddBlock.validate(context, AddBlock.Input("Game", 0, withEnemies.copy(which = WhichActors.NEAREST))))
        assertNull(AddBlock.validate(context, AddBlock.Input("Game", 0, withEnemies.copy(which = WhichActors.RANDOM))))
        assertNull(AddBlock.validate(context, AddBlock.Input("Bomb", 0, withEnemies.copy(which = WhichActors.NEAREST))))
    }

    @Test
    fun renamingAPropertyReachesWhereItIsTheOtherActors() = runTest {
        val context = context(withEnemies, hurt, BlockDefinition.If(ConditionDefinition.Number("hp", manager = "Boss")), BlockDefinition.Log("{Enemy.hp}"), BlockDefinition.End, BlockDefinition.End)
        val renamed = context.assertRoundTrip(Invocation(EditProperty, EditProperty.Input("Enemy", "hp", PropertyDefinition.Number("health", 3f)))) { context.bombBlocks() }
        assertEquals(
            listOf(withEnemies, hurt.copy(property = "health"), BlockDefinition.If(ConditionDefinition.Number("health", manager = "Boss")), BlockDefinition.Log("{Enemy.health}"), BlockDefinition.End, BlockDefinition.End),
            renamed,
        )
    }

    @Test
    fun renamingAPropertyReachesKotlinBlocksWhoseOtherActorHasIt() = runTest {
        fun kotlin(property: String) = BlockDefinition.Kotlin("println(other.$property)")
        val withWalls = BlockDefinition.WithActors("Wall")
        val context = context(withEnemies, kotlin("hp"), BlockDefinition.End, BlockDefinition.WithActors("Boss"), kotlin("hp"), BlockDefinition.End, withWalls, kotlin("hp"), BlockDefinition.End)
        val usages = context.usagesOf(RelationSubject.Property("Enemy", "hp"))
        assertEquals(listOf("Bomb#0.1", "Bomb#0.4"), usages.map { it.place.toString() })
        val ownKotlin = commandContext(enemy.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("this.hp = 1f"))))))
        assertEquals(listOf("Enemy#0.0"), ownKotlin.usagesOf(RelationSubject.Property("Enemy", "hp")).map { it.place.toString() })
        val renamed = context.assertRoundTrip(Invocation(EditProperty, EditProperty.Input("Enemy", "hp", PropertyDefinition.Number("health", 3f)))) { context.bombBlocks() }
        assertEquals(listOf(kotlin("health"), kotlin("health"), kotlin("hp")), renamed.filterIsInstance<BlockDefinition.Kotlin>())
    }

    @Test
    fun deletingItsActorTypeRemovesTheSection() = runTest {
        val context = context(BlockDefinition.Stop(), BlockDefinition.WithActors("Wall"), BlockDefinition.RemoveOther, BlockDefinition.End, BlockDefinition.Stop())
        assertEquals(listOf<BlockDefinition>(BlockDefinition.Stop(), BlockDefinition.Stop()), context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Wall"))) { context.bombBlocks() })
    }

    @Test
    fun aCustomEventKeepsTellingWhoSentItWhileAReceiverReachesTheSender() = runTest {
        val input = SetCustomEventDetails.Input("Hit", hasSender = false)
        val receives = EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit")
        suspend fun problemWith(vararg blocks: BlockDefinition) = context(*blocks, event = receives).let { context ->
            context.blockTypes!!.putCustomEvent(CustomEventDefinition("Hit", hasSender = true))
            SetCustomEventDetails.validate(context, input)
        }
        val used = Rejection(CommandProblem.CUSTOM_EVENT_SENDER_USED, "Bomb", "Hit")
        assertEquals(used, problemWith(BlockDefinition.RemoveOther))
        assertEquals(used, problemWith(hurt))
        assertEquals(used, problemWith(BlockDefinition.SendEvent("Hit", EventReceivers.OTHER)))
        assertNull(problemWith(withEnemies, BlockDefinition.RemoveOther, hurt, BlockDefinition.End), "The other Actor of a section isn't the sender.")
    }
}
