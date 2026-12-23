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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlockClipboardTest {
    private val everyBlock = EveryBlockTypes.all.flatMap { type -> type.events.flatMap { it.blocks } }

    @Test
    fun everyBlockIsReadBackAsItWasCopied() {
        assertTrue(everyBlock.isNotEmpty())
        assertEquals(BlockClipboard.Content.Blocks(everyBlock), BlockClipboard.read(BlockClipboard.textOf(everyBlock)))
    }

    @Test
    fun everyEventIsReadBackAsItWasCopied() = EveryBlockTypes.all.flatMap { it.events }.forEach { event ->
        assertEquals(BlockClipboard.Content.Event(event), BlockClipboard.read(BlockClipboard.textOf(event)))
    }

    @Test
    fun theLineBreaksOfWindowsMakeNoDifference() =
        assertEquals(BlockClipboard.Content.Blocks(everyBlock), BlockClipboard.read(BlockClipboard.textOf(everyBlock).replace("\n", "\r\n")))

    @Test
    fun aBlockIsWrittenAsInATypesFile() = assertEquals(
        """{"kubrikoCreator": "blocks", "blocks": [{"type": "removeSelf"}]}""" + "\n",
        BlockClipboard.textOf(listOf(BlockDefinition.RemoveSelf)),
    )

    @Test
    fun anythingElseIsNotRead() {
        assertNull(BlockClipboard.read(""))
        assertNull(BlockClipboard.read("kubrikoCreator"))
        assertNull(BlockClipboard.read("""["kubrikoCreator"]"""))
        assertNull(BlockClipboard.read("""{"blocks": [{"type": "removeSelf"}]}"""))
        assertNull(BlockClipboard.read("""{"kubrikoCreator": "sounds", "blocks": [{"type": "removeSelf"}]}"""))
        assertNull(BlockClipboard.read("""{"kubrikoCreator": {}, "blocks": [{"type": "removeSelf"}]}"""))
        assertNull(BlockClipboard.read("""{"kubrikoCreator": "blocks"}"""))
        assertNull(BlockClipboard.read("""{"kubrikoCreator": "blocks", "blocks": []}"""))
        assertNull(BlockClipboard.read("""{"kubrikoCreator": "blocks", "blocks": [{"type": "removeSelf"}, {"type": "fromTheFuture"}]}"""))
        assertNull(BlockClipboard.read("""{"kubrikoCreator": "event", "event": {"blocks": []}}"""))
        assertNull(BlockClipboard.read(BlockClipboard.textOf(listOf(BlockDefinition.RemoveSelf)).dropLast(3)))
    }

    @Test
    fun aHugeTextIsNotParsed() = assertNull(BlockClipboard.read(BlockClipboard.textOf(listOf(BlockDefinition.RemoveSelf)) + " ".repeat(2_000_000)))
}
