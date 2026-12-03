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
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class NewlyMadeFilesTest {
    private val ball = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE)))

    private fun playing(sound: String) = Json.parseToJsonElement("""{"actorType":"Ball","eventIndex":0,"block":{"type":"playSound","sound":"$sound"}}""").jsonObject

    @Test
    fun anAiUsesAFileMadeSinceTheLastScanAndHearsOfAMissingOneAfterLookingAgain() = runTest {
        var sounds = listOf("files/sounds/old.wav")
        var rescans = 0
        val context = commandContext(
            ball,
            scannedAudioFiles = { AudioFiles(sounds = sounds) },
            rescan = {
                rescans++
                sounds = listOf("files/sounds/old.wav", "files/sounds/new.wav")
            },
        )
        val executor = CommandExecutor(context, testScope())
        assertIs<CommandOutcome.Success>(executor.call("add_block", playing("files/sounds/old.wav")))
        assertEquals(0, rescans)
        assertIs<CommandOutcome.Success>(executor.call("add_block", playing("files/sounds/new.wav")))
        assertEquals(1, rescans)
        assertIs<CommandOutcome.Rejected>(executor.call("add_block", playing("files/sounds/gone.wav")))
        assertEquals(2, rescans)
        assertIs<CommandOutcome.Rejected>(executor.call("add_block", playing("new")))
        assertEquals(2, rescans, "no file could be there")
    }

    @Test
    fun anAiReusesThePathOfAFileDeletedSinceTheLastScan() = runTest {
        var sounds = listOf("drawable/ship.png")
        val context = commandContext(ball, scannedAudioFiles = { AudioFiles(sounds = sounds) }, spriteFiles = SpriteFiles(), rescan = { sounds = emptyList() })
        assertIs<CommandOutcome.Success>(CommandExecutor(context, testScope()).call("create_sprite", Json.parseToJsonElement("""{"path":"drawable/ship.png"}""").jsonObject))
    }

    @Test
    fun anAiEditsADocumentMadeSinceTheLastScan() = runTest {
        lateinit var context: CommandContext
        context = commandContext(ball, rescan = { context.documents.refresh(listOf("notes.md")) })
        context.project.rootDirectory.resolve("notes.md").writeText("# Notes\n")
        assertIs<CommandOutcome.Success>(CommandExecutor(context, testScope()).call("edit_document", Json.parseToJsonElement("""{"document":"notes.md","text":"# New notes"}""").jsonObject))
    }
}
