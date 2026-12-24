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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.sentences.EventPhrase
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceReader
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.SECTION_STARTS
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.wordStarting

/**
 * Tells the headings of a pasted text from its other lines. One that can't be read is told too, since what is under it would
 * otherwise go to the Event above it.
 *
 * @param scope What the type's Blocks can refer to.
 * @param firstScope What those before the first heading can.
 */
internal class WrittenHeadings(
    private val scope: BlockScope,
    private val firstScope: BlockScope,
    private val keyName: (KeyChoice) -> String,
) {
    fun partsOf(lines: List<WrittenSourceLine>): List<WrittenSourcePart> {
        val reader = SentenceReader(scope, keyName)
        val leastIndent = lines.minOfOrNull { it.indent } ?: 0
        // Only what isn't indented can be a heading, as nothing on a page holds an Event.
        val headings = lines.map { line -> if (line.indent == leastIndent) reader.readHeading(line.text.trimEnd(':')) else null }
        val areHeadingsIndented = lines.indices.any { headings[it] != null && lines[it].holdsLines }
        val parts = mutableListOf<WrittenSourcePart>()
        lines.forEachIndexed { index, line ->
            val event = headings[index]
            val under = lines.subList(index + 1, lines.size).let { after -> after.take(after.indices.firstOrNull { headings[index + 1 + it] != null } ?: after.size) }
            val isUnread = event == null && line.indent == leastIndent && line.looksLikeHeading(under, areHeadingsIndented) &&
                (areHeadingsIndented || parts.lastOrNull()?.lines.orEmpty().openedSections <= 0) &&
                line.readBy(SentenceReader(parts.lastOrNull()?.event?.let(scope::forEvent) ?: firstScope, keyName)).isEmpty()
            when {
                event != null || isUnread -> parts += WrittenSourcePart(event, line.text)
                parts.isEmpty() -> parts += WrittenSourcePart(event = null, heading = null, lines = mutableListOf(line))
                else -> parts.last().lines += line
            }
        }
        return parts
    }

    /**
     * Whether what can't be read as a heading was meant as one: it says what one of them does but for what it names, or it starts
     * as those about something that happens do and no end [under] it is its own, or it holds lines, as the page's own headings do
     * ([areHeadingsIndented]) or starting as one.
     */
    private fun WrittenSourceLine.looksLikeHeading(under: List<WrittenSourceLine>, areHeadingsIndented: Boolean): Boolean = when {
        HEADINGS.any { it.matches(text.trimEnd(':', '.')) } -> true
        firstWord == HAPPENING_START && under.openedSections >= 0 -> true
        else -> holdsLines && (firstWord in HEADING_STARTS - HAPPENING_START || (areHeadingsIndented && firstWord !in SECTION_STARTS))
    }

    /**
     * How many more sections these seem to open than they end.
     */
    private val List<WrittenSourceLine>.openedSections get() = count { it.firstWord in SECTION_STARTS } - count { it.isEnd }

    private companion object {
        val WORDED = EventPhrase.entries - EventPhrase.WHILE_IN_STATE
        val HEADING_STARTS = WORDED.mapTo(HashSet()) { wordStarting(it.english) }
        val HAPPENING_START = wordStarting(EventPhrase.GAME_STARTED.english)

        /**
         * The headings with anything where they name something, and limited to any state.
         */
        val HEADINGS = WORDED.map { phrase ->
            Regex(phrase.english.split(Regex("%[0-9]\\\$s")).joinToString(".+") { Regex.escape(it) } + "(, while .+)?", RegexOption.IGNORE_CASE)
        }
    }
}
