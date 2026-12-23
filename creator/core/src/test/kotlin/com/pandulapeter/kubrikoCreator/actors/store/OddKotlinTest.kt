/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.EveryKotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Kotlin files that are valid but unusual, or not finished yet.
 */
class OddKotlinTest {

    @Test
    fun aWordCommentedOutWithItsOwnCommentIsNone() =
        assertEquals(listOf("game.act"), wordsOf("/*\n/** Old. */\n@BlockSentence(\"Old\")\nfun old() {}\n*/\n@BlockSentence(\"Act\")\nfun act() {}"))

    @Test
    fun bracesInTheTemplatesOfAStringLeaveAMemberInItsClass() =
        assertEquals(listOf("game.Guard.act"), wordsOf("class Guard {\n    fun label(name: String) = \"$[name.ifEmpty { \"}\" }} {\"\n\n    @BlockSentence(\"Act\")\n    fun act() {}\n}"))

    @Test
    fun whatIsCalledInBackticksIsLeftOutAloneAndIsNeverTheClassBeforeIt() = assertEquals(
        listOf("game.act", "game.Guard.rest"),
        wordsOf(
            "@BlockSentence(\"Act now\")\nfun `act now`() {}\n\n@BlockSentence(\"Act\")\nfun act() {}\n\n" +
                "class Guard {\n    @BlockSentence(\"Rest\")\n    fun rest() {}\n}\n\nclass `Odd Name` {\n    @BlockSentence(\"Walk\")\n    fun walk() {}\n}",
        ),
    )

    @Test
    fun aFileAnnotationOnSeveralLinesLeavesTheWordsTheirPackage() {
        val text = "@file:OptIn(\n    First::class, // (\n    Second::class,\n)\n\npackage game\n\n@BlockSentence(\"Act\")\nfun act() {}\n"
        assertEquals(listOf("game.act"), KotlinWordReader.read(KotlinSource(text), PATH).map { it.qualifiedName })
    }

    @Test
    fun aStringOrCommentStillBeingTypedLeavesTheWordsAfterIt() = listOf("\"", "\"\"\"", "/*", "'", "`", "\"$[", "\"\"\"$[name").forEach { typed ->
        val text = "@BlockSentence(\"Act\")\nfun act() {}\n\nval typed = $typed\n\n@BlockSentence(\"Rest\")\nfun rest() {}"
        assertEquals(listOf("game.act", "game.rest"), wordsOf(text), typed)
    }

    @Test
    fun windowsLineBreaksAndAByteOrderMarkChangeNothing() {
        val text = EveryKotlinWord.text
        val windowsText = "\uFEFF" + text.replace("\n", "\r\n")
        assertEquals(everyWordOf(text), everyWordOf(windowsText))
        assertEquals(KotlinClass.allIn(KotlinSource(text), PATH), KotlinClass.allIn(KotlinSource(windowsText), PATH))
        assertEquals(KotlinEnum.allIn(KotlinSource(text)), KotlinEnum.allIn(KotlinSource(windowsText)))
        assertEquals(KotlinSurroundings.classNamesIn(KotlinSource(text)), KotlinSurroundings.classNamesIn(KotlinSource(windowsText)))
    }

    @Test
    fun aFileCutOffAnywhereIsReadWithoutFailingOrMakingUpWords() {
        val names = everyWordOf(EveryKotlinWord.text).mapTo(HashSet()) { it.qualifiedName }
        (0..EveryKotlinWord.text.length step 97).forEach { length ->
            val text = EveryKotlinWord.text.take(length)
            val made = everyWordOf(text).map { it.qualifiedName } - names
            assertTrue(made.isEmpty(), "$made in the first $length characters")
            val source = KotlinSource(text)
            KotlinClass.allIn(source, PATH).let { classes -> classes.forEach { it.parentIn(classes.associateBy(KotlinClass::qualifiedName)) } }
            KotlinCreations(source, KotlinEnum.allIn(source))
        }
    }

    @Test
    fun onlyClassesTheFileDeclaresHideOthersAnAnnotationOnTheirLineOrNot() = assertEquals(
        setOf("game.Elf", "game.Troll"),
        KotlinSurroundings.classNamesIn(KotlinSource("package game\n\n/*\nclass Orc\n*/\nval text = \"\"\"\nclass Ogre\n\"\"\"\n\n@Serializable data class Elf(val age: Int)\n\nclass Troll\n")),
    )

    @Test
    fun anImportOfAPackageCalledLikeAKeywordIsRead() {
        val creations = KotlinCreations(KotlinSource("package game\n\nimport game.`in`.Weather\n\nval weather = Weather()\n"), emptyList())
        assertTrue(creations.creates("game.in.Weather"))
    }

    private fun wordsOf(code: String) = KotlinWordReader.read(KotlinSource("package game\n\n" + code.replace("$[", "$" + "{")), PATH).map { it.qualifiedName }

    private fun everyWordOf(text: String): List<KotlinWord> {
        val source = KotlinSource(text)
        return KotlinWordReader.read(source, PATH, KotlinSurroundings(KotlinEnum.allIn(source), "com.example.integration.generated", KotlinSurroundings.classNamesIn(source)))
    }

    private companion object {
        const val PATH = EveryKotlinWord.PATH
    }
}
