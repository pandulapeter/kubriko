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

class CallInliningTest {
    private val call = { value: NumberValue -> BlockDefinition.CallBlock("hurry", arguments = listOf(BlockArgument.Number("amount", value))) }
    private val hurry = EventDefinition(
        EventType.CUSTOM_BLOCK,
        name = "hurry",
        parameters = listOf(PropertyDefinition.Number("amount")),
        blocks = listOf(BlockDefinition.SetNumber("speed", NumberValue.Property("amount"))),
    )

    private fun frame(vararg blocks: BlockDefinition, locals: List<PropertyDefinition> = emptyList()) = EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList(), locals = locals)

    private fun putBack(event: EventDefinition, index: Int, customBlock: EventDefinition = hurry, taken: List<String> = listOf("speed", "top")) =
        event.withBlocksOfCall(index, customBlock, BlockScope("Ball"), taken)

    private fun done(event: EventDefinition, index: Int, customBlock: EventDefinition = hurry, taken: List<String> = listOf("speed", "top")) = assertIs<CallInlining.Done>(putBack(event, index, customBlock, taken))

    @Test
    fun aFixedValueAndAValueOfTheEventsOwnAreReadWhereTheParameterWas() {
        val fixed = done(frame(BlockDefinition.Stop(), call(NumberValue.Fixed(4f)), BlockDefinition.RemoveSelf), 1)
        assertEquals(listOf(BlockDefinition.Stop(), BlockDefinition.SetNumber("speed", NumberValue.Fixed(4f)), BlockDefinition.RemoveSelf), fixed.event.blocks)
        assertEquals(1..1, fixed.range)
        val steps = PropertyDefinition.Number("steps")
        val own = done(frame(call(NumberValue.Property("steps")), locals = listOf(steps)), 0).event
        assertEquals(listOf<BlockDefinition>(BlockDefinition.SetNumber("speed", NumberValue.Property("steps"))) to listOf<PropertyDefinition>(steps), own.blocks to own.locals)
    }

    @Test
    fun aValueWorkedOutIsWorkedOutOnceBefore() {
        val random = NumberValue.Random(1f, 2f)
        val event = done(frame(call(random)), 0).event
        assertEquals(listOf(BlockDefinition.SetNumber("amount", random), BlockDefinition.SetNumber("speed", NumberValue.Property("amount"))), event.blocks)
        assertEquals(listOf<PropertyDefinition>(PropertyDefinition.Number("amount")), event.locals)
        assertEquals("amount2", done(frame(call(random)), 0, taken = listOf("speed", "amount")).event.locals.single().name)
        val property = done(frame(call(NumberValue.Property("top"))), 0).event
        assertEquals(BlockDefinition.SetNumber("amount", NumberValue.Property("top")), property.blocks.first(), "The Blocks may change the Property before they read it.")
    }

    @Test
    fun aParameterTheBlocksDontUseAndOneLeftToItsOwnValueNeedNothing() {
        val unused = hurry.copy(blocks = listOf(BlockDefinition.Stop()))
        assertEquals(frame(BlockDefinition.Stop()), done(frame(call(NumberValue.Property("top"))), 0, unused).event)
        val starting = hurry.copy(parameters = listOf(PropertyDefinition.Number("amount", 7f)))
        assertEquals(frame(BlockDefinition.SetNumber("speed", NumberValue.Fixed(7f))), done(frame(BlockDefinition.CallBlock("hurry")), 0, starting).event)
    }

    @Test
    fun theCustomBlocksOwnValuesStartAgainWhereTheBlocksRunSeveralTimes() {
        val counting = EventDefinition(EventType.CUSTOM_BLOCK, name = "hurry", locals = listOf(PropertyDefinition.Number("count", 5f)), blocks = listOf(BlockDefinition.ChangeNumber("count", NumberValue.Fixed(1f))))
        val once = done(frame(BlockDefinition.CallBlock("hurry")), 0, counting).event
        assertEquals(counting.blocks to counting.locals, once.blocks to once.locals)
        val repeated = done(frame(BlockDefinition.Repeat(NumberValue.Fixed(2f)), BlockDefinition.CallBlock("hurry"), BlockDefinition.End), 1, counting).event
        assertEquals(listOf(BlockDefinition.Repeat(NumberValue.Fixed(2f)), BlockDefinition.SetNumber("count", NumberValue.Fixed(5f)), counting.blocks.single(), BlockDefinition.End), repeated.blocks)
    }

    @Test
    fun aSectionLeftOpenIsEnded() {
        val open = EventDefinition(EventType.CUSTOM_BLOCK, name = "hurry", blocks = listOf(BlockDefinition.If(ConditionDefinition.Toggle("isLit")), BlockDefinition.Stop()))
        val outcome = done(frame(BlockDefinition.CallBlock("hurry"), BlockDefinition.RemoveSelf), 0, open)
        assertEquals(open.blocks + BlockDefinition.End + BlockDefinition.RemoveSelf, outcome.event.blocks)
        assertEquals(0..2, outcome.range)
    }

    @Test
    fun whatOnlyACustomBlockCanDoIsRefused() {
        fun problemOf(customBlock: EventDefinition, block: BlockDefinition = BlockDefinition.CallBlock("hurry")) = assertIs<CallInlining.Refused>(putBack(frame(block), 0, customBlock)).problem
        val empty = EventDefinition(EventType.CUSTOM_BLOCK, name = "hurry")
        assertEquals(CallInlining.Problem.OnlyInCustomBlock, problemOf(empty.copy(kotlinBody = true)))
        assertEquals(CallInlining.Problem.OnlyInCustomBlock, problemOf(empty.copy(result = CustomBlockResult.NUMBER, blocks = listOf(BlockDefinition.ResultNumber()))))
        assertEquals(CallInlining.Problem.OnlyInCustomBlock, problemOf(empty.copy(blocks = listOf(BlockDefinition.Kotlin("return")))))
        val painting = EventDefinition(EventType.CUSTOM_BLOCK, name = "hurry", parameters = listOf(PropertyDefinition.Color("tint")), blocks = listOf(BlockDefinition.SetColor(listOf(ColorValue.Property("tint")))))
        assertEquals(CallInlining.Problem.Parameter("tint"), problemOf(painting, BlockDefinition.CallBlock("hurry", arguments = listOf(BlockArgument.Color("tint", ColorValue.Property("skin"))))))
    }

    @Test
    fun aParameterShownInATextIsKeptAsAValue() {
        val telling = hurry.copy(blocks = listOf(BlockDefinition.Log("Speed {amount}")))
        val event = done(frame(call(NumberValue.Fixed(4f))), 0, telling).event
        assertEquals(listOf(BlockDefinition.SetNumber("amount", NumberValue.Fixed(4f)), BlockDefinition.Log("Speed {amount}")), event.blocks)
        assertEquals(listOf<PropertyDefinition>(PropertyDefinition.Number("amount")), event.locals)
    }

    @Test
    fun aConditionIsStillCheckedEachTime() {
        val checking = EventDefinition(EventType.CUSTOM_BLOCK, name = "hurry", blocks = listOf(BlockDefinition.If(ConditionDefinition.Toggle("isLit"), checkedEvery = NumberValue.Fixed(2f)), BlockDefinition.End))
        assertEquals(listOf(BlockDefinition.If(ConditionDefinition.Toggle("isLit")), BlockDefinition.End), done(frame(BlockDefinition.CallBlock("hurry")), 0, checking).event.blocks)
    }

    @Test
    fun anEndWithoutASectionEndsNoneOfTheEvents() {
        val stray = EventDefinition(EventType.CUSTOM_BLOCK, name = "hurry", blocks = listOf(BlockDefinition.End, BlockDefinition.Stop()))
        val section = BlockDefinition.If(ConditionDefinition.Toggle("isLit"))
        val event = done(frame(section, BlockDefinition.CallBlock("hurry"), BlockDefinition.End), 1, stray).event
        assertEquals(listOf(section, BlockDefinition.Stop(), BlockDefinition.End), event.blocks)
    }

    @Test
    fun aCallGivenToAParameterNobodyReadsStillRuns() {
        val unused = hurry.copy(blocks = listOf(BlockDefinition.Stop()))
        val next = NumberValue.Result("nextId")
        assertEquals(listOf(BlockDefinition.SetNumber("amount", next), BlockDefinition.Stop()), done(frame(call(next)), 0, unused).event.blocks)
    }

    @Test
    fun switchingStatesIsNoRuleOnceItWasInACustomBlock() {
        val fleeing = EventDefinition(EventType.CUSTOM_BLOCK, name = "hurry", blocks = listOf(BlockDefinition.SwitchState("fleeing")))
        val deciding = EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.CallBlock("hurry")))
        assertEquals(CallInlining.Problem.Decides, assertIs<CallInlining.Refused>(putBack(deciding, 0, fleeing)).problem)
    }
}
