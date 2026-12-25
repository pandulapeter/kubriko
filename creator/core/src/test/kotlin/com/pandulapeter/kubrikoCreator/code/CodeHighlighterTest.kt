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

import com.pandulapeter.kubrikoCreator.code.CodeToken.Kind.ANNOTATION
import com.pandulapeter.kubrikoCreator.code.CodeToken.Kind.COMMENT
import com.pandulapeter.kubrikoCreator.code.CodeToken.Kind.KEYWORD
import com.pandulapeter.kubrikoCreator.code.CodeToken.Kind.NAME
import com.pandulapeter.kubrikoCreator.code.CodeToken.Kind.NUMBER
import com.pandulapeter.kubrikoCreator.code.CodeToken.Kind.TEXT
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CodeHighlighterTest {
    private fun shown(text: String, language: CodeLanguage) = CodeHighlighter.tokensOf(text, language).map { it.kind to text.substring(it.start, it.end) }

    @Test
    fun kotlinIsColoredByWhatItsPartsAre() {
        val text = """
            @Composable
            private fun jump(height: Float = 1.5f) { // up
                val steps = 0..10
                println("in ${'$'}{if (height > 0x1F) "up" else 2} ${'$'}name")
            }
        """.trimIndent()
        assertEquals(
            listOf(
                ANNOTATION to "@Composable", KEYWORD to "private", KEYWORD to "fun", NUMBER to "1.5f", COMMENT to "// up", KEYWORD to "val", NUMBER to "0", NUMBER to "10",
                TEXT to "\"in ", KEYWORD to "\${", KEYWORD to "if", NUMBER to "0x1F", TEXT to "\"up\"", KEYWORD to "else", NUMBER to "2", KEYWORD to "}", TEXT to " ",
                KEYWORD to "\$name", TEXT to "\"",
            ),
            shown(text, CodeLanguage.KOTLIN),
        )
    }

    @Test
    fun aNumberEndsBeforeARangeOrACallAndTakesItsExponent() {
        assertEquals(listOf(NUMBER to "1", NUMBER to "2"), shown("1.rangeTo(2)", CodeLanguage.KOTLIN))
        assertEquals(listOf(NUMBER to "1.5e-3f", NUMBER to "0xE", NUMBER to "1"), shown("1.5e-3f 0xE-1", CodeLanguage.KOTLIN))
    }

    @Test
    fun otherLanguagesAreColoredToo() {
        assertEquals(listOf(NAME to "\"size\"", NUMBER to "12", NAME to "\"name\"", TEXT to "\"a\\\"b\"", KEYWORD to "true"), shown("""{"size" : 12, "name": "a\"b", x: true}""", CodeLanguage.JSON))
        assertEquals(
            listOf(COMMENT to "<!-- a -->", KEYWORD to "string", NAME to "tools:name", TEXT to "\"x>y\"", KEYWORD to "string"),
            shown("<!-- a --><string tools:name=\"x>y\">1 if</string>", CodeLanguage.XML),
        )
        assertEquals(listOf(COMMENT to "# note", NAME to "game.name"), shown("  # note\ngame.name = Cave # 2", CodeLanguage.PROPERTIES))
        assertEquals(
            listOf(KEYWORD to "[versions]", COMMENT to "# all", NAME to "kotlin", TEXT to "\"2.5\"", COMMENT to "# new", NAME to "size", NUMBER to "3"),
            shown("[versions] # all\nkotlin = \"2.5\" # new\nsize = 3", CodeLanguage.TOML),
        )
        assertEquals(listOf(KEYWORD to "half4", COMMENT to "/* c */", KEYWORD to "float2", NUMBER to "0.5"), shown("half4 main/* c */(float2 at) 0.5", CodeLanguage.SHADER))
        assertEquals(listOf(KEYWORD to "def", TEXT to "'a // b'"), shown("def x = 'a // b'", CodeLanguage.GROOVY))
        assertEquals(emptyList(), shown("if 1 \"a\"", CodeLanguage.PLAIN))
    }

    @Test
    fun xcodesBuildSettingsHaveSlashesForCommentsAndDirectives() {
        assertEquals(
            listOf(COMMENT to "// Team", KEYWORD to "#include", TEXT to "\"Base.xcconfig\"", NAME to "TEAM_ID", COMMENT to "// mine"),
            shown("// Team\n#include \"Base.xcconfig\"\nTEAM_ID = A1 // mine", CodeLanguage.XCCONFIG),
        )
        assertEquals("//", CodeLanguage.of("iosApp/Configuration/Config.xcconfig")?.lineComment)
    }

    @Test
    fun whatIsStillTypedNeverThrowsAndTokensNeverOverlap() {
        val random = Random(7)
        val parts = listOf("\"", "'", "\\", "<", "<!--", "-->", "/*", "*/", "//", "#", "[", "]", "{", "}", "$", "\n", " ", "=", "a", "1", ".", "e", "-", "@", "\"\"\"", "`")
        repeat(2_000) {
            val text = List(random.nextInt(1, 25)) { parts.random(random) }.joinToString("")
            CodeLanguage.entries.forEach { language ->
                val tokens = CodeHighlighter.tokensOf(text, language)
                assertTrue(tokens.all { it.start < it.end && it.end <= text.length }, "$language: $text")
                assertTrue(tokens.zipWithNext().all { (first, second) -> first.end <= second.start }, "$language: $text")
            }
        }
    }

    @Test
    fun languagesAreToldByTheFilesNames() {
        assertEquals(CodeLanguage.KOTLIN, CodeLanguage.of("app/build.gradle.kts"))
        assertEquals(CodeLanguage.GROOVY, CodeLanguage.of("build.gradle"))
        assertEquals(CodeLanguage.TOML, CodeLanguage.of("gradle/libs.versions.toml"))
        assertEquals(CodeLanguage.PROPERTIES, CodeLanguage.of(".gitignore"))
        assertEquals(null, CodeLanguage.of("sprites/hero.png"))
        assertEquals(null, CodeLanguage.of("folder.kt/gradlew"))
    }
}
