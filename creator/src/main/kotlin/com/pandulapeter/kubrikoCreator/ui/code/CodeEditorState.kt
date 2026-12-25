/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import com.pandulapeter.kubrikoCreator.code.CodeChange
import com.pandulapeter.kubrikoCreator.code.CodeHistory

/**
 * Saves `text` over `known`, what the file was last read as (null once it is gone), telling `onResult` whether that worked, once
 * it is known.
 */
internal typealias CodeSaving = (text: String, known: String?, onResult: (isSaved: Boolean) -> Unit) -> Unit

/**
 * A file open in the code editor, whose text, undo steps, caret, and scrolling stay while another tab is shown. The undo
 * steps are its own ([history]), since a field forgets its steps whenever its text is changed by anything but typing.
 *
 * Saving is asked for ([save]) rather than following every pause in typing, since everything the project is made of follows
 * a saved file: the Scene view is built again, and the playing game replaced. What is typed is never dropped: a save that
 * fails, a file changed elsewhere meanwhile ([theirs]), and one that is gone all wait for the user.
 *
 * @param text The file as it was read, with `\n` line breaks.
 */
internal class CodeEditorState(
    text: String,
    private val onSave: CodeSaving,
) {
    val draft = TextFieldState(text, initialSelection = TextRange.Zero)
    val verticalScroll = ScrollState(0)
    val horizontalScroll = ScrollState(0)
    val find = CodeFindState()
    val history = CodeHistory()

    /**
     * The file as last known on the disk.
     */
    private var known by mutableStateOf(text)

    /**
     * What the file was changed to elsewhere while something typed wasn't saved, until the user chooses between the two.
     */
    var theirs: String? by mutableStateOf(null)
        private set

    /**
     * Whether the file is gone, so that it can only be put back.
     */
    var isGone: Boolean by mutableStateOf(false)
        private set
    var isSaveFailed: Boolean by mutableStateOf(false)
        private set

    /**
     * Whether the file became one that can't be edited, so that what is typed has nowhere to go.
     */
    var isUneditable: Boolean by mutableStateOf(false)
        private set

    /**
     * Which line breaks the file gets when it is put back: those it had.
     */
    var hasWindowsLineBreaks = false
    val hasUnsavedText: Boolean get() = !draft.text.contentEquals(known)

    /**
     * Whether leaving now would lose something typed, as far as is known.
     */
    val asksBeforeLeaving: Boolean get() = hasUnsavedText && (isGone || isSaveFailed || isUneditable || theirs != null)

    /**
     * The place asked for last ([goTo]), until the editor scrolled to it.
     */
    var isRevealing: Boolean by mutableStateOf(false)
        private set
    private var saving: String? = null
    private val waiting = ArrayList<(Boolean) -> Unit>()

    /**
     * Follows the file as it was read again: shown at once unless something typed isn't saved, and otherwise the user's to
     * choose, unless it is what is typed anyway.
     */
    fun onRead(text: String) {
        isGone = false
        isUneditable = false
        when {
            text == known -> theirs = null
            text == saving || draft.text.contentEquals(text) -> {
                known = text
                theirs = null
            }
            hasUnsavedText -> theirs = text
            else -> show(text)
        }
    }

    fun onGone() {
        isGone = true
        isUneditable = false
        theirs = null
    }

    fun onUneditable() {
        isUneditable = true
        isGone = false
        theirs = null
    }

    /**
     * Saves what is typed, if anything is that can be, calling [onResult] with whether everything is on the disk.
     */
    fun save(onResult: (isSaved: Boolean) -> Unit = {}) {
        when {
            saving != null -> waiting += onResult
            !hasUnsavedText -> onResult(true)
            isGone || isUneditable || theirs != null -> onResult(false)
            else -> write(known, onResult)
        }
    }

    /**
     * Creates the file again as it is typed, once it is gone.
     */
    fun putBack(onResult: (isSaved: Boolean) -> Unit = {}) {
        if (saving != null) waiting += onResult else write(before = null, onResult)
    }

    private fun write(before: String?, onResult: (Boolean) -> Unit) {
        val text = draft.text.toString()
        saving = text
        onSave(text, before) { isSaved ->
            saving = null
            isSaveFailed = !isSaved
            if (isSaved) {
                known = text
                isGone = false
            }
            onResult(isSaved)
            if (waiting.isNotEmpty()) {
                val waited = waiting.toList()
                waiting.clear()
                save { result -> waited.forEach { it(result) } }
            }
        }
    }

    /**
     * Writes what is typed over what the file was changed to elsewhere.
     */
    fun keepMine(onResult: (isSaved: Boolean) -> Unit = {}) {
        known = theirs ?: return
        theirs = null
        save(onResult)
    }

    /**
     * Shows what the file was changed to elsewhere in place of what is typed, which undoing brings back.
     */
    fun loadTheirs() {
        show(theirs ?: return)
    }

    /**
     * Gives up what is typed.
     */
    fun discard() {
        show(known)
    }

    private fun show(text: String) {
        known = text
        theirs = null
        isSaveFailed = false
        CodeChange.between(draft.text, text)?.let { change ->
            // What isn't changed keeps the caret, which a whole new text would lose.
            val caret = draft.selection.end
            val moved = if (caret >= change.end) caret + change.replacement.length - (change.end - change.start) else minOf(caret, change.start)
            apply(change.copy(selectionStart = moved, selectionEnd = moved))
        }
    }

    /**
     * Makes [change], as one step to undo.
     */
    fun apply(change: CodeChange) {
        val before = draft.text.toString()
        val selection = draft.selection
        make(change)
        history.onChanged(before, selection.min, selection.max, draft.text.toString())
        history.endStep()
    }

    /**
     * Puts [text] in place of what is selected, or at the caret, and shows it.
     */
    fun insert(text: String) {
        val end = draft.selection.min + text.length
        apply(CodeChange(draft.selection.min, draft.selection.max, text, end, end))
        isRevealing = true
    }

    fun undo() {
        history.undo()?.let(::step)
    }

    fun redo() {
        history.redo()?.let(::step)
    }

    private fun step(change: CodeChange) {
        make(change)
        isRevealing = true
    }

    private fun make(change: CodeChange) = draft.edit {
        replace(change.start, change.end, change.replacement)
        selection = TextRange(change.selectionStart, change.selectionEnd)
    }

    /**
     * Puts the caret to [line] and [column], both counted from one, or as near as the text has them, and shows it.
     */
    fun goTo(line: Int, column: Int = 1) {
        val text = draft.text
        var start = 0
        repeat(line - 1) { start = text.indexOf('\n', start).takeIf { it >= 0 }?.plus(1) ?: return@repeat }
        val end = text.indexOf('\n', start).takeIf { it >= 0 } ?: text.length
        reveal(TextRange((start + (column - 1).coerceAtLeast(0)).coerceAtMost(end)))
    }

    /**
     * Selects [range] and shows it.
     */
    fun reveal(range: TextRange) {
        draft.edit { selection = range }
        isRevealing = true
    }

    fun onRevealed() {
        isRevealing = false
    }
}
