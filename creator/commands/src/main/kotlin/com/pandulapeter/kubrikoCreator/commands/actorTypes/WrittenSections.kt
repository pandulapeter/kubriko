/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.ELSES
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.IF
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.PLAIN_SECTION_STARTS
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.SECTION_STARTS

/**
 * The sections open where a line of a pasted text is. Without any end written ([hasEnds]), a line no further in than the one that
 * opened a section ends it. One opened by a line that is no Block ([isUnread]) holds only notes, since what is in it would run
 * whatever that line said.
 */
internal class WrittenSections(private val hasEnds: Boolean) {

    /**
     * What ends a section: an end of its own, a line no longer further in, or the end of the section it is in, if there are too few
     * ends for it to have one.
     */
    private enum class EndedBy { ITS_END, INDENT, OUTER_END }

    private class Section(val indent: Int, var takesElse: Boolean, val isUnread: Boolean, val endedBy: EndedBy)

    private val open = ArrayDeque<Section>()
    val depth get() = open.size
    val takesElse get() = open.lastOrNull()?.takesElse == true
    val isUnread get() = open.lastOrNull()?.isUnread == true

    /**
     * Ends the sections [line] is no longer in by how far in it is, returning how many of them Blocks opened. An else goes on with
     * the one it is as far in as.
     */
    fun endedBefore(line: WrittenSourceLine): Int {
        var ended = 0
        while (true) {
            val last = open.lastOrNull() ?: break
            if (last.endedBy != EndedBy.INDENT || line.indent > last.indent || (line.indent == last.indent && line.isElse && last.takesElse)) break
            open.removeLast()
            if (!last.isUnread) ended++
        }
        return ended
    }

    fun open(indent: Int, isIf: Boolean) {
        open.addLast(Section(indent, takesElse = isIf, isUnread = false, endedBy = if (hasEnds) EndedBy.ITS_END else EndedBy.INDENT))
    }

    /**
     * Opens a section for a [line] that is no Block, if it holds lines or starts as one that would. It has an end of its own only
     * if [endsAfter] it there are more than the open sections and the [openedAfter] it need.
     */
    fun openUnread(line: WrittenSourceLine, endsAfter: Int, openedAfter: Int) {
        val isElse = line.firstWord in ELSES
        val hasOwnEnd = endsAfter > open.count { it.endedBy == EndedBy.ITS_END } + openedAfter
        val endedBy = when {
            hasOwnEnd && (line.holdsLines || line.firstWord in SECTION_STARTS) -> EndedBy.ITS_END
            hasEnds && isElse && takesElse -> EndedBy.OUTER_END
            line.holdsLines -> EndedBy.INDENT
            hasEnds && (isElse || line.firstWord in PLAIN_SECTION_STARTS) -> EndedBy.OUTER_END
            else -> return
        }
        open.addLast(Section(line.indent, takesElse = isElse || line.firstWord == IF, isUnread = true, endedBy))
    }

    fun goOnAsElse() {
        open.last().takesElse = false
    }

    /**
     * Ends the section whose end is written, with those in it that have none, returning whether a Block opened it.
     */
    fun end(): Boolean {
        while (true) {
            val last = open.removeLastOrNull() ?: return false
            if (last.endedBy == EndedBy.ITS_END) return !last.isUnread
        }
    }

    /**
     * Ends every section, returning how many of them Blocks opened.
     */
    fun endAll(): Int = open.count { !it.isUnread }.also { open.clear() }
}
