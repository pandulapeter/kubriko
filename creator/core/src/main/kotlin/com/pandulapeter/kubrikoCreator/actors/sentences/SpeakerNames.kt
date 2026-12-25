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

import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberNaming
import java.text.Normalizer

/**
 * The names a script gives to who isn't in the cast yet, and the members of the cast they become.
 */
public object SpeakerNames {

    /**
     * Whether [text] may well be what a character is called: a few words starting with capitals, none of which a script starts its
     * headings and remarks with ("Note:", "INT. HOUSE", "CUT TO:").
     */
    internal fun isLikely(text: String): Boolean {
        val words = text.split(' ')
        return words.size <= MOST_WORDS && words.first().first().isUpperCase() &&
            words.withIndex().all { (index, word) -> word.isNameWord(isFirst = index == 0) } &&
            words.first().asWord() !in NOT_NAMES && words.last().asWord() !in NOT_NAMES && "AND" !in words
    }

    /**
     * The member of the cast a script's [speaker] becomes, of [actorType], called nothing among [takenNames]. What it is called in a
     * script keeps being read as it, since that is its title where it can't be its name.
     */
    public fun memberCalled(speaker: String, actorType: String, takenNames: Collection<String>): CastMemberDefinition {
        val title = if (speaker.any(Char::isLowerCase)) speaker else speaker.lowercase().split(' ').withIndex().joinToString(" ") { (index, word) -> if (index > 0 && word in SMALL_WORDS) word else word.capitalized() }
        val base = Normalizer.normalize(title, Normalizer.Form.NFD).split(' ', '-').joinToString("") { word -> word.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }.capitalized() }
        // A name that can't be one with a number after it either can't be made one by counting on.
        val name = CastMemberNaming.freeName(base.takeIf { CastMemberNaming.isValid("${it}2") } ?: CastMemberNaming.DEFAULT_NAME, takenNames)
        return CastMemberDefinition(name = name, actorType = actorType, title = title.takeIf { it != name })
    }

    private fun String.isNameWord(isFirst: Boolean) = when {
        endsWith('.') -> asWord() in HONORIFICS
        !isFirst && (this in SMALL_WORDS || all(Char::isDigit)) -> isNotEmpty()
        else -> WORD.matches(this) && first().isUpperCase()
    }

    private fun String.asWord() = trimEnd('.').lowercase()

    private fun String.capitalized() = replace(FIRST_LETTERS) { it.value.uppercase() }

    private const val MOST_WORDS = 4
    private val WORD = Regex("\\p{L}[\\p{L}\\p{N}'’-]*")

    /**
     * The letters a name in small ones is capitalized at: "o'brien-smith" as "O'Brien-Smith".
     */
    private val FIRST_LETTERS = Regex("^\\p{L}['’]\\p{L}|(?:^|-)\\p{L}")
    private val SMALL_WORDS = setOf("the", "of", "de", "del", "da", "di", "la", "le", "van", "von")
    private val HONORIFICS = setOf("mr", "mrs", "ms", "dr", "st", "prof", "sr", "jr")

    /**
     * What a line of a script starts or ends with where it is about the script rather than someone speaking.
     */
    private val NOT_NAMES = setOf(
        "act", "scene", "chapter", "part", "episode", "prologue", "epilogue", "intro", "outro", "opening", "ending", "end", "title", "author", "by", "draft", "version", "date", "summary", "synopsis",
        "int", "ext", "setting", "location", "place", "time", "day", "night", "morning", "evening", "later", "continuous", "meanwhile", "stage", "characters", "cast",
        "cut", "to", "in", "out", "fade", "dissolve", "transition", "montage", "flashback", "camera", "music", "sound", "sfx", "beat", "pause", "silence", "narration",
        "note", "notes", "todo", "warning", "important", "example", "option", "options", "choice", "choices", "section", "conversation", "if", "when", "else", "otherwise", "repeat", "with",
    )
}
