/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.code

import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class WordMakingTest {
    private fun namesIn(text: String) = (1..text.lines().size).mapNotNull { line -> WordMaking.declarationAt(text, line)?.let { line to it.name } }

    private fun making(text: String, line: Int, sentence: String, description: String = ""): String {
        val change = WordMaking.giveSentence(text, assertNotNull(WordMaking.declarationAt(text, line)), sentence, description)
        val changed = change.applyTo(text)
        assertEquals(assertNotNull(WordMaking.declarationAt(text, line)).name, changed.substring(change.selectionStart).takeWhile { it.isLetterOrDigit() })
        return changed
    }

    @Test
    fun functionsAndPropertiesAtTheTopLevelAndInClassesAreFound() {
        val text = """
            |package game
            |
            |val gravity: Float = 1f
            |fun Positionable.moveTo(x: Float) = Unit
            |fun <T> any(value: T) = Unit
            |fun interface Rule {
            |    fun holds(): Boolean
            |}
            |class Ball(val size: Float) {
            |    var speed: Float = 1f
            |    fun bounce() {
            |        val local = 1
            |    }
            |}
            |object Sounds {
            |    fun play() = Unit
            |}
            |// fun commented() = Unit
            |val text = "fun quoted()"
        """.trimMargin()
        assertEquals(listOf(3 to "gravity", 4 to "moveTo", 5 to "any", 7 to "holds", 10 to "speed", 11 to "bounce", 19 to "text"), namesIn(text))
        assertNull(WordMaking.declarationAt(text, 100))
    }

    @Test
    fun whatHasASentenceIsLeftOut() {
        assertEquals(
            listOf(5 to "stop"),
            namesIn("@BlockSentence(\"Start\")\nfun start() = Unit\n@com.pandulapeter.kubriko.creator.BlockSentence(\"Go\") internal fun go() = Unit\n\nfun stop() = Unit"),
        )
    }

    @Test
    fun aSentenceGoesAboveTheOtherAnnotationsWithItsImportInPlace() {
        assertEquals(
            """
                |package game
                |
                |import androidx.compose.ui.graphics.Color
                |import com.pandulapeter.kubriko.creator.BlockSentence
                |import kotlin.math.abs
                |
                |/** Shakes. */
                |@BlockSentence("Shake by {amount}", description = "Say \"when\"")
                |@Suppress("unused")
                |internal fun shake(amount: Float) = abs(amount)
                |
            """.trimMargin(),
            making(
                "package game\n\nimport androidx.compose.ui.graphics.Color\nimport kotlin.math.abs\n\n/** Shakes. */\n@Suppress(\"unused\")\ninternal fun shake(amount: Float) = abs(amount)\n",
                line = 8,
                sentence = " Shake by {amount} ",
                description = "Say \"when\"",
            ),
        )
    }

    @Test
    fun theImportIsTheFirstOneOrTheLastOrThereAlready() {
        assertEquals(
            "package game\n\nimport com.pandulapeter.kubriko.creator.BlockSentence\n\n@BlockSentence(\"Go\")\nfun go() = Unit",
            making("package game\n\nfun go() = Unit", line = 3, sentence = "Go"),
        )
        assertEquals(
            "package game\n\nimport a.B\nimport com.pandulapeter.kubriko.creator.BlockSentence\n\n@BlockSentence(\"Go\")\nfun go() = Unit",
            making("package game\n\nimport a.B\n\nfun go() = Unit", line = 5, sentence = "Go"),
        )
        listOf("BlockSentence", "*").forEach { imported ->
            val start = "package game\n\nimport com.pandulapeter.kubriko.creator.$imported\n\nclass Ball {\n"
            assertEquals("$start    @BlockSentence(\"Go\")\n    fun go() = Unit\n}", making("$start    fun go() = Unit\n}", line = 6, sentence = "Go"))
        }
    }

    @Test
    fun theSentenceStartsAsTheNameInWords() {
        assertEquals("Move to nearest", WordMaking.declarationAt("fun moveToNearest() = Unit", 1)?.suggestedSentence)
        assertEquals("Shake", WordMaking.declarationAt("fun shake() = Unit", 1)?.suggestedSentence)
    }

    @Test
    fun aWordIsKnownByWhereItIsDeclared() {
        val text = "package game\n\n@BlockSentence(\"Go\")\nfun go() = Unit\n"
        val go = KotlinWord("game.go", receiver = null, path = "Game.kt", parameters = emptyList(), sentence = "Go")
        assertEquals(go, WordMaking.wordAt("Game.kt", text, text.indexOf("go()"), listOf(go)))
        assertNull(WordMaking.wordAt("Game.kt", text, text.indexOf("fun"), listOf(go)))
        assertNull(WordMaking.wordAt("Other.kt", text, text.indexOf("go()"), listOf(go)))
    }
}
