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
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.runValues
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putProjectBlock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TurnIntoBlockTest {
    private val explosion = { size: Float -> listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Spark"), NumberValue.Fixed(size)), BlockDefinition.RemoveSelf) }
    private val size = mapOf(explosion(1f).runValues().first { it.value is BlockArgument.Number }.index to "size")
    private val spark = ActorTypeDefinition("Spark")
    private val enemy = ActorTypeDefinition("Enemy", properties = listOf(PropertyDefinition.Number("speed")))
    private val bat = ActorTypeDefinition("Bat", parent = "Enemy", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Stop()) + explosion(1f))))
    private val slime = ActorTypeDefinition("Slime", parent = "Enemy", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = explosion(2f) + explosion(3f))))
    private val rock = ActorTypeDefinition("Rock", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = explosion(4f))))

    private fun CommandContext.eventsOf(type: String) = requireType(type).events

    private suspend fun CommandContext.turned(input: TurnIntoBlock.Input) = assertRoundTrip(Invocation(TurnIntoBlock, input)) { model.typesWithStandIns }

    private fun CommandContext.rejectionOf(input: TurnIntoBlock.Input) = TurnIntoBlock.validate(this, input).also { assertEquals(it, TurnIntoBlock.preview(this, input).rejection) }

    private fun CommandContext.elsewhereCountOf(input: TurnIntoBlock.Input) = TurnIntoBlock.preview(this, input).also { assertNull(it.rejection) }.elsewhereCount

    private val explode = TurnIntoBlock.Input("Bat", 0, 1, 2, "explode", parameters = size)

    private fun call(size: Float) = BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("size", NumberValue.Fixed(size))))

    @Test
    fun theBlocksBecomeACustomBlockOfTheTypeItself() = runTest {
        val context = commandContext(spark, enemy, bat, slime, rock)
        assertEquals(0, context.elsewhereCountOf(explode), "The others can't call it.")
        context.turned(explode)
        val (added, custom) = context.eventsOf("Bat")
        assertEquals(listOf(BlockDefinition.Stop(), call(1f)), added.blocks)
        assertEquals(Triple("explode", listOf<PropertyDefinition>(PropertyDefinition.Number("size", 1f)), BlockDefinition.RemoveSelf), Triple(custom.name, custom.parameters, custom.blocks.last()))
        assertEquals(slime.events, context.eventsOf("Slime"))
    }

    @Test
    fun thePreviewHasTheCallAsItWillBeAndNoneOfWhatCantBeDone() = runTest {
        val context = commandContext(spark, enemy, bat)
        val preview = TurnIntoBlock.preview(context, explode.copy(owner = "Enemy"))
        assertEquals(call(1f), preview.call)
        assertEquals(CustomBlockSignature("Enemy", "explode", listOf(PropertyDefinition.Number("size", 1f)), description = null), preview.customBlock)
        val refused = TurnIntoBlock.preview(context, explode.copy(customBlock = "not a name"))
        assertEquals(null to null, refused.customBlock to refused.call)
    }

    @Test
    fun aValueKeptFromOneRepetitionToTheNextSaysToTakeTheSection() = runTest {
        val count = PropertyDefinition.Number("count")
        val counting = listOf(BlockDefinition.Repeat(NumberValue.Fixed(3f)), BlockDefinition.ChangeNumber("count", NumberValue.Fixed(1f)), BlockDefinition.End)
        val context = commandContext(ActorTypeDefinition("Rock", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, locals = listOf(count), blocks = counting))))
        assertEquals(Rejection(CommandProblem.BLOCKS_CHANGE_KEPT_VALUE, "count"), context.rejectionOf(TurnIntoBlock.Input("Rock", 0, 1, 1, "step")))
        assertNull(context.rejectionOf(TurnIntoBlock.Input("Rock", 0, 0, 3, "step")))
    }

    @Test
    fun aParentsCustomBlockTakesTheSameBlocksOfItsOtherChildrenToo() = runTest {
        val context = commandContext(spark, enemy, bat, slime, rock)
        val input = explode.copy(owner = "Enemy", replacesElsewhere = true)
        assertEquals(2, context.elsewhereCountOf(input))
        context.turned(input)
        assertEquals("explode", context.eventsOf("Enemy").single().name)
        assertEquals(listOf(BlockDefinition.Stop(), call(1f)), context.eventsOf("Bat").single().blocks)
        assertEquals(listOf<BlockDefinition>(call(2f), call(3f)), context.eventsOf("Slime").single().blocks)
        assertEquals(rock.events, context.eventsOf("Rock"))
    }

    @Test
    fun aSharedCustomBlockTakesThemInEveryActorType() = runTest {
        val context = commandContext(spark, enemy, bat, slime, rock)
        assertEquals(listOf("Bat", "Enemy", ProjectCustomBlocks.TYPE_NAME), TurnIntoBlock.ownersFor(context, "Bat"))
        context.turned(explode.copy(owner = ProjectCustomBlocks.TYPE_NAME, replacesElsewhere = true))
        assertEquals("explode", context.model.projectBlocks.single().name)
        assertEquals(listOf<BlockDefinition>(call(4f)), context.eventsOf("Rock").single().blocks)
        assertEquals(listOf<BlockDefinition>(call(2f), call(3f)), context.eventsOf("Slime").single().blocks)
    }

    @Test
    fun aSharedCustomBlocksParameterIsNeverTakenForAPropertyOfThatName() = runTest {
        val byItsSpeed = listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Spark"), NumberValue.Property("speed")), BlockDefinition.RemoveSelf)
        val swift = rock.copy(name = "Swift", properties = listOf(PropertyDefinition.Number("speed")), events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = byItsSpeed)))
        val comet = swift.copy(name = "Comet", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = explosion(1f) + byItsSpeed)))
        val context = commandContext(spark, enemy, bat, rock, swift, comet)
        val shared = TurnIntoBlock.Input("Rock", 0, 0, 2, "explode", owner = ProjectCustomBlocks.TYPE_NAME, parameters = size.mapValues { "speed" }, replacesElsewhere = true)
        assertEquals(Rejection(CommandProblem.PARAMETER_IS_PROPERTY, "Comet", "speed"), context.rejectionOf(shared.copy(actorType = "Comet", count = 4)))
        context.turned(shared)
        assertEquals(byItsSpeed, context.eventsOf("Swift").single().blocks)
        assertEquals(listOf<BlockDefinition>(BlockDefinition.CallBlock("explode", arguments = listOf(BlockArgument.Number("speed", NumberValue.Fixed(4f))))), context.eventsOf("Rock").single().blocks)
        assertEquals(byItsSpeed, context.eventsOf("Comet").single().blocks.takeLast(2))
    }

    @Test
    fun theOthersOfTheSameEventAreReplacedWhereverTheChosenOnesWere() = runTest {
        listOf(0, 2).forEach { index ->
            val context = commandContext(spark, enemy, bat, slime)
            context.turned(TurnIntoBlock.Input("Slime", 0, index, 2, "explode", parameters = size, replacesElsewhere = true))
            assertEquals(listOf<BlockDefinition>(call(2f), call(3f)), context.eventsOf("Slime").first().blocks, "From $index")
        }
    }

    @Test
    fun aManagerTypesBlocksStayItsOwn() = runTest {
        val game = ManagerTypeDefinition("Game", properties = listOf(PropertyDefinition.Number("score")), events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.SetNumber("score", NumberValue.Fixed(3f))))))
        val context = commandContext(game)
        assertEquals(listOf("Game"), TurnIntoBlock.ownersFor(context, "Game"))
        context.turned(TurnIntoBlock.Input("Game", 0, 0, 1, "restart"))
        assertEquals(listOf<BlockDefinition>(BlockDefinition.CallBlock("restart")), context.eventsOf("Game").first().blocks)
    }

    @Test
    fun whatTheNewOwnerDoesntHaveIsRefused() = runTest {
        val slow = bat.copy(properties = listOf(PropertyDefinition.Number("wings")), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetNumber("wings", NumberValue.Fixed(2f)), BlockDefinition.SetNumber("wings", NumberValue.Fixed(3f))))))
        val context = commandContext(spark, enemy, slow, rock)
        val input = TurnIntoBlock.Input("Bat", 0, 0, 2, "flap")
        assertNull(context.rejectionOf(input))
        assertNotNull(context.rejectionOf(input.copy(owner = "Enemy")), "Not every Enemy has wings.")
        assertEquals(Rejection(CommandProblem.CUSTOM_BLOCK_OUT_OF_REACH, "Rock", "Bat"), context.rejectionOf(input.copy(owner = "Rock")))
        assertEquals(Rejection(CommandProblem.PARAMETER_OF_DIFFERENT_VALUES, "amount"), context.rejectionOf(input.copy(parameters = mapOf(0 to "amount", 1 to "amount"))))
        assertEquals(Rejection(CommandProblem.PARAMETER_IS_PROPERTY, "Bat", "wings"), context.rejectionOf(input.copy(parameters = mapOf(0 to "wings"))))
        assertEquals(Rejection(CommandProblem.BLOCKS_NOTHING_TO_REPLACE), context.rejectionOf(input.copy(count = 0)))
        assertNotNull(context.rejectionOf(input.copy(count = 3)))
        assertNotNull(context.rejectionOf(input.copy(index = 2)))
        assertNotNull(context.rejectionOf(input.copy(customBlock = "not a name")))
    }

    @Test
    fun aNameTheFamilyHasIsRefused() = runTest {
        val taken = commandContext(spark, enemy, bat, slime.copy(events = slime.events + EventDefinition(EventType.CUSTOM_BLOCK, name = "explode")))
        assertEquals(Rejection(NameProblem.CUSTOM_BLOCK_TAKEN), taken.rejectionOf(explode))
    }

    @Test
    fun kotlinNamingWhatOnlyTheChildHasStaysInIt() = runTest {
        val flying = bat.copy(properties = listOf(PropertyDefinition.Number("wings")), events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Kotlin("wings = 2f"), BlockDefinition.Kotlin("speed = 2f")))))
        val context = commandContext(enemy, flying)
        val input = TurnIntoBlock.Input("Bat", 0, 0, 2, "flap")
        assertNull(context.rejectionOf(input))
        assertEquals(Rejection(CommandProblem.BLOCKS_NAME_MISSING_IN_OWNER, "wings", "Enemy"), context.rejectionOf(input.copy(owner = "Enemy")))
        assertNull(context.rejectionOf(input.copy(owner = "Enemy", index = 1, count = 1)))
    }

    @Test
    fun kotlinNamingATimerARoutineOrAStateStaysWithThem() = runTest {
        fun flying(code: String) = ActorTypeDefinition(
            name = "Bat",
            states = listOf("resting", "fleeing"),
            events = listOf(
                EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Kotlin(code))),
                EventDefinition(EventType.TIMER_FINISHED, timer = "spawn", blocks = listOf(BlockDefinition.RemoveSelf)),
                EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(BlockDefinition.Stop())),
            ),
        )
        val input = TurnIntoBlock.Input("Bat", 0, 0, 1, "act")
        mapOf(
            "spawnRemainingInMilliseconds = 0L" to "spawnRemainingInMilliseconds",
            "runPatrolRoutine()" to "runPatrolRoutine",
            "val isFleeing = 1 == STATE_FLEEING" to "STATE_FLEEING",
            "switchState(1)" to "switchState",
            "println(currentState)" to "currentState",
            "onEveryFrameWhileFleeing()" to "onEveryFrameWhileFleeing",
        ).forEach { (code, name) ->
            val context = commandContext(flying(code))
            assertNull(context.rejectionOf(input), code)
            assertEquals(Rejection(CommandProblem.BLOCKS_NAME_MISSING_IN_OWNER, name, ProjectCustomBlocks.TYPE_NAME), context.rejectionOf(input.copy(owner = ProjectCustomBlocks.TYPE_NAME)), code)
        }
        val local = commandContext(flying("val spawn = 3f\nval patrol = spawn"))
        assertNull(local.rejectionOf(input.copy(owner = ProjectCustomBlocks.TYPE_NAME)), "Only what is generated for them counts.")
    }

    @Test
    fun blocksThatWaitAreReplacedOnlyInOneRoutineOfAnActor() = runTest {
        val waiting = listOf(TimeBlock.Wait(NumberValue.Fixed(2f)), BlockDefinition.RemoveSelf)
        val routines = listOf("first", "second").map { EventDefinition(EventType.ROUTINE, routine = it, blocks = waiting + waiting) }
        val context = commandContext(enemy, bat.copy(events = routines), slime.copy(events = routines))
        val input = TurnIntoBlock.Input("Bat", 0, 0, 2, "vanish", owner = "Enemy", replacesElsewhere = true)
        context.turned(input)
        val calls = listOf<BlockDefinition>(BlockDefinition.CallBlock("vanish"), BlockDefinition.CallBlock("vanish"))
        listOf("Bat", "Slime").forEach { name -> assertEquals(listOf(calls, waiting + waiting), context.eventsOf(name).map { it.blocks }, name) }
    }

    @OptIn(EditorMutation::class)
    @Test
    fun blocksThatWaitBecomeASharedCustomBlockNoOtherSharedOneCalls() = runTest {
        val waiting = listOf(TimeBlock.Wait(NumberValue.Fixed(2f)), BlockDefinition.RemoveSelf)
        val routines = listOf("first", "second").map { EventDefinition(EventType.ROUTINE, routine = it, blocks = waiting + waiting) }
        val greeting = EventDefinition(EventType.CUSTOM_BLOCK, name = "greet", blocks = waiting)
        val context = commandContext(bat.copy(events = routines), ActorTypeDefinition("Ball", events = routines))
        context.blockTypes!!.putProjectBlock(greeting)
        context.turned(TurnIntoBlock.Input("Bat", 0, 0, 2, "vanish", owner = ProjectCustomBlocks.TYPE_NAME, replacesElsewhere = true))
        val calls = listOf<BlockDefinition>(BlockDefinition.CallBlock("vanish"), BlockDefinition.CallBlock("vanish"))
        listOf("Bat", "Ball").forEach { name -> assertEquals(listOf(calls, waiting + waiting), context.eventsOf(name).map { it.blocks }, name) }
        assertEquals(listOf(waiting, waiting), context.eventsOf(ProjectCustomBlocks.TYPE_NAME).map { it.blocks }, "Any Actor may run greet beside its routine.")
    }

    @Test
    fun blocksReachingTheOtherActorBecomeACustomBlockGivenIt() = runTest {
        val hit = listOf(BlockDefinition.ChangeNumber("speed", NumberValue.Fixed(-1f), manager = "Enemy"), BlockDefinition.RemoveSelf)
        val ball = ActorTypeDefinition("Ball", events = listOf("Enemy", "Bat").map { EventDefinition(EventType.COLLISION, otherActorType = it, blocks = hit) } + EventDefinition(EventType.COLLISION, blocks = listOf(BlockDefinition.RemoveOther)))
        val context = commandContext(enemy, bat, spark, ball)
        val input = TurnIntoBlock.Input("Ball", 0, 0, 2, "hit", replacesElsewhere = true)
        assertEquals(1, context.elsewhereCountOf(input), "A Bat is an Enemy.")
        context.turned(input)
        val events = context.eventsOf("Ball")
        assertEquals("Enemy", events.last().otherActorType)
        assertEquals(listOf(listOf<BlockDefinition>(BlockDefinition.CallBlock("hit"))).let { it + it }, events.take(2).map { it.blocks })
        assertEquals(Rejection(PlacementProblem.BLOCK_REMOVE_OTHER_WITHOUT_OTHER), context.rejectionOf(TurnIntoBlock.Input("Ball", 2, 0, 1, "drop")), "Any Actor is of no type to name.")
    }
}
