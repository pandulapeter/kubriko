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

import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class LocalValuesTest {
    private val count = PropertyDefinition.Number("count", 2f)
    private val event = EventDefinition(
        EventType.EVERY_FRAME,
        locals = listOf(count),
        blocks = listOf(
            BlockDefinition.ChangeNumber("count", NumberValue.Fixed(1f)),
            BlockDefinition.SetNumber("speed", NumberValue.Property("count")),
            BlockDefinition.Log("{count}"),
            BlockDefinition.Kotlin("println(count)"),
        ),
    )
    private val player = ActorTypeDefinition("Player", properties = listOf(PropertyDefinition.Number("speed")), events = listOf(event, event.copy(blocks = emptyList())))

    @Test
    fun anEventsBlocksReadItsLocalValuesAsTheyReadProperties() {
        val scope = BlockScope.of(player, listOf(player)).forEvent(event)
        assertEquals(listOf("count", "speed"), scope.properties.map { it.name })
    }

    @Test
    fun localValuesAreVariablesInAScopeOfTheirEventsOwn() {
        val code = ActorTypeCodeGenerator.generateActorType(player, "com.example")
        assertContains(
            code,
            "    private fun onEveryFrame(deltaTimeInMilliseconds: Int) {\n        run {\n            var count = 2f\n            count += 1f\n            speed = count\n",
        )
        assertContains(code, "        }\n        if (isRemoved) return\n        run {\n            var count = 2f\n        }\n    }")
    }

    @Test
    fun aRenamedLocalValueIsFollowedByItsEventsBlocksAndKotlinOnly() {
        val renamed = player.withLocalValueReplaced(0, "count", count.copy(name = "total", initialValue = 5f))
        assertEquals(
            event.copy(
                locals = listOf(PropertyDefinition.Number("total", 5f)),
                blocks = listOf(
                    BlockDefinition.ChangeNumber("total", NumberValue.Fixed(1f)),
                    BlockDefinition.SetNumber("speed", NumberValue.Property("total")),
                    BlockDefinition.Log("{total}"),
                    BlockDefinition.Kotlin("println(total)"),
                ),
            ),
            renamed.events[0],
        )
        assertEquals(player.events[1], renamed.events[1])
    }

    @Test
    fun aRemovedLocalValueLeavesItsStartingValue() {
        val removed = player.withLocalValueRemoved(0, "count").events[0]
        assertEquals(emptyList(), removed.locals)
        assertEquals(listOf(BlockDefinition.SetNumber("speed", NumberValue.Fixed(2f)), BlockDefinition.Log("count"), BlockDefinition.Kotlin("println(count)")), removed.blocks)
    }
}
