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

import kotlin.test.Test
import kotlin.test.assertEquals

class KotlinTextTest {

    @Test
    fun onlyCodeIsLeftOfWhatKotlinReadsAsCommentsAndStrings() = mapOf(
        "a /* b /* c */ d */ e" to "a e",
        "a = \"\"\"b\"\"\"\" + c" to "a = + c",
        "a = \"$[b { \"}\" }} // c\" + d" to "a = + d",
        "a = \"$[b /* } */}\" + c" to "a = + c",
        "a = $$\"\"\"{ \"$[b\" }\"\"\" + c" to "a = $$ + c",
        "a = '\"' + b + '\\'' + c" to "a = + b + + c",
        "a = \"b\\\\\" + c // \"" to "a = + c",
        "a = \"/*\" + b + \"//\"" to "a = + b +",
        "`a \"b` = c" to "`a \"b` = c",
        "a / b" to "a / b",
    ).forEach { (text, code) -> assertCode(code, text.replace("$[", "$" + "{")) }

    @Test
    fun whatIsNotFinishedYetTakesOnlyItsOwnLine() = mapOf(
        "a = \"b\nc" to "a = c",
        "a /* b\nc" to "a c",
        "a = \"\"\"b\nc" to "a = c",
        "a = \"$[b\nc" to "a = c",
        "a = \"$[b\" + c\nd" to "a = + c d",
        "a = 'b\nc" to "a = 'b c",
        "a = `b\nc" to "a = `b c",
        "a = \"b\\\nc" to "a = c",
    ).forEach { (text, code) -> assertCode(code, text.replace("$[", "$" + "{")) }

    @Test
    fun stringsStayWhereOnlyCommentsAreLeftOut() {
        val text = "a = \"b/*c\" /* d */ + \"//e\" // f\n+ \"\"\"*/\"\"\""
        assertEquals("a = \"b/*c\" + \"//e\" + \"\"\"*/\"\"\"", wordsOf(KotlinText.withoutComments(text)))
    }

    @Test
    fun whatFollowsSeveralUnfinishedPartsIsStillReadAsItIs() = listOf("/*\n", "\"\"\"$[\n", "\"$[\n", "/* \"$[\n\"$[ /*\n").forEach { typed ->
        assertCode("a = + b + `c d`", (typed.repeat(3) + "a = \"$[e { \"/*\" }}\" + b + `c d`").replace("$[", "$" + "{"))
    }

    @Test
    fun groovyHasStringsInSingleQuotesAndNoCommentsInComments() = mapOf(
        "a '**/*.kt' // b\nc '**/*.java'" to "a '**/*.kt' c '**/*.java'",
        "url 'https://example.com' /* a /* b */ c" to "url 'https://example.com' c",
        "a = 'it\\'s // b' // c" to "a = 'it\\'s // b'",
        "a = '''b\n// c''' // d" to "a = '''b // c'''",
    ).forEach { (text, expected) -> assertEquals(expected, wordsOf(KotlinText.withoutComments(text, isGroovy = true)), text) }

    private fun assertCode(expected: String, text: String) {
        val code = KotlinText.codeOf(text)
        assertEquals(expected, wordsOf(code), text)
        assertEquals(text.length, code.length, text)
        assertEquals(text.indices.filter { text[it] == '\n' }, code.indices.filter { code[it] == '\n' }, text)
    }

    private fun wordsOf(code: String) = code.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
}
