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

import com.pandulapeter.kubrikoCreator.actors.codegen.EventFunctions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BlockExtractionTest {
    private val number = { value: Float -> NumberValue.Fixed(value) }
    private val steps = PropertyDefinition.Number("steps")
    private val changeSteps = BlockDefinition.ChangeNumber("steps", number(1f))
    private val ifLit = BlockDefinition.If(ConditionDefinition.Toggle("isLit"))

    private fun frame(vararg blocks: BlockDefinition, locals: List<PropertyDefinition> = emptyList()) =
        EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList(), locals = locals)

    private val scope = BlockScope("Ball")

    private fun runOf(event: EventDefinition, indexes: IntRange = event.blocks.indices) =
        assertIs<BlockRun.Outcome.Found>(BlockRun.of(event, indexes, scope)).run

    private fun problemOf(event: EventDefinition, indexes: IntRange) =
        assertIs<BlockRun.Outcome.Refused>(BlockRun.of(event, indexes, scope)).problem

    @Test
    fun theFixedValuesOfBlocksAreCountedInOrder() {
        val values = listOf(BlockDefinition.SetNumber("speed", number(3f)), BlockDefinition.Stop(), BlockDefinition.SetText("label", TextValue.Fixed("Hi")), BlockDefinition.SetNumber("speed", NumberValue.Property("top"))).runValues()
        assertEquals(listOf(0 to BlockArgument.Number("", number(3f)), 2 to BlockArgument.Text("", TextValue.Fixed("Hi"))), values.map { it.blockIndex to it.value })
        assertEquals(listOf(0, 1), values.map { it.index })
    }

    @Test
    fun partOfASectionIsNoRun() {
        val event = frame(ifLit, BlockDefinition.Stop(), BlockDefinition.Else, BlockDefinition.RemoveSelf, BlockDefinition.End)
        assertEquals(BlockRun.Problem.PartOfSection, problemOf(event, 0..1))
        assertEquals(BlockRun.Problem.PartOfSection, problemOf(event, 1..2))
        assertEquals(1..1, runOf(event, 1..1).indexes)
        assertEquals(event.blocks, runOf(event).blocks)
        val unended = frame(BlockDefinition.Stop(), ifLit, BlockDefinition.RemoveSelf)
        assertEquals(1..2, runOf(unended, 1..2).indexes, "A section may run to the end of the Event.")
        assertEquals(BlockRun.Problem.PartOfSection, problemOf(unended, 0..1))
    }

    @Test
    fun whatOnlyTheEventCanDoIsNoRun() {
        assertEquals(BlockRun.Problem.RunsParentEvent, problemOf(frame(BlockDefinition.RunParentEvent), 0..0))
        assertEquals(BlockRun.Problem.Returns, problemOf(frame(BlockDefinition.Kotlin("if (isLit) return")), 0..0))
        assertEquals(1, runOf(frame(BlockDefinition.Kotlin("list.forEach { if (it) return@forEach }"))).blocks.size)
    }

    @Test
    fun rulesConditionsCheckedNowAndThenAndTheEventsOwnKotlinAreNoRun() {
        val switch = BlockDefinition.SwitchState("fleeing")
        assertEquals(BlockRun.Problem.Decides, problemOf(EventDefinition(EventType.DECIDE_STATE, blocks = listOf(ifLit, switch, BlockDefinition.End)), 0..2))
        assertEquals(1, runOf(frame(switch)).blocks.size)
        val seldom = BlockDefinition.If(ConditionDefinition.Toggle("isLit"), checkedEvery = number(1f))
        assertEquals(BlockRun.Problem.ChecksNowAndThen, problemOf(frame(seldom, switch, BlockDefinition.End), 0..2))
        assertEquals(BlockRun.Problem.NamesEventValue("deltaTimeInMilliseconds"), problemOf(frame(BlockDefinition.Kotlin("speed *= deltaTimeInMilliseconds / 1000f")), 0..0))
        val other = BlockDefinition.Kotlin("other.speed = 0f")
        assertEquals(BlockRun.Problem.NamesEventValue("other"), problemOf(frame(other), 0..0))
        val section = frame(BlockDefinition.WithActors("Ball"), other, BlockDefinition.End)
        assertEquals(3, runOf(section).blocks.size, "The section names the other Actor itself.")
        assertEquals(null, runOf(section).otherActorType)
        assertEquals("Ball", BlockRun.of(section, 1..1, BlockScope("Ball", actorTypeNames = listOf("Ball"))).let { assertIs<BlockRun.Outcome.Found>(it).run.otherActorType })
    }

    @Test
    fun everyValueAnEventsFunctionTakesIsKnown() {
        val taken = listOf(EventType.ADDED_TO_SCENE, EventType.EVERY_FRAME, EventType.EDGE_TOUCHED, EventType.LEFT_SCENE)
            .flatMap { type -> checkNotNull(EventFunctions.of(EventDefinition(type), scope)).signature.substringAfter('(').substringBefore(')').split(", ").map { it.substringBefore(':') } }
        assertEquals(EVENT_FUNCTION_VALUES, taken.toSet() + "other")
    }

    @Test
    fun theEventsOwnValuesMoveOrAreHandedOver() {
        val alone = runOf(frame(changeSteps, BlockDefinition.Stop(), locals = listOf(steps)), 0..0)
        assertEquals(listOf(steps) to emptyList(), alone.moved to alone.captured)
        val usesIt = BlockDefinition.SetNumber("speed", NumberValue.Property("steps"))
        val shared = runOf(frame(changeSteps, usesIt, locals = listOf(steps)), 1..1)
        assertEquals(emptyList<PropertyDefinition>() to listOf<PropertyDefinition>(steps), shared.moved to shared.captured)
        assertEquals(BlockRun.Problem.ChangesValue("steps"), problemOf(frame(changeSteps, usesIt, locals = listOf(steps)), 0..0))
        val repeated = frame(BlockDefinition.Repeat(number(3f)), changeSteps, BlockDefinition.End, locals = listOf(steps))
        assertEquals(BlockRun.Problem.KeepsValue("steps"), problemOf(repeated, 1..1), "What it counts goes on from one time to the next.")
        assertEquals(listOf<PropertyDefinition>(steps), runOf(repeated).moved)
    }

    @Test
    fun theValuesPickedBecomeParametersOfTheCustomBlockAndArgumentsOfItsCall() {
        val event = frame(BlockDefinition.SetNumber("speed", number(3f)), BlockDefinition.SetText("label", TextValue.Fixed("Hi")))
        val run = runOf(event)
        val extraction = BlockExtraction("hurry", run, mapOf(0 to "amount"))
        assertEquals(
            EventDefinition(
                EventType.CUSTOM_BLOCK,
                name = "hurry",
                parameters = listOf(PropertyDefinition.Number("amount", 3f)),
                blocks = listOf(BlockDefinition.SetNumber("speed", NumberValue.Property("amount")), BlockDefinition.SetText("label", TextValue.Fixed("Hi"))),
            ),
            extraction.customBlock,
        )
        assertEquals(BlockDefinition.CallBlock("hurry", arguments = listOf(BlockArgument.Number("amount", number(3f)))), extraction.callFor(run))
        val other = frame(BlockDefinition.SetNumber("speed", number(9f)), BlockDefinition.SetText("label", TextValue.Fixed("Hi")))
        assertEquals(BlockDefinition.CallBlock("hurry", arguments = listOf(BlockArgument.Number("amount", number(9f)))), extraction.callFor(runOf(other)))
        val different = frame(BlockDefinition.SetNumber("speed", number(3f)), BlockDefinition.SetText("label", TextValue.Fixed("Bye")))
        assertNull(extraction.callFor(runOf(different)))
        assertNull(extraction.callFor(runOf(frame(BlockDefinition.SetNumber("speed", NumberValue.Property("top")), other.blocks[1]))), "What isn't a fixed value there can't be told to be the same.")
    }

    @Test
    fun aPropertyCalledLikeAParameterIsNotTheParameter() {
        val event = frame(BlockDefinition.SetNumber("speed", number(3f)), BlockDefinition.Stop())
        val extraction = BlockExtraction("hurry", runOf(event), mapOf(0 to "amount"))
        assertNull(extraction.hidingParameter)
        assertNull(extraction.callFor(runOf(frame(BlockDefinition.SetNumber("speed", NumberValue.Property("amount")), BlockDefinition.Stop()))))
        val reading = frame(BlockDefinition.SetNumber("speed", number(3f)), BlockDefinition.SetNumber("top", NumberValue.Property("amount")))
        assertEquals("amount", BlockExtraction("hurry", runOf(reading), mapOf(0 to "amount")).hidingParameter)
        assertEquals("amount", BlockExtraction("hurry", runOf(frame(event.blocks[0], BlockDefinition.Kotlin("amount += 1f"))), mapOf(0 to "amount")).hidingParameter)
    }

    @Test
    fun oneParameterStandsForValuesThatAreTheSame() {
        fun event(first: Float, second: Float) = frame(BlockDefinition.SetNumber("speed", number(first)), BlockDefinition.SetNumber("top", number(second)))
        val names = mapOf(0 to "amount", 1 to "amount")
        val extraction = BlockExtraction("hurry", runOf(event(3f, 3f)), names)
        assertNull(extraction.clashingParameter)
        assertEquals(listOf<PropertyDefinition>(PropertyDefinition.Number("amount", 3f)), extraction.customBlock.parameters)
        assertNotNull(extraction.callFor(runOf(event(4f, 4f))))
        assertNull(extraction.callFor(runOf(event(4f, 5f))))
        assertEquals("amount", BlockExtraction("hurry", runOf(event(3f, 4f)), names).clashingParameter)
    }

    @Test
    fun theSameBlocksAreFoundOnceEach() {
        val stop = BlockDefinition.Stop()
        val event = frame(stop, stop, stop, BlockDefinition.RemoveSelf, stop, stop)
        val extraction = BlockExtraction("halt", runOf(frame(stop, stop)), emptyMap())
        assertEquals(listOf(0..1, 4..5), extraction.matchesIn(event, scope).map { it.indexes })
        assertEquals(listOf(4..5), extraction.matchesIn(event, scope, skipped = 1..2).map { it.indexes })
        val replaced = ActorTypeDefinition("Ball", events = listOf(event)).withRunsReplaced(0, extraction.matchesIn(event, scope), emptyList())
        assertEquals(listOf(BlockDefinition.CallBlock("halt"), stop, BlockDefinition.RemoveSelf, BlockDefinition.CallBlock("halt")), replaced.events.single().blocks)
    }
}
