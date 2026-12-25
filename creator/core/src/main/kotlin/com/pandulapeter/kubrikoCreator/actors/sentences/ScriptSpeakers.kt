/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.Speaker

/**
 * What a script written elsewhere calls who speaks in it, besides the words of the sentences: a member of the cast by its title too.
 */
public object ScriptSpeakers {

    /**
     * Who a line of a script has speak.
     *
     * @param speaker What the line calls them.
     * @param directions How it is said, each in its parentheses, without what only says where the voice comes from.
     * @param said What is said on the same line, or empty for a cue alone, whose words are under it.
     */
    public data class Cue(val speaker: String, val directions: List<String>, val said: String) {
        /**
         * Whether [speaker] is all in capitals, as a screenplay's cues are.
         */
        val isInCapitals: Boolean get() = speaker.none(Char::isLowerCase)
    }

    /**
     * Every name with whom it is, read in any case, where the Blocks see [scope].
     */
    public fun namesIn(scope: BlockScope): List<Pair<String, Speaker>> = listOf(
        "Narrator" to Speaker.Narrator,
        "The narrator" to Speaker.Narrator,
        "Player" to Speaker.Player,
        "The player" to Speaker.Player,
        "You" to Speaker.Player,
    ) + scope.cast.values.flatMap { member -> listOfNotNull(member.name, member.title?.ifBlank { null }).distinct().map { it to Speaker.Member(member.name) } }

    /**
     * Who [line] has speak, if it is someone the Blocks know where they see [scope]: their name, with how it is said in parentheses,
     * and then a colon and what is said, or nothing.
     */
    public fun cueIn(line: String, scope: BlockScope): Cue? = namesIn(scope).sortedByDescending { it.first.length }.firstNotNullOfOrNull { (name, _) ->
        if (line.startsWith(name, ignoreCase = true)) AFTER_NAME.matchEntire(line.drop(name.length))?.let { cueOf(line.take(name.length), it.groupValues[1], it.groupValues[2]) } else null
    }

    /**
     * Who [line] has speak as [cueIn] tells, if it is someone the Blocks don't know who may well be a character: what starts it is a
     * name rather than a remark, all in capitals where nothing is said on the line, since a lone word is hardly anyone's name otherwise.
     */
    public fun unknownCueIn(line: String, scope: BlockScope): Cue? {
        if (cueIn(line, scope) != null) return null
        val (name, directions, said) = UNKNOWN.matchEntire(line)?.destructured ?: return null
        return cueOf(name, directions, said).takeIf { SpeakerNames.isLikely(name) && (it.isInCapitals || said.isNotEmpty()) }
    }

    private fun cueOf(name: String, directions: String, said: String) =
        Cue(name, PARENTHESES.findAll(directions).map { it.value }.filterNot { direction -> direction.filter(Char::isLetter).lowercase() in ABOUT_THE_VOICE }.toList(), said.trim())

    private val PARENTHESES = Regex("\\([^)]*\\)")

    /**
     * What may come after a name: parentheses, then a colon and anything.
     */
    private const val REST = "\\s*((?:\\([^)]*\\)\\s*)*)(?::(.*))?"
    private val AFTER_NAME = Regex(REST)
    private val UNKNOWN = Regex("([^\\s(:][^(:]*?)$REST")

    /**
     * The letters of what a screenplay says beside a name that is about where the voice comes from, or that it goes on.
     */
    private val ABOUT_THE_VOICE = setOf("contd", "cont", "continued", "vo", "os", "oc")
}
