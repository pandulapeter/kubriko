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
 * A screenplay's dialogue pasted into a conversation: who speaks on a line alone, and what they say under it, up to an empty line, or
 * to a line that is something else, since a text copied from a page may have no empty ones.
 *
 * @param scope What tells who can speak.
 * @param isBlock Whether a line is the sentence of a Block rather than something said.
 */
internal class WrittenScript(private val scope: BlockScope, private val isBlock: (text: String) -> Boolean) {

    /**
     * A line of a pasted text that isn't empty, [indent] in, without what a list starts it with.
     *
     * @param listNumber The number a list starts it with, "2.", which may as well be said, or empty for none.
     */
    data class Line(val number: Int, val indent: Int, val text: String, val listNumber: String = "")

    /**
     * [lines] with what is said under each cue on the cue's own, "Smith: What do you want?". How it is said, in parentheses, becomes
     * a line before it, which is read as a note. The words of someone who isn't in the cast are joined to their cue too, so that they
     * are nobody else's and are read as theirs once the cast has them.
     */
    fun withCuesJoined(lines: List<Line>): List<Line> = buildList {
        val hasEmptyLines = lines.zipWithNext().any { (line, next) -> next.number != line.number + 1 }
        var index = 0
        while (index < lines.size) {
            val line = lines[index++]
            val known = ScriptSpeakers.cueIn(line.text, scope)
            val cue = known ?: ScriptSpeakers.unknownCueIn(line.text, scope)?.takeIf { it.said.isEmpty() && !isBlock(line.text) }
            if (cue == null) {
                add(line)
            } else if (cue.said.isNotEmpty()) {
                cue.directions.forEach { add(line.copy(text = it)) }
                add(if ('(' in line.text.substringBefore(':')) line.copy(text = "${cue.speaker}: ${cue.said}") else line)
            } else {
                val under = lines.subList(index, lines.size).withIndex()
                    .takeWhile { (offset, next) -> next.number == line.number + offset + 1 && !endsSpeechOf(cue, next, lines.getOrNull(index + offset + 1), hasEmptyLines) }
                    .map { it.value }
                val (directions, speech) = under.map { it.under(line) }.withDirectionsJoined().partition { it.text.startsWith('(') && it.text.endsWith(')') }
                if (speech.isEmpty()) {
                    add(line)
                } else {
                    index += under.size
                    cue.directions.forEach { add(line.copy(text = it)) }
                    directions.forEach { add(it.copy(indent = line.indent)) }
                    add(line.copy(text = "${cue.speaker}: ${speech.joinToString(" ") { it.text }}"))
                }
            }
        }
    }

    /**
     * [this] line as it is said under [cue]: a number it starts with is part of it, unless the whole script is a list.
     */
    private fun Line.under(cue: Line) = if (listNumber.isEmpty() || cue.listNumber.isNotEmpty()) this else copy(text = "$listNumber $text")

    /**
     * These lines with each stage direction that goes on over several of them on its first one.
     */
    private fun List<Line>.withDirectionsJoined(): List<Line> = buildList {
        val lines = this@withDirectionsJoined
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val isOpen = line.text.startsWith('(') && ')' !in line.text
            val end = if (isOpen) (index + 1 until lines.size).firstOrNull { ')' in lines[it].text }?.takeIf { lines[it].text.endsWith(')') } else null
            add(if (end == null) line else line.copy(text = lines.subList(index, end + 1).joinToString(" ") { it.text }))
            index = (end ?: index) + 1
        }
    }

    /**
     * Whether [line], under the words of [speaking], is none of them: a Block, or someone else speaking. Someone who isn't in the cast
     * looks like a word that is shouted, so where empty lines tell who speaks they alone do.
     *
     * @param next The line after it.
     */
    private fun endsSpeechOf(speaking: ScriptSpeakers.Cue, line: Line, next: Line?, hasEmptyLines: Boolean): Boolean {
        if (isBlock(line.text)) return true
        ScriptSpeakers.cueIn(line.text, scope)?.let { cue ->
            return cue.said.isNotEmpty() || cue.isInCapitals || line.text.endsWith(':') || (!speaking.isInCapitals && cue.speaker.first().isUpperCase())
        }
        val cue = ScriptSpeakers.unknownCueIn(line.text, scope) ?: return false
        return if (cue.said.isNotEmpty()) cue.isInCapitals || !speaking.isInCapitals else !hasEmptyLines && next?.number == line.number + 1
    }
}
