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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.sentences.ScriptSpeakers

/**
 * A screenplay's dialogue pasted into a conversation: who speaks on a line alone, and what they say under it, up to an empty line.
 */
internal object WrittenScript {

    /**
     * A line of a pasted text that isn't empty, [indent] in, without what a list starts it with.
     */
    data class Line(val number: Int, val indent: Int, val text: String)

    /**
     * [lines] with what is said under each cue on the cue's own, "Smith: What do you want?", where [scope] tells who can speak. How it
     * is said, in parentheses, stays a line before it, which is read as a note.
     */
    fun withCuesJoined(lines: List<Line>, scope: BlockScope): List<Line> = buildList {
        var index = 0
        while (index < lines.size) {
            val line = lines[index++]
            val cue = ScriptSpeakers.cueIn(line.text, scope)
            val said = if (cue == null) emptyList() else lines.drop(index).withIndex().takeWhile { (offset, next) -> next.number == line.number + offset + 1 }.map { it.value }
            index += said.size
            val (remarks, speech) = said.partition { it.text.startsWith('(') && it.text.endsWith(')') }
            remarks.forEach { add(it.copy(indent = line.indent)) }
            add(if (speech.isEmpty()) line else line.copy(text = "$cue: ${speech.joinToString(" ") { it.text }}"))
        }
    }
}
