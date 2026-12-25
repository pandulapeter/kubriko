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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putProjectBlock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Custom Blocks that take time: where a Block that does, or a call of one, may go, and what one may have.
 */
class CustomBlockTakingTimeCommandsTest {
    private val walk = EventDefinition(EventType.CUSTOM_BLOCK, name = "walk", blocks = listOf(TimeBlock.Wait()))
    private val stroll = EventDefinition(EventType.CUSTOM_BLOCK, name = "stroll", blocks = listOf(BlockDefinition.Log("Hi")))
    private val patrol = EventDefinition(EventType.ROUTINE, routine = "patrol")
    private val everyFrame = EventDefinition(EventType.EVERY_FRAME)

    private fun guard(vararg events: EventDefinition) = ActorTypeDefinition("Guard", events = events.toList())

    private fun CommandContext.add(eventIndex: Int, block: BlockDefinition, type: String = "Guard") = Invocation(AddBlock, AddBlock.Input(type, eventIndex, block)).validate(this)

    @Test
    fun aCallOfOneThatTakesTimeWorksOnlyWhereSomethingWaitsForItOfItsOwnType() = runTest {
        val context = commandContext(guard(walk, patrol, everyFrame, EventDefinition(EventType.ROUTINE, routine = "scout", blocks = listOf(BlockDefinition.WithActors("Guard")))), ManagerTypeDefinition("Hud", events = listOf(walk.copy(name = "blink"), patrol)))
        assertNull(context.add(1, BlockDefinition.CallBlock("walk")))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE), context.add(2, BlockDefinition.CallBlock("walk")))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_AMONG_ACTORS), context.add(3, BlockDefinition.CallBlock("walk")))
        assertEquals(Rejection(PlacementProblem.CUSTOM_BLOCK_TAKES_TIME_ELSEWHERE), context.add(1, BlockDefinition.CallBlock("blink", manager = "Hud")))
        assertNull(context.add(1, BlockDefinition.CallBlock("blink"), type = "Hud"))
    }

    @Test
    fun aBlockThatTakesTimeIsRefusedInACustomBlockCalledWhereNothingWaitsEvenThroughAnother() = runTest {
        val callsStroll = everyFrame.copy(blocks = listOf(BlockDefinition.CallBlock("stroll")))
        val goesThrough = EventDefinition(EventType.CUSTOM_BLOCK, name = "amble", blocks = listOf(BlockDefinition.CallBlock("stroll")))
        val context = commandContext(guard(stroll, goesThrough, everyFrame.copy(blocks = listOf(BlockDefinition.CallBlock("amble")))))
        assertEquals(Rejection(PlacementProblem.CUSTOM_BLOCK_CALLED_WHERE_NOTHING_WAITS, "amble", "Guard", "Every frame"), context.add(0, TimeBlock.Wait()), "It names the custom Block the call is of.")
        assertNull(commandContext(guard(stroll, patrol.copy(blocks = listOf(BlockDefinition.CallBlock("stroll"))))).add(0, TimeBlock.Wait()), "A routine waits for it.")
        val callingStroll = commandContext(guard(stroll, walk, callsStroll))
        assertEquals(Rejection(PlacementProblem.CUSTOM_BLOCK_CALLED_WHERE_NOTHING_WAITS, "stroll", "Guard", "Every frame"), callingStroll.add(0, BlockDefinition.CallBlock("walk")), "A call of one that takes time makes it take time too.")
    }

    @Test
    fun oneWithAResultCantTakeTimeNorCanOneThatTakesTimeGetAResult() = runTest {
        val measure = EventDefinition(EventType.CUSTOM_BLOCK, name = "measure", result = CustomBlockResult.NUMBER)
        val context = commandContext(guard(measure, walk))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_IN_CUSTOM_BLOCK_WITH_RESULT), context.add(0, TimeBlock.Wait()))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_IN_CUSTOM_BLOCK_WITH_RESULT), context.add(0, BlockDefinition.CallBlock("walk")))
        val giving = Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input("Guard", "walk", result = SetCustomBlockDetails.ResultChoice.of(CustomBlockResult.NUMBER)))
        assertEquals(Rejection(CommandProblem.RESULT_OF_CUSTOM_BLOCK_TAKING_TIME, "walk"), giving.validate(context))
    }

    @Test
    fun oneThatTakesTimeHasLocalValuesButNeverRunsItsParents() = runTest {
        val withLocal = stroll.copy(locals = listOf(PropertyDefinition.Number("steps")))
        val context = commandContext(guard(walk, withLocal))
        assertNull(Invocation(SetLocalValue, SetLocalValue.Input("Guard", 0, value = PropertyDefinition.Number("steps"))).validate(context))
        assertNull(context.add(1, TimeBlock.Wait()))
        val parent = ActorTypeDefinition("Animal", events = listOf(walk))
        val child = ActorTypeDefinition("Cat", parent = "Animal", events = listOf(walk))
        assertEquals(Rejection(PlacementProblem.BLOCK_RUN_PARENT_EVENT_IN_CUSTOM_BLOCK_TAKING_TIME, "walk"), commandContext(parent, child).add(0, BlockDefinition.RunParentEvent, type = "Cat"))
    }

    @Test
    fun aCallLeftWhereNothingWaitsIsAMistakeTheProjectCheckFinds() = runTest {
        val context = commandContext(guard(walk, everyFrame.copy(blocks = listOf(BlockDefinition.CallBlock("walk")))))
        assertEquals(listOf(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE.english), context.projectMistakes().map { it.reason })
    }

    @Test
    fun whatStartsTakingTimeWithItCantRunItsParents() = runTest {
        val parent = ActorTypeDefinition("Animal", events = listOf(stroll))
        val child = ActorTypeDefinition("Cat", parent = "Animal", events = listOf(stroll.copy(blocks = listOf(BlockDefinition.RunParentEvent))))
        assertEquals(Rejection(PlacementProblem.BLOCK_RUN_PARENT_EVENT_IN_CUSTOM_BLOCK_TAKING_TIME, "stroll"), commandContext(parent, child).add(0, TimeBlock.Wait(), type = "Animal"))
        val amble = EventDefinition(EventType.CUSTOM_BLOCK, name = "amble", blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.CallBlock("stroll")))
        val ambling = ActorTypeDefinition("Cat", parent = "Animal", events = listOf(amble))
        assertEquals(Rejection(PlacementProblem.BLOCK_RUN_PARENT_EVENT_IN_CUSTOM_BLOCK_TAKING_TIME, "amble"), commandContext(parent.copy(events = listOf(stroll, amble.copy(blocks = emptyList()))), ambling).add(0, TimeBlock.Wait(), type = "Animal"))
    }

    @Test
    fun aManagerTypesCustomBlockCantStartTakingTimeWhileAnotherTypeCallsIt() = runTest {
        val flash = EventDefinition(EventType.CUSTOM_BLOCK, name = "flash")
        val callsFlash = patrol.copy(blocks = listOf(BlockDefinition.CallBlock("flash", manager = "Hud")))
        val context = commandContext(ManagerTypeDefinition("Hud", events = listOf(flash)), guard(callsFlash))
        assertEquals(
            Rejection(PlacementProblem.CUSTOM_BLOCK_TAKING_TIME_CALLED_BY_OTHER_TYPE, "flash", "Guard", "Routine patrol"),
            context.add(0, TimeBlock.Wait(), type = "Hud"),
        )
    }

    @Test
    fun aCustomBlockCantStartTakingTimeWhileKotlinCallsIt() = runTest {
        val flash = EventDefinition(EventType.CUSTOM_BLOCK, name = "flash")
        val callsFlash = everyFrame.copy(blocks = listOf(BlockDefinition.Kotlin("hudManager.flash()")))
        val context = commandContext(ManagerTypeDefinition("Hud", events = listOf(flash)), guard(callsFlash))
        assertEquals(Rejection(PlacementProblem.CUSTOM_BLOCK_TAKING_TIME_CALLED_IN_KOTLIN, "flash", "Guard"), context.add(0, TimeBlock.Wait(), type = "Hud"))
        val ownKotlin = commandContext(guard(stroll, everyFrame.copy(blocks = listOf(BlockDefinition.Kotlin("stroll()")))))
        assertEquals(Rejection(PlacementProblem.CUSTOM_BLOCK_TAKING_TIME_CALLED_IN_KOTLIN, "stroll", "Guard"), ownKotlin.add(0, TimeBlock.Wait()))
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aSharedCustomBlockTakesTimeOnlyWhereEveryTypeCallingItWaits() = runTest {
        val shared = ProjectCustomBlocks.TYPE_NAME
        val callsStroll = listOf(BlockDefinition.CallBlock("stroll"))
        fun contextWith(vararg types: BlockTypeDefinition, others: List<EventDefinition> = emptyList()) = commandContext(*types).also { context -> (listOf(stroll) + others).forEach { context.blockTypes!!.putProjectBlock(it) } }

        assertNull(contextWith(guard(patrol.copy(blocks = callsStroll))).add(0, TimeBlock.Wait(), type = shared))
        assertEquals(
            Rejection(PlacementProblem.CUSTOM_BLOCK_CALLED_WHERE_NOTHING_WAITS, "stroll", "Guard", "Every frame"),
            contextWith(guard(everyFrame.copy(blocks = callsStroll))).add(0, TimeBlock.Wait(), type = shared),
        )
        val ambling = EventDefinition(EventType.CUSTOM_BLOCK, name = "amble", blocks = callsStroll)
        assertEquals(
            Rejection(PlacementProblem.CUSTOM_BLOCK_CALLED_WHERE_NOTHING_WAITS, "amble", "Guard", "Every frame"),
            contextWith(guard(ambling, everyFrame.copy(blocks = listOf(BlockDefinition.CallBlock("amble"))))).add(0, TimeBlock.Wait(), type = shared),
            "Through a type's own custom Block.",
        )
        assertEquals(
            Rejection(PlacementProblem.CUSTOM_BLOCK_CALLED_WHERE_NOTHING_WAITS, "amble", "Guard", "Every frame"),
            contextWith(guard(everyFrame.copy(blocks = listOf(BlockDefinition.CallBlock("amble")))), others = listOf(ambling)).add(0, TimeBlock.Wait(), type = shared),
            "Through another shared one.",
        )
        assertEquals(
            Rejection(PlacementProblem.CUSTOM_BLOCK_TAKING_TIME_CALLED_IN_KOTLIN, "stroll", "Guard"),
            contextWith(guard(everyFrame.copy(blocks = listOf(BlockDefinition.Kotlin("stroll()"))))).add(0, TimeBlock.Wait(), type = shared),
        )
        assertEquals(
            Rejection(PlacementProblem.CUSTOM_BLOCK_TAKING_TIME_CALLED_IN_KOTLIN, "stroll", shared),
            contextWith(guard(), others = listOf(ambling.copy(blocks = listOf(BlockDefinition.Kotlin("stroll()"))))).add(0, TimeBlock.Wait(), type = shared),
        )
        val bat = ActorTypeDefinition("Bat", events = listOf(ambling, everyFrame.copy(blocks = listOf(BlockDefinition.Kotlin("amble()")))))
        assertEquals(
            Rejection(PlacementProblem.CUSTOM_BLOCK_TAKING_TIME_CALLED_IN_KOTLIN, "amble", "Bat"),
            contextWith(guard(ambling), bat).add(0, TimeBlock.Wait(), type = shared),
            "Each family's of one name is its own.",
        )
        val ownOfTheName = ManagerTypeDefinition("Hud", events = listOf(stroll, everyFrame.copy(blocks = callsStroll)))
        assertNull(contextWith(ownOfTheName).add(0, TimeBlock.Wait(), type = shared), "A Manager type's of the same name is another one.")
    }

    @OptIn(EditorMutation::class)
    @Test
    fun writingWhatTakesTimeIntoACustomBlockIsRefusedWhereNothingWaitsForIt() = runTest {
        val callsStroll = everyFrame.copy(blocks = listOf(BlockDefinition.CallBlock("stroll")))
        fun CommandContext.write(type: String) = InsertWritten.validate(this, InsertWritten.Input(type, 0, 0, listOf(TimeBlock.Wait())))
        val problem = Rejection(PlacementProblem.CUSTOM_BLOCK_CALLED_WHERE_NOTHING_WAITS, "stroll", "Guard", "Every frame")
        assertEquals(problem, commandContext(guard(stroll, callsStroll)).write("Guard"))
        val context = commandContext(guard(callsStroll))
        context.blockTypes!!.putProjectBlock(stroll)
        assertEquals(problem, context.write(ProjectCustomBlocks.TYPE_NAME))
        assertNull(commandContext(guard(stroll, patrol.copy(blocks = callsStroll.blocks))).write("Guard"))
        assertNull(commandContext(guard(walk, callsStroll)).write("Guard"), "It takes time already.")
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aSharedCustomBlockThatTakesTimeIsWaitedForByEveryActorType() = runTest {
        val context = commandContext(guard(patrol, everyFrame, stroll), ManagerTypeDefinition("Hud", events = listOf(everyFrame, walk.copy(blocks = emptyList()))))
        context.blockTypes!!.putProjectBlock(walk)
        assertNull(context.add(0, BlockDefinition.CallBlock("walk")))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE), context.add(1, BlockDefinition.CallBlock("walk")))
        assertNull(context.add(2, BlockDefinition.CallBlock("walk")), "Nothing calls it, so it can start taking time.")
        assertNull(context.add(0, BlockDefinition.CallBlock("walk"), type = "Hud"), "Its own takes no time.")
        val giving = Invocation(SetCustomBlockDetails, SetCustomBlockDetails.Input(ProjectCustomBlocks.TYPE_NAME, "walk", result = SetCustomBlockDetails.ResultChoice.of(CustomBlockResult.NUMBER)))
        assertEquals(Rejection(CommandProblem.RESULT_OF_CUSTOM_BLOCK_TAKING_TIME, "walk"), giving.validate(context))
    }

    @Test
    fun aHandWrittenFunctionThatTakesTimeIsWaitedForAsACustomBlockThatDoes() {
        val drift = KotlinWord("game.drift", receiver = null, path = "Words.kt", parameters = emptyList(), sentence = "Drift", step = "drifting")
        val callsDrift = BlockDefinition.CallBlock("game.drift")
        val glide = EventDefinition(EventType.CUSTOM_BLOCK, name = "glide")
        val callsGlide = everyFrame.copy(blocks = listOf(BlockDefinition.CallBlock("glide")))
        val type = guard(glide, patrol, callsGlide)
        val scope = BlockScope.of(type, listOf(type), words = listOf(drift))
        fun problem(event: EventDefinition) = validateTakingTime(callsDrift, event, scope.forEvent(event))
        assertNull(problem(patrol))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE), problem(everyFrame))
        assertEquals(Rejection(PlacementProblem.CUSTOM_BLOCK_CALLED_WHERE_NOTHING_WAITS, "glide", "Guard", "Every frame"), problem(glide))
    }
}
