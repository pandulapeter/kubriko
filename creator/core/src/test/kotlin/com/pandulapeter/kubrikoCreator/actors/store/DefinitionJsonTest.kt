/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DefinitionJsonTest {
    private val ball = ActorTypeDefinition(
        name = "Ball",
        events = listOf(
            EventDefinition(
                type = EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.SetVelocity(x = NumberValue.Fixed(1.5f), y = NumberValue.Random(-1f, 1f)),
                    BlockDefinition.Log(message = "Say \"hi\",\nthen {score}" + " and more".repeat(40)),
                    BlockDefinition.RemoveSelf,
                ),
            ),
        ),
    )

    @Test
    fun eachBlockIsALineOfItsOwn() {
        val lines = DefinitionJson.encode(ActorTypeDefinition.serializer(), ball).lines().map { it.trim() }
        assertContains(lines, """{"type": "removeSelf"}""")
        assertEquals(1, lines.count { "setVelocity" in it && it.endsWith("},") })
    }

    @Test
    fun whatIsWrittenIsReadBackTheSame() {
        val text = DefinitionJson.encode(ActorTypeDefinition.serializer(), ball)
        assertTrue(text.endsWith("}\n"))
        assertEquals(ball, DefinitionJson.decode(ActorTypeDefinition.serializer(), text))
    }
}
