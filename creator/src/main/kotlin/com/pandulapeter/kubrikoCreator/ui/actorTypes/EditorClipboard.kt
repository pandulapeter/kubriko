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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockClipboard
import com.pandulapeter.kubrikoCreator.ui.TextClipboard
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.blocks_none_copied
import kubriko.creator.generated.resources.copied_newer
import kubriko.creator.generated.resources.copied_unreadable
import kubriko.creator.generated.resources.copy_clipboard_busy
import kubriko.creator.generated.resources.copy_too_large
import kubriko.creator.generated.resources.events_none_copied
import org.jetbrains.compose.resources.StringResource

/**
 * The Blocks and Events on the [clipboard], which the lists of one editor share, so that a text a menu was opened for is not
 * parsed again for the next menu or the paste.
 */
internal class EditorClipboard(private val clipboard: TextClipboard) {
    @Volatile
    private var lastRead: Pair<String, BlockClipboard.Content>? = null

    /**
     * Copies [blocks], returning why they aren't, or null once they are.
     */
    fun copy(blocks: List<BlockDefinition>): StringResource? = copy(BlockClipboard.textOf(blocks))

    /**
     * Copies [event], returning why it isn't, or null once it is.
     */
    fun copy(event: EventDefinition): StringResource? = copy(BlockClipboard.textOf(event))

    /**
     * Copies [text] for reading rather than for pasting back here, returning why it isn't, or null once it is.
     */
    fun copyPlain(text: String): StringResource? = if (clipboard.copy(text)) null else Res.string.copy_clipboard_busy

    /**
     * The text on it when that is no Blocks or Event copied here, or null when there is none.
     */
    suspend fun plainText(): String? = clipboard.read { text -> text.takeIf { it.isNotBlank() && contentOf(it) == null } }

    private fun copy(text: String) = when {
        !BlockClipboard.canBeRead(text) -> Res.string.copy_too_large
        !clipboard.copy(text) -> Res.string.copy_clipboard_busy
        else -> null
    }

    suspend fun blocks(): Copied<List<BlockDefinition>> = read(Res.string.blocks_none_copied) { (it as? BlockClipboard.Content.Blocks)?.blocks }

    suspend fun event(): Copied<EventDefinition> = read(Res.string.events_none_copied) { (it as? BlockClipboard.Content.Event)?.event }

    private suspend fun <T : Any> read(none: StringResource, wanted: (BlockClipboard.Content?) -> T?): Copied<T> {
        val content = clipboard.read(::contentOf)
        return wanted(content)?.let { Copied.Found(it) } ?: Copied.Missing(
            when (content) {
                BlockClipboard.Content.Newer -> Res.string.copied_newer
                BlockClipboard.Content.Unreadable -> Res.string.copied_unreadable
                is BlockClipboard.Content.Blocks, is BlockClipboard.Content.Event, null -> none
            },
        )
    }

    private fun contentOf(text: String): BlockClipboard.Content? =
        lastRead?.takeIf { it.first == text }?.second ?: BlockClipboard.read(text)?.also { lastRead = text to it }
}

/**
 * What there is to paste into a list.
 */
internal sealed interface Copied<out T> {

    data class Found<T>(val value: T) : Copied<T>

    /**
     * Nothing, for the [reason] given.
     */
    data class Missing(val reason: StringResource) : Copied<Nothing>
}
