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
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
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
    /**
     * Whether what is read is a conversation's, which has no other Events than conversations: what would be the heading of another,
     * such as "While they talk the fire dies", is a line like the others.
     */
    private val isScript = scope.typeName == Conversations.TYPE_NAME

    fun partsOf(lines: List<WrittenSourceLine>): List<WrittenSourcePart> {
        val reader = SentenceReader(scope, keyName)
        val leastIndent = lines.minOfOrNull { it.indent } ?: 0
        // Only what isn't indented can be a heading, as nothing on a page holds an Event.
        val headings = lines.map { line -> if (line.indent == leastIndent) reader.readHeading(line.text.trimEnd(':'))?.takeIf { !isScript || it.type == EventType.CONVERSATION } else null }
        val areHeadingsIndented = lines.indices.any { headings[it] != null && lines[it].holdsLines }
        fun mayBeHeading(line: WrittenSourceLine) = line.indent == leastIndent && line.looksLikeHeading(areHeadingsIndented)
        val parts = mutableListOf<WrittenSourcePart>()
        val starts = lines.indices.filter { headings[it] != null }
        (listOf(0) + starts).distinct().zip(starts.dropWhile { it == 0 } + lines.size).forEach { (from, to) ->
            val first = headings.getOrNull(from)
            if (first != null) parts += WrittenSourcePart(first, lines[from].text) else parts += WrittenSourcePart(event = null, heading = null)
            // Up to the next heading that can be read, those that can't are told by what the lines there pair as.
            val under = lines.subList(if (first == null) from else from + 1, to)
            val blockReader = SentenceReader(first?.let(scope::forEvent) ?: firstScope, keyName)
            val outline = WrittenOutline.of(under, ::mayBeHeading) { it.opensSectionReadBy(blockReader) }
            under.forEachIndexed { index, line ->
                val isUnread = mayBeHeading(line) && !outline.hasEnd(index) && !outline.isInSection(index) && line.readBy(blockReader).isEmpty()
                if (isUnread) parts += WrittenSourcePart(event = null, line.text) else parts.last().lines += line
            }
        }
        return parts.filterNot { it.heading == null && it.lines.isEmpty() }
    }

    /**
     * Whether what can't be read as a heading was meant as one: it says what one of them does but for what it names, or it starts
     * as those about something that happens do without going on to say what then, or it holds lines, as the page's own headings do
     * ([areHeadingsIndented]) or starting as one.
     */
    private fun WrittenSourceLine.looksLikeHeading(areHeadingsIndented: Boolean): Boolean = when {
        isScript -> CONVERSATION_WITH.matches(text.trimEnd(':', '.')) || (text.startsWith(CONVERSATION, ignoreCase = true) && namesSomething && text[CONVERSATION.length].isUpperCase())
        HEADINGS.any { it.matches(text.trimEnd(':', '.')) } || namesSomething -> true
        firstWord in HAPPENING_STARTS && ',' !in text.replace(LIMITED, "") -> true
        else -> holdsLines && (firstWord in HEADING_STARTS || (areHeadingsIndented && firstWord !in SECTION_STARTS))
    }

    /**
     * Whether it is the heading of a routine, a custom Block, or a conversation, whose name is the user's, rather than a remark about
     * them: the name is one word, a few starting with a capital, or ends in a heading's colon.
     */
    private val WrittenSourceLine.namesSomething: Boolean
        get() {
            val name = NAMED.firstOrNull { text.startsWith(it, ignoreCase = true) }?.let { text.replace(LIMITED, "").drop(it.length) }.orEmpty()
            val words = name.split(' ').size
            return name.isNotEmpty() && (words == 1 || (words <= MOST_WORDS_IN_NAME && name.first().isUpperCase()) || text.endsWith(':'))
        }

    private companion object {
        val WORDED = EventPhrase.entries - EventPhrase.WHILE_IN_STATE
        val HEADING_STARTS = WORDED.mapTo(HashSet()) { wordStarting(it.english) }
        val HAPPENING_STARTS = listOf(EventPhrase.GAME_STARTED, EventPhrase.KEY_HELD).mapTo(HashSet()) { wordStarting(it.english) }

        const val MOST_WORDS_IN_NAME = 3
        val CONVERSATION = EventPhrase.CONVERSATION.english.substringBefore('%')
        val NAMED = listOf(EventPhrase.ROUTINE, EventPhrase.CUSTOM_BLOCK).map { it.english.substringBefore('%') } + CONVERSATION

        /**
         * What a heading limited to a state ends in.
         */
        val LIMITED = Regex(", while [^,]+$", RegexOption.IGNORE_CASE)

        /**
         * The headings with anything where they name something, and limited to any state.
         */
        val HEADINGS = (WORDED - setOf(EventPhrase.ROUTINE, EventPhrase.CUSTOM_BLOCK, EventPhrase.CONVERSATION)).map(::anyLike)
        val CONVERSATION_WITH = anyLike(EventPhrase.CONVERSATION_WITH)

        fun anyLike(phrase: EventPhrase) = Regex(phrase.english.split(Regex("%[0-9]\\\$s")).joinToString(".+") { Regex.escape(it) } + "(, while .+)?", RegexOption.IGNORE_CASE)
    }
}
