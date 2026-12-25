/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.code

/**
 * What undoing and redoing step through in the code editor. Typing one character after another, or deleting one after another,
 * is one step until the caret moves elsewhere or a line ends.
 */
public class CodeHistory {
    private val undone = ArrayDeque<Step>()
    private val done = ArrayDeque<Step>()

    /**
     * Notes that [before], in which what is from [selectionStart] to before [selectionEnd] was selected, became [after].
     */
    public fun onChanged(before: String, selectionStart: Int, selectionEnd: Int, after: String) {
        val change = CodeChange.between(before, after) ?: return
        undone.clear()
        val step = Step(change.start, before.substring(change.start, change.end), change.replacement, selectionStart, selectionEnd)
        val last = done.lastOrNull()?.takeIf { it.isTyping && step.isTyping }
        val merged = when {
            last == null -> null
            step.removed.isEmpty() && last.removed.isEmpty() && step.start == last.start + last.added.length -> last.copy(added = last.added + step.added)
            step.added.isEmpty() && last.added.isEmpty() && step.start + step.removed.length == last.start -> last.copy(start = step.start, removed = step.removed + last.removed)
            step.added.isEmpty() && last.added.isEmpty() && step.start == last.start -> last.copy(removed = last.removed + step.removed)
            else -> null
        }
        if (merged != null) done.removeLast()
        done.addLast(merged ?: step)
        if (done.size > MAXIMUM_STEPS) done.removeFirst()
    }

    /**
     * Ends the step being typed, so that what is typed next is one of its own.
     */
    public fun endStep() {
        val last = done.lastOrNull()?.takeIf { it.isTyping } ?: return
        done.removeLast()
        done.addLast(last.copy(isTyping = false))
    }

    /**
     * What takes the last step back, or null if there is none.
     */
    public fun undo(): CodeChange? {
        val step = done.removeLastOrNull() ?: return null
        undone.addLast(step.copy(isTyping = false))
        return CodeChange(step.start, step.start + step.added.length, step.removed, step.selectionStart, step.selectionEnd)
    }

    /**
     * What makes the last step taken back again, or null if there is none.
     */
    public fun redo(): CodeChange? {
        val step = undone.removeLastOrNull() ?: return null
        done.addLast(step)
        return CodeChange(step.start, step.start + step.removed.length, step.added, step.start + step.added.length)
    }

    /**
     * @param isTyping Whether what is typed or deleted next may become a part of it.
     */
    private data class Step(
        val start: Int,
        val removed: String,
        val added: String,
        val selectionStart: Int,
        val selectionEnd: Int,
        val isTyping: Boolean = removed.length + added.length == 1 && added != "\n" && removed != "\n",
    )

    private companion object {
        const val MAXIMUM_STEPS = 1_000
    }
}
