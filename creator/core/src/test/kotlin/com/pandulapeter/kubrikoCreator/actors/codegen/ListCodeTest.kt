/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ListChange
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import kotlin.test.Test
import kotlin.test.assertEquals

class ListCodeTest {
    private val lists = listOf(PropertyDefinition.NumberList("scores"), PropertyDefinition.TextList("bag"), PropertyDefinition.Number("hp"), PropertyDefinition.Text("title"))
    private val hero = ActorTypeDefinition("Hero", properties = lists)
    private val game = ManagerTypeDefinition("Game", properties = lists)
    private val scope = BlockScope.of(hero, listOf(hero, game))

    private fun line(block: BlockDefinition, scope: BlockScope = this.scope) = BlockCodeGenerator.eventCode(listOf(block), EventType.EVERY_FRAME, scope).lines.first()

    @Test
    fun aListIsReplacedWithAChangedCopy() {
        val value = NumberValue.Fixed(2f)
        assertEquals(
            listOf("scores + 2f", "GeneratedActorTypes.without(scores, 2f)", "scores.drop(1)", "scores.dropLast(1)", "scores.take(0)").map { "scores = $it" },
            ListChange.entries.map { line(ListBlock.ChangeNumberList("scores", it, value)) },
        )
        assertEquals(
            listOf("bag + \"key\"", "bag - \"key\"", "bag.drop(1)", "bag.dropLast(1)", "bag.take(0)").map { "bag = $it" },
            ListChange.entries.map { line(ListBlock.ChangeTextList("bag", it, TextValue.Fixed("key"))) },
        )
    }

    @Test
    fun anItemOutOfRangeAndAMissingListReadAsTheDefault() {
        assertEquals("hp = (scores.getOrNull(hp.toInt()) ?: 0f)", line(BlockDefinition.SetNumber("hp", NumberValue.Item("scores", NumberValue.Property("hp")))))
        assertEquals("hp = (scores.getOrNull(-1) ?: 0f)", line(BlockDefinition.SetNumber("hp", NumberValue.Item("scores", NumberValue.Fixed(-1f)))))
        assertEquals("title = (bag.getOrNull(scores.size) ?: \"\")", line(BlockDefinition.SetText("title", TextValue.Item("bag", NumberValue.Count("scores")))))
        assertEquals("hp = 0f", line(BlockDefinition.SetNumber("hp", NumberValue.Item("gone"))))
        assertEquals("hp = 0f", line(BlockDefinition.SetNumber("hp", NumberValue.Count("hp"))))
        assertEquals("title = \"\"", line(BlockDefinition.SetText("title", TextValue.Item("scores"))))
    }

    @Test
    fun eitherKindOfListCanBeCounted() {
        assertEquals("hp = scores.size.toFloat()", line(BlockDefinition.SetNumber("hp", NumberValue.Count("scores"))))
        assertEquals("repeat(bag.size) {", line(BlockDefinition.Repeat(NumberValue.Count("bag"))))
        assertEquals("if (bag.size.toFloat() < 3f) {", line(BlockDefinition.If(ConditionDefinition.ListCount("bag", Comparison.LESS, NumberValue.Fixed(3f)))))
    }

    @Test
    fun aConditionChecksWhatAListHolds() {
        assertEquals("if (GeneratedActorTypes.holds(scores, 1f)) {", line(BlockDefinition.If(ConditionDefinition.NumberList("scores", NumberValue.Fixed(1f)))))
        assertEquals("if (!bag.contains(\"key\")) {", line(BlockDefinition.If(ConditionDefinition.TextList("bag", TextValue.Fixed("key"), isHeld = false))))
    }

    @Test
    fun theOtherActorsListIsEmptyWhenItHasNone() {
        val read = BlockDefinition.SetNumber("hp", NumberValue.Count("bag", manager = "Hero"))
        assertEquals("hp = other.bag.size.toFloat()", line(read, scope.copy(otherActor = OtherActor("Hero"))))
        assertEquals("hp = (if (other is Hero) other.bag else null).orEmpty().size.toFloat()", line(read, scope.copy(otherActor = OtherActor())))
    }
}
