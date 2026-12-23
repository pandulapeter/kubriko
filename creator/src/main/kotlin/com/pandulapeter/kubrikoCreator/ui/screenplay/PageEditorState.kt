/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import com.pandulapeter.kubrikoCreator.project.withUnixLineBreaks
import com.pandulapeter.kubrikoCreator.screenplay.PageChunks
import com.pandulapeter.kubrikoCreator.screenplay.PageText
import com.pandulapeter.kubrikoCreator.ui.components.SentValues

/**
 * What the page editor edits: the page as last known, and the one chunk being typed into ([Session]), framed by the text
 * around it, so that the chunks around it stay where they are while it is typed into, blank lines and all.
 *
 * The page is held with `\n` line breaks, since chunks are; the store writes the page's own back.
 *
 * @param onTextChange Saves the whole page, which arrives back through [onPageChanged].
 */
internal class PageEditorState(
    text: String,
    var onTextChange: (String) -> Unit,
) {
    /**
     * @param saved What the page has in the chunk's place: the chunk as last saved, or as changed elsewhere since.
     * @param isConflicting Whether [saved] was changed elsewhere while [draft] held something not saved yet: neither is
     *   written over the other until the user chooses.
     * @param isNew Whether the chunk is a new one at the end not saved yet, which is left out if nothing was typed into it.
     */
    data class Session(
        val frame: PageChunks.Frame,
        val draft: TextFieldState,
        val saved: String,
        val isConflicting: Boolean = false,
        val isNew: Boolean = false,
    )

    var session: Session? by mutableStateOf(null)
        private set
    var text: String by mutableStateOf(text.withUnixLineBreaks())
        private set
    private val savedPages = SentValues<String>()

    /**
     * Follows the page as it is on disk. A change made elsewhere while a chunk is being typed into leaves what is typed
     * alone, around which the rest of the page changes; if the chunk itself changed too, it is followed when everything
     * typed was saved, and is a conflict for the user to settle otherwise ([keepMine], [loadTheirs]). The page's own saves
     * coming back, even late, change nothing.
     */
    fun onPageChanged(changed: String) {
        val page = changed.withUnixLineBreaks()
        val hasUnconfirmedSave = !savedPages.isEmpty
        if (savedPages.isEcho(page) || page == text) return
        session = session?.let { movedInto(page, it, hasUnconfirmedSave) }
        text = page
    }

    private fun movedInto(page: String, current: Session, hasUnconfirmedSave: Boolean): Session? {
        if (current.isNew) return current.copy(frame = PageChunks.appendingTo(page))
        val region = regionAfterChange(current.frame, current.saved, page)
        val moved = current.copy(frame = region.frame, saved = region.text)
        val typed = current.draft.text.toString()
        return when {
            !region.isChanged -> moved
            region.text == typed -> moved.copy(isConflicting = false)
            current.isConflicting || hasUnconfirmedSave || typed != current.saved -> if (region.text.isEmpty() && typed.isBlank()) null else moved.copy(isConflicting = true)
            region.text.isEmpty() -> null
            else -> moved.also { it.draft.follow(region.text) }
        }
    }

    /**
     * Settles a conflict with what was typed, which is saved over the change made elsewhere to the same chunk.
     */
    fun keepMine() {
        session = session?.copy(isConflicting = false)
        save()
    }

    /**
     * Settles a conflict with the change made elsewhere, typing on in it, or ending the typing if it removed the chunk.
     */
    fun loadTheirs() {
        val current = session ?: return
        current.draft.follow(current.saved)
        session = if (current.saved.isEmpty()) null else current.copy(isConflicting = false)
    }

    private fun TextFieldState.follow(changed: String) = edit {
        val caret = minOf(selection.end, changed.length)
        replace(0, length, changed)
        selection = TextRange(caret)
    }

    /**
     * Starts typing into chunk [index] of the page as it is now, ending the chunk typed into before.
     */
    fun edit(index: Int) {
        finish()
        val chunk = PageChunks.of(text).getOrNull(index) ?: return
        session = Session(PageChunks.frameOf(text, chunk), TextFieldState(chunk.text, TextRange(chunk.text.length)), saved = chunk.text)
    }

    /**
     * Starts typing a new chunk at the end of the page.
     */
    fun append() {
        finish()
        session = Session(PageChunks.appendingTo(text), TextFieldState(), saved = "", isNew = true)
    }

    /**
     * Saves what was typed, if anything changed and it doesn't conflict with a change made elsewhere.
     */
    fun save() {
        val current = session ?: return
        if (current.isConflicting || (current.isNew && current.draft.text.isBlank())) return
        val typed = current.draft.text.toString()
        // Once saved, a new chunk is part of the page: clearing it removes it like any other.
        session = current.copy(saved = typed, isNew = false)
        write(current.frame.compose(typed))
    }

    private fun write(composed: String) {
        if (composed == text) return
        text = composed
        savedPages.add(composed)
        onTextChange(composed)
    }

    /**
     * Saves what was typed and stops typing. A conflict left without choosing keeps both: the chunk as it was changed
     * elsewhere, and what was typed after it.
     */
    fun finish() {
        val current = session
        if (current != null && current.isConflicting) write(current.frame.compose(current.bothTexts())) else save()
        session = null
    }

    /**
     * The heading of the section the chunk being typed into is in, or null when none is being typed into or it is in
     * none: where an image put on the page now goes.
     */
    fun currentSection(): String? {
        val current = session ?: return null
        return PageText.sectionsOf(current.frame.before + current.draft.text.toString()).lastOrNull()?.heading
    }

    /**
     * The index in the page, once what is typed is saved, of chunk [index] of the text before the one being typed into,
     * or of chunk [index] of the text after it if [isAfter].
     */
    fun indexOf(index: Int, isAfter: Boolean): Int {
        val current = session ?: return index
        if (!isAfter) return index
        val typed = if (current.isConflicting) current.bothTexts() else current.draft.text.toString()
        return PageChunks.of(current.frame.before).size + PageChunks.of(typed).size + index
    }

    private fun Session.bothTexts() = listOf(saved, draft.text.toString()).filter { it.isNotBlank() }.joinToString("\n\n")
}
