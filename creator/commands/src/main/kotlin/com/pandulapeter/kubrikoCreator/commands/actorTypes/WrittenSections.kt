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

/**
 * The sections open where a line of a pasted text is. Without any end written ([hasEnds]), a line no further in than the one that
 * opened a section ends it. One opened by a line that is no Block ([isUnread]) holds only notes, since what is in it would run
 * whatever that line said.
 */
internal class WrittenSections(private val hasEnds: Boolean) {

    /**
     * What ends a section: an end of its own, a line no longer further in, or the end of the section it is in.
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

    /**
     * Opens the section of a [line] that is a Block opening one, an If if [isIf].
     */
    fun open(line: WrittenSourceLine, hasEnd: Boolean, isIf: Boolean) {
        val endedBy = when {
            hasEnd -> EndedBy.ITS_END
            line.holdsLines || !hasEnds -> EndedBy.INDENT
            else -> EndedBy.OUTER_END
        }
        open.addLast(Section(line.indent, takesElse = isIf, isUnread = false, endedBy))
    }

    /**
     * Opens a section for a [line] that is no Block, if it holds lines, has an end, or starts as one that would while there is a
     * section around it to end it.
     */
    fun openUnread(line: WrittenSourceLine, hasEnd: Boolean) {
        val isElse = line.firstWord in ELSES
        val isInSection = open.any { it.endedBy == EndedBy.ITS_END }
        val endedBy = when {
            hasEnd -> EndedBy.ITS_END
            isElse && isInSection -> EndedBy.OUTER_END
            line.holdsLines -> EndedBy.INDENT
            isInSection && line.firstWord in PLAIN_SECTION_STARTS -> EndedBy.OUTER_END
            else -> return
        }
        open.addLast(Section(line.indent, takesElse = isElse || line.firstWord == IF, isUnread = true, endedBy))
    }

    fun goOnAsElse() {
        open.last().takesElse = false
    }

    /**
     * Ends the section whose end is written, with those in it that have none, returning whether a Block opened each, the one in all
     * the others last. There are none if the end is for nothing.
     */
    fun end(): List<Boolean> {
        if (open.none { it.endedBy == EndedBy.ITS_END }) return emptyList()
        return buildList {
            do {
                val last = open.removeLast()
                add(!last.isUnread)
            } while (last.endedBy != EndedBy.ITS_END)
        }
    }

    /**
     * Ends every section, returning how many of them Blocks opened.
     */
    fun endAll(): Int = open.count { !it.isUnread }.also { open.clear() }
}
