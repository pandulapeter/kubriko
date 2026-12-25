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
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PutBlocksBackTest {
    private val hurry = EventDefinition(
        EventType.CUSTOM_BLOCK,
        name = "hurry",
        parameters = listOf(PropertyDefinition.Number("amount")),
        blocks = listOf(BlockDefinition.SetNumber("speed", NumberValue.Property("amount"))),
    )
    private val call = { value: Float -> BlockDefinition.CallBlock("hurry", arguments = listOf(BlockArgument.Number("amount", NumberValue.Fixed(value)))) }
    private val enemy = ActorTypeDefinition("Enemy", properties = listOf(PropertyDefinition.Number("speed")), events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(call(1f), call(2f))), hurry))
    private val bat = ActorTypeDefinition("Bat", parent = "Enemy", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Stop(), call(3f)))))

    private fun set(value: Float) = BlockDefinition.SetNumber("speed", NumberValue.Fixed(value))

    private fun CommandContext.eventsOf(type: String) = requireType(type).events

    private suspend fun CommandContext.putBack(input: PutBlocksBack.Input) = assertRoundTrip(Invocation(PutBlocksBack, input)) { model.typesWithStandIns }

    private fun CommandContext.rejectionOf(type: String, eventIndex: Int = 0, blockIndex: Int = 0, everywhere: Boolean = false) = PutBlocksBack.validate(this, PutBlocksBack.Input(type, eventIndex, blockIndex, everywhere))

    @Test
    fun oneCallIsReplacedByTheBlocks() = runTest {
        val context = commandContext(enemy, bat)
        context.putBack(PutBlocksBack.Input("Bat", 0, 1))
        assertEquals(listOf(BlockDefinition.Stop(), set(3f)), context.eventsOf("Bat").single().blocks)
        assertEquals(enemy.events, context.eventsOf("Enemy"))
    }

    @Test
    fun everyCallIsReplacedAndTheCustomBlockGoes() = runTest {
        val context = commandContext(enemy, bat)
        context.putBack(PutBlocksBack.Input("Bat", 0, 1, everywhere = true))
        assertEquals(listOf(BlockDefinition.Stop(), set(3f)), context.eventsOf("Bat").single().blocks)
        assertEquals(listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf<BlockDefinition>(set(1f), set(2f)))), context.eventsOf("Enemy"))
    }

    @Test
    fun theCallsItWouldReplaceEverywhereAreCounted() = runTest {
        val context = commandContext(enemy, bat)
        assertEquals(3, PutBlocksBack.placeCount(context, PutBlocksBack.Input("Bat", 0, 1)))
        assertEquals(0, PutBlocksBack.placeCount(context, PutBlocksBack.Input("Bat", 0, 0)), "It is no call.")
        assertEquals(0, PutBlocksBack.placeCount(context, PutBlocksBack.Input("Bat", 0, 7)))
    }

    @Test
    fun aCustomBlockKotlinCallsStays() = runTest {
        val calling = ActorTypeDefinition("Slime", parent = "Enemy", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Kotlin("hurry(2f)")))))
        val context = commandContext(enemy, bat, calling)
        context.putBack(PutBlocksBack.Input("Bat", 0, 1, everywhere = true))
        assertEquals(hurry, context.eventsOf("Enemy")[1])
    }

    @Test
    fun turningIntoABlockAndBackLeavesTheBlocksAsTheyWere() = runTest {
        val before = ActorTypeDefinition("Rock", properties = listOf(PropertyDefinition.Number("speed"), PropertyDefinition.Toggle("isLit")), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.Toggle("isLit")), set(4f), BlockDefinition.End, BlockDefinition.Stop()))))
        val context = commandContext(before)
        TurnIntoBlock.apply(context, TurnIntoBlock.Input("Rock", 0, 0, 3, "race", parameters = mapOf(0 to "amount")))
        PutBlocksBack.apply(context, PutBlocksBack.Input("Rock", 0, 0, everywhere = true))
        assertEquals(before, context.requireType("Rock"))
    }

    @Test
    fun aBeatKeepsAllItSaysThroughTurningItsBlocksIntoABlockAndBack() = runTest {
        val beat = EventDefinition(
            EventType.BEAT,
            name = "TheSmithNeedsOre",
            description = "The smith asks for ore",
            journal = "Find {coins} coins.",
            page = "story/the-smith",
            startingFacts = listOf(PropertyDefinition.Number("coins", 3f)),
            startingScene = "market",
            locals = listOf(PropertyDefinition.Number("found")),
            blocks = listOf(BlockDefinition.SetNumber("coins", NumberValue.Fixed(1f)), BlockDefinition.SetNumber("found", NumberValue.Fixed(2f)), BlockDefinition.Log("Ore")),
        )
        val story = ManagerTypeDefinition("Story", properties = listOf(PropertyDefinition.Number("coins")), events = listOf(beat, beat.copy(name = "TheEnd")))
        val context = commandContext(story)
        TurnIntoBlock.apply(context, TurnIntoBlock.Input("Story", 0, 0, 3, "pay", replacesElsewhere = true))
        val turned = context.eventsOf("Story")
        assertEquals(story.events.map { it.copy(locals = emptyList(), blocks = listOf(BlockDefinition.CallBlock("pay"))) }, turned.take(2), "The local value moves into the custom Block.")
        PutBlocksBack.apply(context, PutBlocksBack.Input("Story", 1, 0, everywhere = true))
        assertEquals<Any>(story, context.requireType("Story"))
    }

    @Test
    fun whatCantBePutBackSaysWhy() = runTest {
        val game = ManagerTypeDefinition("Game", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "restart")))
        val rock = ActorTypeDefinition("Rock", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Stop(), BlockDefinition.CallBlock("restart", manager = "Game")))))
        val context = commandContext(enemy, bat.copy(events = bat.events + hurry), game, rock)
        assertEquals(Rejection(CommandProblem.BLOCK_NOT_A_CALL), context.rejectionOf("Rock"))
        assertEquals(Rejection(CommandProblem.BLOCKS_BACK_FROM_ANOTHER_TYPE, "restart", "Game"), context.rejectionOf("Rock", blockIndex = 1))
        assertEquals(Rejection(CommandProblem.BLOCKS_BACK_FROM_REPLACED, "hurry", "Bat"), context.rejectionOf("Enemy"))
        val returning = commandContext(enemy.copy(events = listOf(enemy.events[0], hurry.copy(blocks = listOf(BlockDefinition.Kotlin("return"))))))
        assertEquals(Rejection(CommandProblem.BLOCKS_BACK_NOT_THE_SAME, "hurry"), returning.rejectionOf("Enemy"))
    }

    @Test
    fun aManagersCustomBlockIsPutBackOnlyInItAndStaysWhileAnotherTypeCallsIt() = runTest {
        val score = listOf(PropertyDefinition.Number("score"))
        val zero = BlockDefinition.SetNumber("score", NumberValue.Fixed(0f))
        val restart = EventDefinition(EventType.CUSTOM_BLOCK, name = "restart", blocks = listOf(zero))
        val started = EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.CallBlock("restart")))
        val game = ManagerTypeDefinition("Game", properties = score, events = listOf(started, restart))
        val rock = ActorTypeDefinition("Rock", properties = score, events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.CallBlock("restart", manager = "Game")))))
        val context = commandContext(game, rock)
        context.putBack(PutBlocksBack.Input("Game", 0, 0, everywhere = true))
        assertEquals(listOf(listOf<BlockDefinition>(zero), restart.blocks), context.eventsOf("Game").map { it.blocks })
        assertEquals(rock.events, context.eventsOf("Rock"))
    }
}
