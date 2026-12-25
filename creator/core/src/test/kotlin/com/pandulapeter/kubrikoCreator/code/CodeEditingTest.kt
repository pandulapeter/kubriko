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
import kotlin.test.assertNull

/**
 * The caret, or the ends of the selection, are `|` in the texts here.
 */
class CodeEditingTest {
    private fun edited(marked: String, change: (text: String, start: Int, end: Int) -> CodeChange): String {
        val start = marked.indexOf('|')
        val end = marked.lastIndexOf('|').let { if (it == start) it else it - 1 }
        val text = marked.replace("|", "")
        val made = change(text, start, end)
        val changed = made.applyTo(text)
        return if (made.selectionStart == made.selectionEnd) {
            changed.replaceRange(made.selectionStart, made.selectionStart, "|")
        } else {
            changed.replaceRange(made.selectionEnd, made.selectionEnd, "|").replaceRange(made.selectionStart, made.selectionStart, "|")
        }
    }

    private fun lineBroken(marked: String) = edited(marked) { text, start, end -> CodeEditing.lineBreak(text, start, end, "    ") }

    private fun indented(marked: String) = edited(marked) { text, start, end -> CodeEditing.indent(text, start, end, "    ") }

    private fun unindented(marked: String) = edited(marked) { text, start, end -> CodeEditing.unindent(text, start, end, "    ") }

    private fun commented(marked: String) = edited(marked) { text, start, end -> CodeEditing.toggleComment(text, start, end, "//") }

    @Test
    fun aDeclarationIsToldFromItsUses() {
        val text = "// jump is below\nval height: jump = 1\nfun rest() = jump()\n\n@Composable\ninternal fun <T : Any> Actor.jump(height: Float) {\n}\nval `a name` = 2\n"
        assertEquals(6, CodeSearch.lineDeclaring(text, "jump"))
        assertEquals(2, CodeSearch.lineDeclaring(text, "height"))
        assertEquals(8, CodeSearch.lineDeclaring(text, "a name"))
        assertNull(CodeSearch.lineDeclaring(text, "Actor.fly"))
    }

    @Test
    fun aClassIsToldFromWhatExtendsIt() {
        val text = "// class Walker\nfun Walker.reset() = Unit\nfun <T : Walker> T.follow() = Unit\nfun of(): Walker = Walker()\nabstract class Walker(\n"
        assertEquals(5, CodeSearch.lineDeclaringType(text, "Walker"))
        assertNull(CodeSearch.lineDeclaring(text, "Walker"))
        assertEquals(3, CodeSearch.lineDeclaring(text, "follow"))
        assertNull(CodeSearch.lineDeclaringType(text, "Walk"))
    }

    @Test
    fun aNameMayStartAndEndWithAnyLetter() {
        assertEquals(2, CodeSearch.lineDeclaring("\nfun élan() = Unit", "élan"))
        assertEquals(2, CodeSearch.lineDeclaring("\nval café = 1", "café"))
        assertEquals(1, CodeSearch.lineDeclaringType("abstract class Őr(", "Őr"))
    }

    @Test
    fun aWordIsFoundAmongOthersOfItsName() {
        val text = "package game\n\nprivate fun start(delay: Int) = Unit\n\n@BlockSentence(\"Start\")\nfun start() = Unit\n\n" +
            "abstract class Walker {\n    fun start() = Unit\n\n    @BlockSentence(\"Start walking\")\n    protected fun start(speed: Float) = Unit\n}\n"
        fun word(name: String, owner: String?) = KotlinWord(name, null, "Words.kt", emptyList(), "Start", owner = owner)
        assertEquals(6, CodeSearch.lineOf(text, word("game.start", owner = null)))
        assertEquals(12, CodeSearch.lineOf(text, word("game.Walker.start", owner = "game.Walker")))
        assertNull(CodeSearch.lineOf(text, word("game.stop", owner = null)))
    }

    @Test
    fun theIndentationIsTheFilesOwn() {
        assertEquals("  ", CodeEditing.indentationOf("a {\n  b {\n    c\n  }\n}\nd {\n  e\n}"))
        assertEquals("    ", CodeEditing.indentationOf("a {\n    b {\n        c\n    }\n}"))
        assertEquals("\t", CodeEditing.indentationOf("a {\n\tb\n}"))
        assertEquals("    ", CodeEditing.indentationOf("a\nb"))
        assertEquals("    ", CodeEditing.indentationOf(""))
    }

    @Test
    fun aLineBreakKeepsTheIndentationAndOpensBrackets() {
        assertEquals("    a\n    |b", lineBroken("    a|b"))
        assertEquals("\n|", lineBroken("|"))
        assertEquals("  \n  |  a", lineBroken("  |  a"))
        assertEquals("  if (a) {\n      |\n  }", lineBroken("  if (a) {|}"))
        assertEquals("f {\n    |b}", lineBroken("f {|b}"))
        assertEquals("f { x ->\n    |}", lineBroken("f { x ->|}"))
        assertEquals("a\n|d", lineBroken("a|b\nc|d"))
    }

    @Test
    fun aTabGoesToTheNextLevelAndSelectedLinesMoveTogether() {
        assertEquals("ab  |", indented("ab|"))
        assertEquals("    |ab", indented("|ab"))
        assertEquals("a   |c", indented("a|b|c"))
        assertEquals("    |a\n\n    b|\nc", indented("|a\n\nb|\nc"))
        assertEquals("    |a\n|b", indented("|a\n|b"))
        assertEquals("|a\n b|", unindented("    |a\n     b|"))
        assertEquals("|a", unindented("  |  a"))
        assertEquals("a|", unindented("a|"))
        assertEquals("a|", unindented("\ta|"))
    }

    @Test
    fun linesBecomeCommentsAndBack() {
        assertEquals("  // a|b", commented("  a|b"))
        assertEquals("  a|b", commented("  // a|b"))
        assertEquals("// |a {\n\n//     b\n// }|", commented("|a {\n\n    b\n}|"))
        assertEquals("|a {\n\n    b\n}|", commented("// |a {\n\n//     b\n// }|"))
        assertEquals("|", commented("|"))
    }

    @Test
    fun aClosingBracketGoesBackToWhereItsOpeningOneIs() {
        fun closed(text: String) = CodeEditing.unindentForClosing(text, text.lastIndexOf('}'))
        val text = "  f {\n      a { }\n      }"
        assertEquals("  f {\n      a { }\n  }", closed(text)?.applyTo(text))
        assertEquals("  f {\n      a { }\n  }".length, closed(text)?.selectionStart)
        assertNull(closed("f {\n    a }"))
        assertNull(closed("f {\n}"))
        assertNull(closed("    }"))
        assertNull(CodeEditing.unindentForClosing("f {\n    a", 8))
    }

    @Test
    fun textIsFoundAndReplaced() {
        assertEquals(listOf(0..1, 2..3, 6..7), CodeSearch.matchesOf("aAaaa.aa", "aa"))
        assertEquals(listOf(2..3), CodeSearch.matchesOf("aAaa", "aa", isCaseSensitive = true))
        assertEquals(emptyList(), CodeSearch.matchesOf("a", ""))
        assertEquals("xx.x", CodeSearch.replaceAll("aAaa.aa", CodeSearch.matchesOf("aAaa.aa", "aa"), "x"))
        assertEquals("a", CodeSearch.replaceAll("a", emptyList(), "x"))
    }
}
