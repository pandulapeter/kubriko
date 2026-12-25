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

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import com.pandulapeter.kubrikoCreator.code.CodeChange
import com.pandulapeter.kubrikoCreator.code.CodeEditing
import com.pandulapeter.kubrikoCreator.code.CodeHistory
import com.pandulapeter.kubrikoCreator.code.CodeLanguage
import com.pandulapeter.kubrikoCreator.ui.isPrimaryModifierPressed
import com.pandulapeter.kubrikoCreator.ui.toHistoryStep

/**
 * Does what a key asks for wherever the focus is in the code editor: saving and undoing, returning whether it was such a key.
 */
internal fun CodeEditorState.onFileKey(event: KeyEvent): Boolean {
    if (event.type != KeyEventType.KeyDown || event.isAltPressed || !event.isPrimaryModifierPressed) return false
    val isUndo = event.toHistoryStep()
    when {
        event.key == Key.S && !event.isShiftPressed -> save()
        isUndo != null -> if (isUndo) undo() else redo()
        else -> return false
    }
    return true
}

/**
 * Does what a key pressed in the code asks for besides typing: [onFileKey], commenting, and indenting, returning whether it was
 * such a key. Escape closes the find bar, and is left to others while that is closed.
 */
internal fun CodeEditorState.onKey(event: KeyEvent, language: CodeLanguage): Boolean {
    if (event.type != KeyEventType.KeyDown || event.isAltPressed) return false
    if (event.isPrimaryModifierPressed) {
        return when {
            event.key == Key.Slash && language.lineComment != null -> true.also { change { text, start, end -> CodeEditing.toggleComment(text, start, end, language.lineComment.orEmpty()) } }
            else -> onFileKey(event)
        }
    }
    return when (event.key) {
        Key.Enter, Key.NumPadEnter -> true.also { change { text, start, end -> CodeEditing.lineBreak(text, start, end, CodeEditing.indentationOf(text)) } }
        Key.Tab -> true.also {
            change { text, start, end ->
                val indentation = CodeEditing.indentationOf(text)
                if (event.isShiftPressed) CodeEditing.unindent(text, start, end, indentation) else CodeEditing.indent(text, start, end, indentation)
            }
        }
        Key.Escape -> find.isOpen.also { if (it) find.close() }
        else -> false
    }
}

private fun CodeEditorState.change(changeOf: (text: String, start: Int, end: Int) -> CodeChange) {
    val selection = draft.selection
    apply(changeOf(draft.text.toString(), selection.min, selection.max))
}

/**
 * Notes what is typed in [history], and puts a closing bracket typed first in its line as far in as the line of the one it
 * closes.
 */
internal class CodeTyping(
    private val history: CodeHistory,
) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        indentClosingBracket()
        history.onChanged(originalText.toString(), originalSelection.min, originalSelection.max, asCharSequence().toString())
    }

    private fun TextFieldBuffer.indentClosingBracket() {
        if (changes.changeCount != 1 || !originalSelection.collapsed || !selection.collapsed) return
        val typed = changes.getRange(0)
        if (typed.length != 1 || changes.getOriginalRange(0).length != 0 || selection.start != typed.max) return
        val change = CodeEditing.unindentForClosing(asCharSequence().toString(), typed.min) ?: return
        replace(change.start, change.end, change.replacement)
        selection = TextRange(change.selectionStart)
    }
}
