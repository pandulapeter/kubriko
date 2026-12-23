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
 * Saves the whole page `text`, telling `onResult` whether that worked, once it is known.
 */
internal typealias PageSaving = (text: String, onResult: (isSaved: Boolean) -> Unit) -> Unit

/**
 * What the page editor edits: the page as last known, and the one chunk being typed into ([Session]), framed by the text
 * around it, so that the chunks around it stay where they are while it is typed into, blank lines and all.
 *
 * What is typed is never dropped. A save that fails leaves it unsaved ([isSaveFailed]), to be tried again with the next
 * change, by [tryAgain], and on leaving; while the page is gone ([isGone]), none is tried until the page is back.
 *
 * The page is held with `\n` line breaks, since chunks are; the store writes the page's own back.
 *
 * @param onSave Saves the whole page, which arrives back through [onPageChanged].
 */
internal class PageEditorState(
    text: String,
    var onSave: PageSaving,
) {
    /**
     * @param saved What the page has in the chunk's place: the chunk as last saved, or as changed elsewhere since.
     * @param beforeConflict The chunk as it was before it was changed elsewhere to [saved] while [draft] held something not
     *   saved yet: neither is written over the other until the user chooses, or the chunk is as it was again.
     * @param isNew Whether the chunk is a new one at the end not saved yet, which is left out if nothing was typed into it.
     */
    data class Session(
        val frame: PageChunks.Frame,
        val draft: TextFieldState,
        val saved: String,
        val beforeConflict: PlacedChunk? = null,
        val isNew: Boolean = false,
    ) {
        val isConflicting: Boolean get() = beforeConflict != null
        val hasUnsavedText: Boolean get() = draft.text.toString().let { typed -> typed != saved && !(isNew && typed.isBlank()) }
    }

    /**
     * A chunk of a page and the text around it.
     */
    data class PlacedChunk(
        val frame: PageChunks.Frame,
        val text: String,
    )

    /**
     * A save of [page] on its way.
     *
     * @param session What was typed into, as it was before the save, if the save came from typing.
     * @param pageBefore The page as it was before the save.
     */
    private class Save(
        val page: String,
        var session: Session?,
        var pageBefore: String,
    )

    /**
     * Who waits to leave until it is known whether everything is saved ([leave]).
     */
    private class Leaving(
        val onSaved: () -> Unit,
        val onNotSaved: () -> Unit,
    )

    var session: Session? by mutableStateOf(null)
        private set

    /**
     * The page with every change made here, those not on the disk yet among them.
     */
    var text: String by mutableStateOf(text.withUnixLineBreaks())
        private set

    /**
     * Whether the last save failed, so that something typed isn't on the disk.
     */
    var isSaveFailed: Boolean by mutableStateOf(false)
        private set

    /**
     * Whether the page's file is gone, so that there is nothing to save to.
     */
    var isGone = false

    /**
     * Whether leaving now would lose something typed, as far as is known.
     */
    val asksBeforeLeaving: Boolean get() = isSaveFailed || (isGone && (text != savedPage || session?.hasUnsavedText == true))

    /**
     * The page as last known on the disk.
     */
    private var savedPage = this.text
    private val echoes = SentValues<String>()
    private val saves = ArrayList<Save>()

    /**
     * The page as it was last read while a save was on its way, looked at once it is known how that went.
     */
    private var pageWaiting: String? = null
    private var leaving: Leaving? = null

    /**
     * Follows the page as it is on disk. A change made elsewhere while a chunk is being typed into leaves what is typed
     * alone, around which the rest of the page changes; if the chunk itself changed too, it is followed when everything
     * typed was saved, and is a conflict for the user to settle otherwise ([keepMine], [loadTheirs]). The page's own saves
     * coming back, even late, change nothing, and what couldn't be saved is put into the page as it is now.
     */
    fun onPageChanged(changed: String) {
        val page = changed.withUnixLineBreaks()
        if (saves.isNotEmpty()) {
            pageWaiting = page
            return
        }
        val hasUnconfirmedSave = !echoes.isEmpty
        if (echoes.isEcho(page) || page == savedPage) return
        if (page != text) {
            val merged = if (text == savedPage) page else mergedPage(base = savedPage, mine = text, theirs = page)
            session = session?.let { movedInto(merged, it, hasUnconfirmedSave) }
            text = merged
        }
        savedPage = page
        forgetFailureIfSaved()
    }

    private fun movedInto(page: String, current: Session, hasUnconfirmedSave: Boolean): Session? {
        if (current.isNew) return current.copy(frame = PageChunks.appendingTo(page))
        val sinceConflict = current.beforeConflict?.let { regionAfterChange(it.frame, it.text, page) }
        if (sinceConflict?.isChanged == false) return current.copy(frame = sinceConflict.frame, saved = sinceConflict.text, beforeConflict = null)
        // One removed elsewhere left no text to find it by, should it be back.
        val region = sinceConflict?.takeIf { current.saved.isBlank() } ?: regionAfterChange(current.frame, current.saved, page)
        val moved = current.copy(frame = region.frame, saved = region.text)
        val typed = current.draft.text.toString()
        return when {
            region.text == typed -> moved.copy(beforeConflict = null)
            !region.isChanged -> moved
            current.isConflicting || hasUnconfirmedSave || typed != current.saved ->
                if (region.text.isEmpty() && typed.isBlank()) null else moved.copy(beforeConflict = current.beforeConflict ?: PlacedChunk(current.frame, current.saved))
            region.text.isEmpty() -> null
            else -> moved.also { it.draft.follow(region.text) }
        }
    }

    private fun forgetFailureIfSaved() {
        if (text == savedPage && session?.hasUnsavedText != true) isSaveFailed = false
    }

    /**
     * Settles a conflict with what was typed, which is saved over the change made elsewhere to the same chunk.
     */
    fun keepMine() {
        session = session?.copy(beforeConflict = null)
        save()
    }

    /**
     * Settles a conflict with the change made elsewhere, typing on in it, or ending the typing if it removed the chunk.
     */
    fun loadTheirs() {
        val current = session ?: return
        current.draft.follow(current.saved)
        session = if (current.saved.isEmpty()) null else current.copy(beforeConflict = null)
        forgetFailureIfSaved()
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
        if (isGone || current.isConflicting || (current.isNew && current.draft.text.isBlank())) return
        val typed = current.draft.text.toString()
        // Once saved, a new chunk is part of the page: clearing it removes it like any other.
        session = current.copy(saved = typed, isNew = false)
        write(current.frame.compose(typed), current)
    }

    /**
     * Saves again what couldn't be, if anything.
     */
    fun tryAgain() {
        if (!isSaveFailed || isGone) return
        if (session == null) write(text, null) else save()
    }

    private fun write(composed: String, typedInto: Session?) {
        if (isGone) {
            text = composed
            isSaveFailed = text != savedPage
            return
        }
        if (saves.isEmpty() && composed == savedPage) {
            text = composed
            forgetFailureIfSaved()
            return
        }
        if (composed == text && (!isSaveFailed || saves.isNotEmpty())) return
        val save = Save(composed, typedInto, pageBefore = text)
        text = composed
        saves += save
        echoes.add(composed)
        onSave(composed) { isSaved -> onSaveFinished(save, isSaved) }
    }

    private fun onSaveFinished(save: Save, isSaved: Boolean) {
        val index = saves.indexOf(save)
        if (index < 0) return
        saves.removeAt(index)
        if (isSaved) {
            savedPage = save.page
            isSaveFailed = false
        } else {
            onSaveFailed(save, next = saves.getOrNull(index))
        }
        if (saves.isNotEmpty()) return
        pageWaiting?.let {
            pageWaiting = null
            onPageChanged(it)
        }
        finishLeaving()
    }

    /**
     * Counts what [failed] would have saved as typed but not saved again. The save after it ([next]) holds it too, so only
     * the last one failing leaves anything unsaved.
     */
    private fun onSaveFailed(failed: Save, next: Save?) {
        echoes.forget(failed.page)
        val before = failed.session
        if (next != null) {
            if (before != null && next.session?.draft === before.draft) {
                next.session = before
                next.pageBefore = failed.pageBefore
            }
            return
        }
        isSaveFailed = true
        val current = session
        if (before != null && current?.draft === before.draft) {
            session = current.copy(frame = before.frame, saved = before.saved, isNew = before.isNew)
            text = failed.pageBefore
        }
    }

    /**
     * Saves what was typed and stops typing. A conflict left without choosing keeps both: the chunk as it was changed
     * elsewhere, and what was typed after it.
     */
    fun finish() {
        val current = session ?: return tryAgain()
        // Ended first: a save refused at once leaves what was typed in the page, unsaved.
        session = null
        if (current.isNew && current.draft.text.isBlank()) return tryAgain()
        write(current.frame.compose(if (current.isConflicting) current.bothTexts() else current.draft.text.toString()), current)
    }

    /**
     * Stops typing, then calls [onSaved] as soon as everything typed is saved, or [onNotSaved] if it can't be. A second call
     * before that takes the place of the first.
     */
    fun leave(onSaved: () -> Unit, onNotSaved: () -> Unit) {
        finish()
        leaving = Leaving(onSaved, onNotSaved)
        if (saves.isEmpty()) finishLeaving()
    }

    private fun finishLeaving() {
        val current = leaving ?: return
        leaving = null
        if (asksBeforeLeaving) current.onNotSaved() else current.onSaved()
    }

    /**
     * Drops what was typed and isn't saved.
     */
    fun discard() {
        session = null
        text = savedPage
        isSaveFailed = false
    }

    /**
     * Counts [page] as saved, since it was put back so after it was gone.
     */
    fun countAsSaved(page: String) {
        savedPage = page
        isSaveFailed = text != page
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
