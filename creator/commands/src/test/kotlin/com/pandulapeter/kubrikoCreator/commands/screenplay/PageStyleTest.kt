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
    fun `where the pages break the writing rules is named by page and line`() = runTest {
        val context = commandContext(ball)
        CreatePage.apply(context, CreatePage.Input("README", "# Game\n\nI added a ball that used to fly."))
        assertEquals(
            listOf(
                "screenplay/README.md line 3: \"used to\": Describe the game as it is, in the present tense, without its history.",
                "screenplay/README.md line 3: \"I added\": Leave out the conversation and the work; say what the game is.",
            ),
            context.pageStyleMistakes(),
        )
    }

    @Test
    fun `a number of a mentioned type's Property is named by its mention`() = runTest {
        val context = commandContext(ball)
        CreatePage.apply(context, CreatePage.Input("copied", "# Ball\n\nThe [ball](../.kubriko/actors/Ball.json) moves at 240, with 1 life."))
        CreatePage.apply(context, CreatePage.Input("named", "# Ball\n\nThe [ball](../.kubriko/actors/Ball.json) moves at its [speed](../.kubriko/actors/Ball.json)."))
        assertEquals(
            listOf("screenplay/copied.md line 3: \"240\": Name this number by a mention of its Property rather than copying it, so it can't drift."),
            context.pageStyleMistakes(),
        )
    }
}
