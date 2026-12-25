/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * Where the story of the running game is, as the game told it.
 *
 * @param storylines Every storyline of the game, in the order it told them.
 * @param conversation The conversation being held, or null while there is none.
 */
public data class StoryReading(
    val storylines: List<Storyline> = emptyList(),
    val conversation: Conversation? = null,
) {

    /**
     * A storyline and its facts.
     *
     * @param beat The beat the story is at, or null before its first one and once it [isOver].
     */
    public data class Storyline(
        val name: String,
        val beat: String? = null,
        val isOver: Boolean = false,
        val facts: List<Fact> = emptyList(),
    )

    /**
     * What a storyline remembers under [name], as a text.
     */
    public data class Fact(
        val name: String,
        val value: String,
    )

    /**
     * A conversation being held.
     *
     * @param speaker Who says [line], or null for a narrator or nobody.
     * @param line What is being said, or null while nothing is.
     * @param choices What the player can choose from, if anything.
     */
    public data class Conversation(
        val name: String,
        val speaker: String? = null,
        val line: String? = null,
        val choices: List<String> = emptyList(),
    )

    public companion object {
        internal const val BEAT = "beat/"
        private const val FACT = "fact/"
        internal const val CONVERSATION = "conversation"
        internal const val SPEAKER = "conversation/speaker"
        internal const val LINE = "conversation/line"
        internal const val CHOICE = "conversation/choice/"

        /**
         * What the game tells instead of a beat once a story is over, which no beat can be called.
         */
        internal const val OVER = "-"

        internal fun factKey(storyline: String, fact: String) = "$FACT$storyline/$fact"

        /**
         * What [values], told by the game's generated code, say, or null if they say nothing of a story.
         */
        public fun of(values: Map<String, String>): StoryReading? {
            val storylines = values.filterKeys { it.startsWith(BEAT) }.map { (key, beat) ->
                val name = key.removePrefix(BEAT)
                val prefix = factKey(name, "")
                Storyline(
                    name = name,
                    beat = beat.takeIf { it.isNotEmpty() && it != OVER },
                    isOver = beat == OVER,
                    facts = values.filterKeys { it.startsWith(prefix) }.map { (fact, value) -> Fact(fact.removePrefix(prefix), value) },
                )
            }
            val conversation = values[CONVERSATION]?.let { name ->
                Conversation(name, values[SPEAKER], values[LINE], choices = generateSequence(0) { it + 1 }.map { values[CHOICE + it] }.takeWhile { it != null }.filterNotNull().toList())
            }
            return if (storylines.isEmpty() && conversation == null) null else StoryReading(storylines, conversation)
        }
    }
}
