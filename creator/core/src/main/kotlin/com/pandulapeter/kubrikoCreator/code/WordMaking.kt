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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral
import com.pandulapeter.kubrikoCreator.actors.store.KotlinSource
import com.pandulapeter.kubrikoCreator.actors.store.KotlinWordReader

/**
 * Makes a function or a property of a Kotlin file one that Blocks can use, by giving it a sentence (`@BlockSentence`).
 */
public object WordMaking {

    /**
     * A function or property without a sentence yet.
     *
     * @param nameStart Where its name is in the text.
     * @param start Where it starts, with its annotations and modifiers.
     */
    public data class Declaration(
        val name: String,
        val nameStart: Int,
        val start: Int,
    ) {
        /**
         * A sentence to start from: its name in words, after which a Block shows what the function takes.
         */
        public val suggestedSentence: String get() = BlockTypeNaming.wordsOf(name).lowercase().replaceFirstChar { it.uppercase() }
    }

    private const val ANNOTATION = "BlockSentence"
    private const val ANNOTATION_PACKAGE = "com.pandulapeter.kubriko.creator"
    private val declaration = Regex("(?U)\\b(?:fun(?!\\s+interface\\b)|va[lr])\\s+(?:<[^>\\n]*>\\s*)?(?:[\\w.]+(?:<[^>\\n]*>)?\\??\\s*\\.\\s*)?(\\w+)")
    private val sentence = Regex("@(?:[\\w.]+\\.)?(?:Block|Event)Sentence\\b")
    private val import = Regex("(?m)^import[ \\t]+([^\\s;]+).*$")
    private val packageLine = Regex("(?m)^[ \\t]*package[ \\t]+.*$")

    /**
     * What [line], counted from 1, of the Kotlin file holding [text] declares that could be given a sentence: at the top level
     * or in a class, and with none yet. Whether Blocks could then use it only the words of the changed text tell.
     */
    public fun declarationAt(text: String, line: Int): Declaration? {
        val lineStart = startOf(line, text) ?: return null
        val lineEnd = text.indexOf('\n', lineStart).takeIf { it >= 0 } ?: text.length
        // Most lines declare nothing, and scanning the whole text for each the caret goes to would be a waste.
        if (declaration.find(text.substring(lineStart, lineEnd)) == null) return null
        val code = KotlinSource(text).code
        val match = declaration.find(code, lineStart)?.takeIf { it.range.first < lineEnd } ?: return null
        val name = match.groups[1] ?: return null
        val depth = KotlinWordReader.depthAt(code, match.range.first)
        if (depth > 1 || (depth == 1 && (code.lastOpened(match.range.first) != '{' || KotlinWordReader.ownerAt(code, match.range.first) == null))) return null
        val start = KotlinWordReader.declarationStart(code, match.range.first)
        return Declaration(name.value, name.range.first, start).takeUnless { sentence.containsMatchIn(code.substring(start, match.range.first)) }
    }

    /**
     * [text] with [sentence] and [description], unless that is blank, on [declaration], and what that needs imported, after which
     * the caret is where it was: at the name.
     */
    public fun giveSentence(text: String, declaration: Declaration, sentence: String, description: String): CodeChange {
        val lineStart = text.lastIndexOf('\n', declaration.start - 1) + 1
        val indent = text.substring(lineStart, declaration.start).takeWhile { it == ' ' || it == '\t' }
        val details = if (description.isBlank()) "" else ", description = ${stringLiteral(description.trim())}"
        val annotation = "@$ANNOTATION(${stringLiteral(sentence.trim())}$details)\n$indent"
        val import = importFor(text)
        val importStart = import?.first ?: declaration.start
        val importText = import?.second.orEmpty()
        val replacement = importText + text.substring(importStart, declaration.start) + annotation
        val caret = declaration.nameStart + importText.length + annotation.length
        return CodeChange(importStart, declaration.start, replacement, caret)
    }

    /**
     * Which of [words] the function or property that [text], the file at [path], declares at [nameStart] is, or null if Blocks
     * can't use it.
     */
    public fun wordAt(path: String, text: String, nameStart: Int, words: List<KotlinWord>): KotlinWord? {
        val source = KotlinSource(text)
        return words.firstOrNull { it.path == path && KotlinWordReader.placeOf(source, it) == nameStart }
    }

    /**
     * Where the import of the annotation goes in [text] and what is written there, or null if it has it.
     */
    private fun importFor(text: String): Pair<Int, String>? {
        val name = "$ANNOTATION_PACKAGE.$ANNOTATION"
        val code = KotlinSource(text).code
        val imports = import.findAll(code).toList()
        if (imports.any { it.groupValues[1] == "$ANNOTATION_PACKAGE.*" || (it.groupValues[1] == name && " as " !in it.value) }) return null
        val next = imports.firstOrNull { it.groupValues[1] > name }
        if (next != null) return next.range.first to "import $name\n"
        imports.lastOrNull()?.let { return it.range.last + 1 to "\nimport $name" }
        return packageLine.find(code)?.let { it.range.last + 1 to "\n\nimport $name" } ?: (0 to "import $name\n\n")
    }

    /**
     * The bracket opened last before [end] that isn't closed there.
     */
    private fun String.lastOpened(end: Int): Char? {
        var depth = 0
        return (end - 1 downTo 0).firstOrNull { index ->
            if (this[index] in ")}") depth++ else if (this[index] in "({") depth--
            depth < 0
        }?.let(::get)
    }

    private fun startOf(line: Int, text: String): Int? {
        var start = 0
        repeat(line - 1) { start = text.indexOf('\n', start).takeIf { it >= 0 }?.plus(1) ?: return null }
        return start
    }
}
