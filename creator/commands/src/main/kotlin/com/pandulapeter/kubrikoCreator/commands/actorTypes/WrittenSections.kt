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

import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.CONDITION_STARTS
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.ELSES
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.IF
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.PLAIN_SECTION_STARTS

/**
 * The sections open where a line of a pasted text is. Without any end written ([hasEnds]), a line no further in than the one that
 * opened a section ends it. One opened by a line that is no Block ([isUnread]) holds only notes, since what is in it would run
 * whatever that line said.
 *
 * @param isIndented Whether how far in the lines are tells which hold others.
 * @param isScript Whether they are a conversation's, where a remark or a stage direction holds nothing, however far in what is said
 *   after it is.
 */
internal class WrittenSections(private val hasEnds: Boolean, private val isIndented: Boolean, private val isScript: Boolean) {

    /**
     * What ends a section: an end of its own, a line no longer further in, or the end of the section it is in.
     */
    private enum class EndedBy { ITS_END, INDENT, OUTER_END }

    /**
     * @param isBlocks Whether a Block opened it, which needs an end Block.
     * @param isUnread Whether what is in it can only be notes.
     */
    private class Section(val indent: Int, var takesElse: Boolean, val isBlocks: Boolean, val isUnread: Boolean, val endedBy: EndedBy)

    private val open = ArrayDeque<Section>()
    val depth get() = open.count { it.isBlocks || it.isUnread }
    val takesElse get() = open.lastOrNull()?.takesElse == true
    val isUnread get() = open.lastOrNull()?.isUnread == true

    /**
     * Ends the sections [line] is no longer in by how far in it is, with those in them that would end with them, returning how many
     * of them Blocks opened. An else goes on with the one it is as far in as.
     */
    fun endedBefore(line: WrittenSourceLine): Int {
        var ended = 0
        while (true) {
            val index = open.indexOfLast { it.endedBy != EndedBy.OUTER_END }
            val section = open.getOrNull(index) ?: break
            if (section.endedBy != EndedBy.INDENT || line.indent > section.indent) break
            val goesOn = line.indent == section.indent && line.isElse && (section.takesElse || open.last().let { it.indent == line.indent && it.takesElse })
            while (open.size > index + (if (goesOn) 1 else 0) && !(goesOn && open.last().indent == line.indent)) {
                if (open.removeLast().isBlocks) ended++
            }
            if (goesOn) break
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
        open.addLast(Section(line.indent, takesElse = isIf, isBlocks = true, isUnread = false, endedBy))
    }

    /**
     * Has the end written for a [line] that is a Block without a section end nothing else.
     */
    fun openForItsEnd(line: WrittenSourceLine) {
        open.addLast(Section(line.indent, takesElse = false, isBlocks = false, isUnread = isUnread, EndedBy.ITS_END))
    }

    /**
     * Opens a section for a [line] that is no Block, if it holds lines, has an end, or starts as one that would. Where nothing around
     * it ends one without an end, only a condition opens one, and only if
     * nothing tells what is under it: up to an end for nothing else, or the last line.
     */
    fun openUnread(line: WrittenSourceLine, hasEnd: Boolean) {
        if (isScript && !hasEnd && !line.startsAsSection) return
        val isElse = line.firstWord in ELSES
        val isInSection = open.any { it.endedBy != EndedBy.OUTER_END }
        val endedBy = when {
            hasEnd -> EndedBy.ITS_END
            isElse && takesElse && open.last().let { it.endedBy != EndedBy.INDENT && line.indent <= it.indent } -> EndedBy.OUTER_END
            line.holdsLines -> EndedBy.INDENT
            !hasEnds -> return
            isInSection && (isElse || line.firstWord in PLAIN_SECTION_STARTS) -> EndedBy.OUTER_END
            !isInSection && !isIndented && (isElse || line.firstWord in CONDITION_STARTS) -> EndedBy.OUTER_END
            else -> return
        }
        open.addLast(Section(line.indent, takesElse = isElse || line.firstWord == IF, isBlocks = false, isUnread = true, endedBy))
    }

    fun goOnAsElse() {
        open.last().takesElse = false
    }

    /**
     * Ends the section whose end is written, with those in it that have none, returning whether a Block opened each, the one in all
     * the others last. An end for none of them ends what can't be read.
     */
    fun end(): List<Boolean> {
        if (open.none { it.endedBy == EndedBy.ITS_END }) {
            while (isUnread) open.removeLast()
            return emptyList()
        }
        return buildList {
            do {
                val last = open.removeLast()
                add(last.isBlocks)
            } while (last.endedBy != EndedBy.ITS_END)
        }
    }

    /**
     * Ends every section, returning how many of them Blocks opened.
     */
    fun endAll(): Int = open.count { it.isBlocks }.also { open.clear() }
}
