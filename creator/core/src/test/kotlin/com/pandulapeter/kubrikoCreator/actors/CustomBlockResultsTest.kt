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

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CustomBlockResultsTest {
    private val nested = NumberValue.Result("half", arguments = listOf(BlockArgument.Number("of", NumberValue.Result("half", manager = "Game"))))
    private val block = BlockDefinition.CallBlock(
        "shake",
        arguments = listOf(BlockArgument.Number("strength", nested), BlockArgument.Text("label", TextValue.Result("greeting"))),
    )

    @Test
    fun everyCallABlockMakesIsFoundHoweverDeep() {
        assertEquals(
            listOf("shake" to null, "half" to "Game", "half" to null, "greeting" to null),
            block.customBlockCalls.map { it.block to it.manager },
        )
        assertEquals(listOf("ready"), BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.Paused(), ConditionDefinition.Result("ready")))).customBlockCalls.map { it.block })
    }

    @Test
    fun aRenameReachesEveryCallOfTheCustomBlockAndOnlyThose() {
        val type = ActorTypeDefinition("Enemy", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(block))))
        val renamed = type.withCustomBlockCallsRenamed(CustomBlockCallers("half", manager = null), "split").events.single().blocks.single()
        assertEquals(listOf("shake", "half", "split", "greeting"), renamed.customBlockCalls.map { it.block })
        val managerRenamed = type.withEvents(type.events.map { event -> event.copy(blocks = event.blocks.map { it.withNames(renaming(NamedKind.TYPE, "Game", "Level")) }) })
        assertEquals(listOf(null, "Level", null, null), managerRenamed.events.single().blocks.single().customBlockCalls.map { it.manager })
    }

    @Test
    fun aCallThroughAValueThatWouldRunItsOwnCustomBlockIsFound() {
        val loop = EventDefinition(
            EventType.CUSTOM_BLOCK,
            name = "half",
            result = CustomBlockResult.NUMBER,
            blocks = listOf(BlockDefinition.ResultNumber(NumberValue.Result("twice"))),
        )
        val twice = EventDefinition(EventType.CUSTOM_BLOCK, name = "twice", result = CustomBlockResult.NUMBER, blocks = listOf(BlockDefinition.If(ConditionDefinition.Result("never")), BlockDefinition.End))
        val never = EventDefinition(EventType.CUSTOM_BLOCK, name = "never", result = CustomBlockResult.TOGGLE, blocks = listOf(BlockDefinition.SetNumber("x", NumberValue.Result("half"))))
        assertNotNull(CustomBlockCalls(listOf(ManagerTypeDefinition("Game", events = listOf(loop, twice, never)))).firstRecursive())
        assertNull(CustomBlockCalls(listOf(ManagerTypeDefinition("Game", events = listOf(loop, twice)))).firstRecursive())
    }

    @Test
    fun resultValuesAndConditionsKeepTheirShapeInJson() {
        val json = Json { encodeDefaults = true }
        assertEquals(
            """{"type":"result","block":"half","manager":"Game","arguments":[]}""",
            json.encodeToString(NumberValueSerializer, NumberValue.Result("half", manager = "Game")),
        )
        assertEquals(NumberValue.Result("half", manager = "Game"), json.decodeFromString(NumberValueSerializer, """{"type":"result","block":"half","manager":"Game"}"""))
        assertEquals(TextValue.Result("greeting"), json.decodeFromString(TextValueSerializer, """{"type":"result","block":"greeting"}"""))
        assertEquals("""{"type":"property","property":"title","manager":null}""", json.encodeToString(TextValueSerializer, TextValue.Property("title")))
    }
}
