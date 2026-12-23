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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.project.ProjectFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlockClipboardTest {
    /**
     * Every kind of Block with every kind of value, a few hundred at a time: all of them at once are more than is read.
     */
    private val everyBlock = EveryBlockTypes.all.flatMap { type -> type.events.flatMap { it.blocks } }.chunked(300)

    @Test
    fun everyBlockIsReadBackAsItWasCopied() {
        assertTrue(everyBlock.isNotEmpty())
        everyBlock.forEach { blocks -> assertEquals(BlockClipboard.Content.Blocks(blocks), BlockClipboard.read(BlockClipboard.textOf(blocks))) }
    }

    @Test
    fun everyEventIsReadBackAsItWasCopied() = EveryBlockTypes.all.flatMap { it.events }.forEach { event ->
        assertEquals(BlockClipboard.Content.Event(event), BlockClipboard.read(BlockClipboard.textOf(event)))
    }

    @Test
    fun theLineBreaksOfWindowsMakeNoDifference() = everyBlock.forEach { blocks ->
        assertEquals(BlockClipboard.Content.Blocks(blocks), BlockClipboard.read(BlockClipboard.textOf(blocks).replace("\n", "\r\n")))
    }

    @Test
    fun aBlockIsWrittenAsInATypesFile() = assertEquals(
        """{"kubrikoCreator": "blocks", "formatVersion": ${ProjectFormat.CURRENT_VERSION}, "blocks": [{"type": "removeSelf"}]}""" + "\n",
        BlockClipboard.textOf(listOf(BlockDefinition.RemoveSelf)),
    )

    @Test
    fun anythingElseIsNotRead() {
        assertNull(BlockClipboard.read(""))
        assertNull(BlockClipboard.read("kubrikoCreator"))
        assertNull(BlockClipboard.read("""["kubrikoCreator"]"""))
        assertNull(BlockClipboard.read("""{"blocks": [{"type": "removeSelf"}]}"""))
    }

    @Test
    fun whatWasCopiedWithoutAVersionIsRead() =
        assertEquals(BlockClipboard.Content.Blocks(listOf(BlockDefinition.RemoveSelf)), BlockClipboard.read("""{"kubrikoCreator": "blocks", "blocks": [{"type": "removeSelf"}]}"""))

    @Test
    fun whatANewerKubrikoCreatorCopiedIsNotReadWithSomeOfItLeftOut() {
        val version = ProjectFormat.CURRENT_VERSION + 1
        listOf(
            """{"kubrikoCreator": "blocks", "formatVersion": $version, "blocks": [{"type": "removeSelf", "after": 3}]}""",
            """{"kubrikoCreator": "event", "formatVersion": $version, "event": {"happens": "never"}}""",
            """{"kubrikoCreator": "scene", "formatVersion": $version}""",
        ).forEach { assertEquals(BlockClipboard.Content.Newer, BlockClipboard.read(it), it) }
    }

    @Test
    fun whatWasCopiedButCannotBeReadSaysSo() = listOf(
        """{"kubrikoCreator": "sounds", "blocks": [{"type": "removeSelf"}]}""",
        """{"kubrikoCreator": {}, "blocks": [{"type": "removeSelf"}]}""",
        """{"kubrikoCreator": "blocks"}""",
        """{"kubrikoCreator": "blocks", "blocks": []}""",
        """{"kubrikoCreator": "blocks", "blocks": [{"type": "removeSelf"}, {"type": "fromTheFuture"}]}""",
        """{"kubrikoCreator": "event", "event": {"blocks": []}}""",
        BlockClipboard.textOf(everyBlock.first()).dropLast(3),
        BlockClipboard.textOf(listOf(BlockDefinition.RemoveSelf)) + " ".repeat(20_000_000),
    ).forEach { assertEquals(BlockClipboard.Content.Unreadable, BlockClipboard.read(it), it.take(100)) }

    @Test
    fun conditionsNestedWithoutEndAreNotRead() {
        val depth = 10_000
        val condition = """{"type": "combined", "conditions": [""".repeat(depth) + """{"type": "paused"}""" + "]}".repeat(depth)
        assertEquals(BlockClipboard.Content.Unreadable, BlockClipboard.read("""{"kubrikoCreator": "blocks", "blocks": [{"type": "if", "condition": $condition}]}"""))
    }

    @Test
    fun bracketsInATextAreNoNesting() {
        val blocks = listOf(BlockDefinition.Log("[{\"\\".repeat(1_000)))
        assertEquals(BlockClipboard.Content.Blocks(blocks), BlockClipboard.read(BlockClipboard.textOf(blocks)))
    }
}
