/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.ui.FakeTextClipboard
import kotlinx.coroutines.test.runTest
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.blocks_none_copied
import kubriko.creator.generated.resources.copied_newer
import kubriko.creator.generated.resources.copied_unreadable
import kubriko.creator.generated.resources.copy_clipboard_busy
import kubriko.creator.generated.resources.copy_too_large
import kubriko.creator.generated.resources.events_none_copied
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

class EditorClipboardTest {
    private val text = FakeTextClipboard()
    private val clipboard = EditorClipboard(text)
    private val blocks = listOf(BlockDefinition.Stop())

    @Test
    fun eachListTakesOnlyItsOwnKind() = runTest {
        clipboard.copy(blocks)
        assertEquals(Copied.Found(blocks), clipboard.blocks())
        assertEquals(Copied.Missing(Res.string.events_none_copied), clipboard.event())
        val event = EventDefinition(EventType.EVERY_FRAME, blocks = blocks)
        clipboard.copy(event)
        assertEquals(Copied.Found(event), clipboard.event())
        assertEquals(Copied.Missing(Res.string.blocks_none_copied), clipboard.blocks())
    }

    @Test
    fun whatCannotBeReadSaysWhy() = runTest {
        assertEquals(Copied.Missing(Res.string.blocks_none_copied), clipboard.blocks())
        text.text = "Shopping list"
        assertEquals(Copied.Missing(Res.string.blocks_none_copied), clipboard.blocks())
        text.text = """{"kubrikoCreator": "blocks", "blocks": [{"type": "fromTheFuture"}]}"""
        assertEquals(Copied.Missing(Res.string.copied_unreadable), clipboard.blocks())
        text.text = """{"kubrikoCreator": "blocks", "formatVersion": 1000000, "blocks": [{"type": "removeSelf"}]}"""
        assertEquals(Copied.Missing(Res.string.copied_newer), clipboard.blocks())
    }

    @Test
    fun whatCouldNotBeReadAgainIsNotCopied() = runTest {
        assertNull(clipboard.copy(blocks))
        assertEquals(Res.string.copy_too_large, clipboard.copy(listOf(tooDeeplyNested())))
        assertEquals(Res.string.copy_too_large, clipboard.copy(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(tooDeeplyNested()))))
        text.isBusy = true
        assertEquals(Res.string.copy_clipboard_busy, clipboard.copy(listOf(BlockDefinition.RemoveSelf)))
        assertEquals(Copied.Found(blocks), clipboard.blocks(), "what was copied before stays")
    }

    @Test
    fun aTextIsParsedOnceUntilAnotherIsCopied() = runTest {
        clipboard.copy(blocks)
        val first = assertIs<Copied.Found<List<BlockDefinition>>>(clipboard.blocks()).value
        assertSame(first, assertIs<Copied.Found<List<BlockDefinition>>>(clipboard.blocks()).value)
        text.text = text.text!!.replace("stop", "removeSelf")
        assertEquals(Copied.Found(listOf(BlockDefinition.RemoveSelf)), clipboard.blocks())
    }
}

/**
 * A Block with more conditions in one another than can be read from a copy again.
 */
internal fun tooDeeplyNested(): BlockDefinition =
    BlockDefinition.If((1..200).fold<Int, ConditionDefinition>(ConditionDefinition.Paused()) { condition, _ -> ConditionDefinition.Combined(listOf(condition)) })
