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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.opensSection
import com.pandulapeter.kubrikoCreator.actors.sentences.SentenceWriter
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Reads pages made at random, with sections, conditions, headings, and remarks that can't be read anywhere in them, written with
 * ends, by indentation, with both, and with ends for only some of what is indented: every Block has to end up under just what it was written under, or as a note or left out
 * if that can't be read.
 */
class WrittenPageLayoutsTest {
    private val ball = ActorTypeDefinition("Ball", properties = listOf(PropertyDefinition.Number("hp")))
    private val scope = BlockScope.of(ball, listOf(ball))

    /**
     * A sentence [isRead] or not, with what is in its section, and in the part after its else, if it has them.
     */
    private class Written(val text: String, val isRead: Boolean, val inside: List<Written>? = null, val elseText: String? = null, val afterElse: List<Written> = emptyList(), val isEnded: Boolean = false)

    private enum class Layout(val hasEnds: Boolean, val isIndented: Boolean) { ENDS(true, false), INDENTED(false, true), BOTH(true, true), SOME_ENDS(false, true) }

    @Test
    fun everyBlockStaysUnderWhatItWasWrittenUnder() = repeat(PAGES) { seed ->
        val random = Random(seed)
        val page = PageMaker(random)
        val events = List(random.nextInt(1, 4)) { index -> Written(if (index == 0 || random.nextBoolean()) "Every frame" else page.unreadHeading(), isRead = true, page.lines(depth = 0)) }
        Layout.entries.forEach { layout ->
            val text = events.joinToString("\n") { event -> (listOf(event.text) + event.inside.orEmpty().flatMap { it.linesIn(layout, indent = 1) }).joinToString("\n") }
            val read = WrittenPageReader(ball, scope, KeyChoice::composeKeyName).read(text, into = null, gap = 0)
            val expected = events.filter { it.text == "Every frame" }.map { event -> event.inside.orEmpty().flatMap { it.placesUnder(emptyList()) } }
            assertEquals(expected, read.events.map { placesOf(it.blocks) }, "Page $seed, $layout:\n$text")
        }
    }

    private class PageMaker(private val random: Random) {
        /**
         * The last number written, each only once, and none of them the one with a singular.
         */
        private var count = 1

        fun unreadHeading() = listOf("When it collides with Brick", "When the boss arrives", "While the player runs", "While Fire is held").random(random)

        fun lines(depth: Int): List<Written> = List(random.nextInt(1, 4)) { line(depth) } + Written("Set hp to ${++count}", isRead = true)

        private fun line(depth: Int): Written = when (if (depth == MAXIMUM_DEPTH) random.nextInt(4) else random.nextInt(8)) {
            0, 1, 2 -> Written("Set hp to ${++count}", isRead = true)
            3 -> Written(listOf("Greet the player", "With luck this is enough", "Routine checks go here").random(random), isRead = false)
            4 -> Written("If hp is less than ${++count}", isRead = true, lines(depth + 1), listOf(null, "Otherwise", "Else", "Else if the boss sleeps").random(random), lines(depth + 1), random.nextBoolean())
            5 -> Written("Repeat ${++count} times", isRead = true, lines(depth + 1), isEnded = random.nextBoolean())
            6 -> Written("If the boss is angry", isRead = false, lines(depth + 1), listOf(null, "Otherwise").random(random), lines(depth + 1), random.nextBoolean())
            else -> Written("Repeat until it rains", isRead = false, lines(depth + 1), isEnded = random.nextBoolean())
        }
    }

    private fun Written.linesIn(layout: Layout, indent: Int): List<String> {
        val spaces = if (layout.isIndented) "    ".repeat(indent) else ""
        if (inside == null) return listOf(spaces + text)
        return listOf(spaces + text) + inside.flatMap { it.linesIn(layout, indent + 1) } +
            (if (elseText == null) emptyList() else listOf(spaces + elseText) + afterElse.flatMap { it.linesIn(layout, indent + 1) }) +
            if (layout.hasEnds || (layout == Layout.SOME_ENDS && isEnded)) listOf(spaces + "End") else emptyList()
    }

    /**
     * Each Block without a section that is to be read, after what it is under.
     */
    private fun Written.placesUnder(around: List<String>): List<List<String>> = when {
        !isRead -> emptyList()
        inside == null -> listOf(around + text)
        else -> inside.flatMap { it.placesUnder(around + text) } + if (elseText == "Otherwise" || elseText == "Else") afterElse.flatMap { it.placesUnder(around + "$text, otherwise") } else emptyList()
    }

    private fun placesOf(blocks: List<BlockDefinition>): List<List<String>> {
        val writer = SentenceWriter(scope)
        val around = ArrayDeque<String>()
        return blocks.mapNotNull { block ->
            when {
                block == BlockDefinition.End -> null.also { around.removeLast() }
                block == BlockDefinition.Else -> null.also { around.addLast(around.removeLast() + ", otherwise") }
                block.opensSection -> null.also { around.addLast(writer.sentenceOf(block).english) }
                block is BlockDefinition.SetNumber && block.value is NumberValue.Fixed -> around + writer.sentenceOf(block).english
                else -> null
            }
        }
    }

    private companion object {
        const val PAGES = 400
        const val MAXIMUM_DEPTH = 3
    }
}
