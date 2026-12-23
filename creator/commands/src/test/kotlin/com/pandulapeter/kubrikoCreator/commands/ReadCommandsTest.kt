/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.git.GitStatus
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ReadCommandsTest {
    private val ball = ActorTypeDefinition(name = "Ball", color = 0xFF112233, events = listOf(EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(BlockDefinition.BounceOffEdge))))
    private val scene = """[{"typeId":"Ball","state":"{\"body\":{\"position\":{\"x\":1.0,\"y\":2.0}}}"},{"typeId":"Music","state":"{}"}]"""

    private suspend fun CommandExecutor.read(name: String, arguments: JsonObject = JsonObject(emptyMap())): JsonElement = assertIs<CommandOutcome.Success>(call(name, arguments)).result

    private fun TestScope.executor(context: CommandContext = commandContext(ball)) = CommandExecutor(context, testScope())

    @Test
    fun readingChangesNothingAndIsNotRecorded() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ball))
        val executor = executor(commandContext(blockTypes = blockTypesController(repository = repository)))
        CommandRegistry.editor.commands.filterIsInstance<ReadCommand<*>>().forEach { executor.call(it.name, JsonObject(emptyMap())) }
        assertEquals(listOf("regenerate"), repository.writes)
        assertEquals(CommandHistory(), executor.history.value)
    }

    @Test
    fun theConsoleIsReadAsTextNewestLast() = runTest {
        val console = listOf(
            ConsoleEntry.Status(GitStatus.COMMITTED),
            ConsoleEntry.Status(LookupProblem.SCENE_ACTOR_MISSING, isError = true, arguments = listOf("main", "3")),
            ConsoleEntry.Problem("Unresolved reference: speed", "src/Ball.kt:3:5"),
            ConsoleEntry.Log("Hello", source = "Game", isImportant = false),
        )
        val executor = executor(commandContext(ball, console = console))
        assertEquals(
            Json.parseToJsonElement(
                """[{"kind":"error","text":"main has no Actor with the ID 3."},{"kind":"problem","text":"Unresolved reference: speed","location":"src/Ball.kt:3:5"},{"kind":"log","text":"Hello","source":"Game"}]""",
            ),
            executor.read("read_console", buildJsonObject { put("limit", 3) }),
        )
        assertEquals("The changes are committed.", executor.read("read_console").jsonArray[0].jsonObject.getValue("text").jsonPrimitive.content)
    }

    @Test
    fun aConsoleTooLongToReadAtOnceIsToldWithItsMiddleLeftOut() = runTest {
        val console = List(200) { ConsoleEntry.Log("$it " + "x".repeat(2_000), source = null, isImportant = false) }
        val read = executor(commandContext(ball, console = console)).read("read_console", buildJsonObject { put("limit", 150) }).jsonArray.map { it.jsonObject }
        val texts = read.map { it.getValue("text").jsonPrimitive.content }
        assertEquals(listOf("50", "199"), listOf(texts.first(), texts.last()).map { it.substringBefore(' ') })
        assertEquals(1, read.count { it.getValue("kind").jsonPrimitive.content == "status" })
        assertTrue(texts.sumOf { it.length } <= 100_000)
    }
}
