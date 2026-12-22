/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.context.BreakoutFixture
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CheckProjectTest {
    @OptIn(EditorMutation::class)
    private suspend fun TestScope.check(vararg types: BlockTypeDefinition, scene: String? = null): String {
        val context = commandContext(*types)
        scene?.let { context.scenes.write(it, emptyList()) }
        return assertIs<CommandOutcome.Success>(CheckProject.read(context, NoInput)).result.jsonPrimitive.content
    }

    @Test
    fun aGameMadeInTheEditorHasNoMistakes() = runTest {
        assertEquals("No mistakes.", check(*BreakoutFixture.types.toTypedArray(), scene = "game-over"))
    }

    @Test
    fun everyMistakeIsNamedWithItsFileAndPlace() = runTest {
        val blocks = listOf(BlockDefinition.SetNumber(property = "scoer"), BlockDefinition.RemoveSelf, BlockDefinition.RemoveOther)
        val lines = check(
            ActorTypeDefinition(name = "Ball", folder = "toys", width = -1f, events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks))),
            ActorTypeDefinition(name = "Bat", parent = "Missing"),
        ).lines()
        assertEquals(5, lines.size, lines.joinToString("\n"))
        assertContains(lines[0], ".kubriko/actors/toys/Ball.json: ")
        assertContains(lines[1], ".kubriko/actors/toys/Ball.json events[0].blocks[0]: ")
        assertContains(lines[1], "scoer")
        assertContains(lines[2], ".kubriko/actors/toys/Ball.json events[0].blocks[2]: ")
        assertContains(lines[3], ".kubriko/actors/Bat.json parent: ")
        assertContains(lines[4], "rename and delete tools")
    }
}
