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
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock

/**
 * The sections a conversation a text is read into has, and what those of the text are called where it has one of their names already.
 *
 * @param all Every one that can be gone to, as it is called in the end.
 * @param there Those that were there before.
 * @param newNames What those of the text with a name among [there] are called instead.
 */
internal class WrittenSectionNames private constructor(val all: Set<String>, private val there: Set<String>, private val newNames: Map<String, String>) {

    /**
     * These with only those [written] turned out to be sections, by the names they have in the end.
     */
    fun keeping(written: List<String>) = WrittenSectionNames(there + written, there, newNames.filterValues { it in written })

    /**
     * [block] naming its section as it is called in the end.
     */
    fun renamed(block: BlockDefinition): BlockDefinition = when (block) {
        is ConversationBlock.Section -> newNames[block.name]?.let { block.copy(name = it) } ?: block
        is ConversationBlock.GoToSection -> newNames[block.name]?.let { block.copy(name = it) } ?: block
        else -> block
    }

    /**
     * The line [text] as it is once it is [block], which [renamed] made.
     */
    fun textOf(text: String, block: BlockDefinition): String {
        val name = (block as? ConversationBlock.Section)?.name ?: (block as? ConversationBlock.GoToSection)?.name
        val (old, new) = newNames.entries.firstOrNull { it.value == name && it.key in text } ?: return text
        return text.substringBeforeLast(old) + new + text.substringAfterLast(old)
    }

    companion object {
        val NONE = WrittenSectionNames(emptySet(), emptySet(), emptyMap())

        /**
         * @param written What the text calls its sections.
         * @param there What those of the conversation it is read into are called.
         */
        fun of(written: List<String>, there: List<String>): WrittenSectionNames {
            val taken = (written + there).toMutableSet()
            val newNames = written.distinct().filter { it.isNotEmpty() && it in there }.associateWith { name -> generateSequence(2) { it + 1 }.map { "$name $it" }.first(taken::add) }
            return WrittenSectionNames(there.toSet() + written.map { newNames[it] ?: it }, there.toSet(), newNames)
        }
    }
}
