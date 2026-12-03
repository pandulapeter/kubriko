/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.screenplay

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PageStyleTest {
    private val ball = ActorTypeDefinition(name = "Ball", properties = listOf(PropertyDefinition.Number("speed", 240f), PropertyDefinition.Number("lives", 1f)))

    @Test
    fun `where a page newly breaks the writing rules is named by its line`() = runTest {
        val context = commandContext(ball)
        val before = "# Game\n\nThe door used to be red."
        assertEquals(
            listOf("screenplay/README.md line 5: \"I added\": Leave out the conversation and the work; say what the game is."),
            context.newStyleMistakes("screenplay/README.md", before, "$before\n\nI added a ball."),
        )
    }

    @Test
    fun `a page that was too long already isn't newly so`() = runTest {
        val context = commandContext(ball)
        val sentence = "A sentence about the game. "
        val long = "# Game\n\n" + sentence.repeat(300)
        assertEquals(emptyList(), context.newStyleMistakes("screenplay/README.md", before = long, text = long.removeSuffix(sentence)))
        assertEquals(1, context.newStyleMistakes("screenplay/README.md", before = "# Game", text = long).size)
    }

    @Test
    fun `a number of a mentioned type's Property is named by its mention`() = runTest {
        val context = commandContext(ball)
        val mention = "# Ball\n\nThe [ball](../.kubriko/actors/Ball.json) moves at"
        assertEquals(
            listOf("screenplay/ball.md line 3: \"240\": Name this number by a mention of its Property rather than copying it, so it can't drift."),
            context.newStyleMistakes("screenplay/ball.md", before = "", text = "$mention 240, with 1 life."),
        )
        assertEquals(emptyList(), context.newStyleMistakes("screenplay/ball.md", before = "", text = "$mention its [speed](../.kubriko/actors/Ball.json)."))
    }
}
