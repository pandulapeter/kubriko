/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.ToolCallContent
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallLocation
import com.agentclientprotocol.model.ToolKind
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class ToolCallInputTest {

    private fun request(input: String?, title: String = "mcp__files__sync", locations: List<String> = emptyList(), diffs: List<ToolCallContent.Diff> = emptyList()) = PermissionRequest(
        toolCall = SessionUpdate.ToolCallUpdate(
            toolCallId = ToolCallId("1"),
            title = title,
            kind = ToolKind.OTHER,
            content = diffs,
            locations = locations.map { ToolCallLocation(it) },
            rawInput = input?.let(Json::parseToJsonElement),
        ),
        options = emptyList(),
    )

    @Test
    fun everyValueShowsUnderItsNameWithTextsOnTheirOwnLines() {
        val input = """{"from": "a.txt", "force": true, "count": 2, "script": "one\ntwo", "note": "", "target": {"host": "example.com", "ports": [80, 443]}, "nothing": null}"""
        assertEquals(
            """
            from: a.txt
            force: true
            count: 2
            script:
              one
              two
            note: ""
            target:
              host: example.com
              ports:
                - 80
                - 443
            nothing: null
            """.trimIndent(),
            request(input).input,
        )
    }

    @Test
    fun aCallThatHandsOverNothingShowsNothing() {
        assertEquals(listOf("", "", ""), listOf(null, "{}", "null").map { request(it).input })
    }

    @Test
    fun whatTheTitleAndTheDiffsShowIsLeftOutButNothingElse() {
        assertEquals("description: Build it", request("""{"command": "./gradlew build", "description": "Build it"}""", title = "`./gradlew build`").input)
        assertEquals("command: ./gradlew build && rm -rf x", request("""{"command": "./gradlew build && rm -rf x"}""", title = "./gradlew build").input)
        val diff = ToolCallContent.Diff("Game.kt", oldText = "one", newText = "two")
        assertEquals("replace_all: false", request("""{"old": "one", "new": "two", "replace_all": false}""", diffs = listOf(diff)).input)
    }

    @Test
    fun onlyFilesShownNowhereElseAreListed() {
        val diff = ToolCallContent.Diff("/game/Diffed.kt", oldText = null, newText = "two")
        val request = request("""{"path": "/game/Input.kt"}""", title = "Edit /game/Title.kt", locations = listOf("/game/Title.kt", "/game/Input.kt", "/game/Diffed.kt", "/game/Other.kt", "/game/Other.kt", "Input.kt"), diffs = listOf(diff))
        assertEquals(listOf("/game/Other.kt", "Input.kt"), request.otherPaths)
    }
}
