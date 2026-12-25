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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.opensSection
import com.pandulapeter.kubrikoCreator.actors.sentences.BlockPhrase
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceReader

/**
 * A line of a pasted text, without what a list starts it with.
 *
 * @param number Which line of the text it is, from 0.
 * @param holdsLines Whether the next line is further in.
 */
internal class WrittenSourceLine(val number: Int, val indent: Int, val text: String, val holdsLines: Boolean) {
    val isEnd = text.trimEnd('.').equals(END, ignoreCase = true)
    val isElse = text.trimEnd('.', ':').lowercase() in ELSES
    val firstWord = wordStarting(text)

    /**
     * Whether it starts as a choice of a conversation does, which nothing else reads.
     */
    val isChoice = firstWord == CHOICE || text.startsWith('>')

    /**
     * Whether it starts as what holds the lines further in does, rather than as a remark or a stage direction such as "When the
     * door opens, they look up.", for a script, whose layout moves what is said in without anything holding it.
     */
    val startsAsSection = isChoice || isElse || firstWord in ELSES || firstWord == IF || (firstWord in SECTION_STARTS && text.last() !in ".!?")

    /**
     * What it can be, with or without the colon it ends in.
     */
    fun readBy(reader: SentenceReader): List<BlockDefinition> = reader.read(text).ifEmpty { if (text.endsWith(':')) reader.read(text.trimEnd(':')) else emptyList() }

    /**
     * Whether it can be a Block opening a section.
     */
    fun opensSectionReadBy(reader: SentenceReader): Boolean = (firstWord in SECTION_STARTS || isChoice) && readBy(reader).any { it.opensSection }

    companion object {
        private val END = BlockPhrase.END.english
        val ELSES = setOf(BlockPhrase.ELSE.english.lowercase(), "else")
        val IF = wordStarting(BlockPhrase.IF.english)
        private val CHOICE = wordStarting(BlockPhrase.CHOICE.english)

        /**
         * What the sentences of the Blocks opening a section start with, and those of them a remark hardly does.
         */
        val SECTION_STARTS = listOf(BlockPhrase.IF, BlockPhrase.WHEN, BlockPhrase.REPEAT, BlockPhrase.WITH_EVERY).mapTo(HashSet()) { wordStarting(it.english) }
        val PLAIN_SECTION_STARTS = SECTION_STARTS - wordStarting(BlockPhrase.WITH_EVERY.english)

        val CONDITION_STARTS = setOf(BlockPhrase.IF, BlockPhrase.WHEN).mapTo(HashSet()) { wordStarting(it.english) }

        fun wordStarting(text: String) = text.substringBefore(' ').trimEnd(':', ',').lowercase()
    }
}

/**
 * The lines under [heading], which is that of [event], or of nothing the type can have; those before the first have neither.
 */
internal class WrittenSourcePart(val event: EventDefinition?, val heading: String?, val lines: MutableList<WrittenSourceLine> = mutableListOf())
