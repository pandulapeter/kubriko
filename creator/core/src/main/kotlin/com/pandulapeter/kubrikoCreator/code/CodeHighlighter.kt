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

import com.pandulapeter.kubrikoCreator.actors.KotlinScanner
import com.pandulapeter.kubrikoCreator.actors.KotlinScanner.Companion.isIdentifierPart
import com.pandulapeter.kubrikoCreator.actors.KotlinScanner.Companion.isIdentifierStart

/**
 * Finds what the code editor colors in a file, from its text alone and in time proportional to it, so that it can be asked
 * again after every change. A file someone is still typing is colored as far as it makes sense.
 */
public object CodeHighlighter {

    /**
     * The tokens of [text], in order, none of them overlapping another.
     */
    public fun tokensOf(text: String, language: CodeLanguage): List<CodeToken> = Tokens(text).apply {
        when (language) {
            CodeLanguage.KOTLIN -> addScanned(isGroovy = false, KOTLIN_KEYWORDS)
            CodeLanguage.GROOVY -> addScanned(isGroovy = true, GROOVY_KEYWORDS)
            CodeLanguage.SWIFT -> addCurlyBraced(SWIFT_KEYWORDS)
            CodeLanguage.SHADER -> addCurlyBraced(SHADER_KEYWORDS)
            CodeLanguage.JSON -> addJson()
            CodeLanguage.XML -> addXml()
            CodeLanguage.PROPERTIES -> forEachLine(::addPropertiesLine)
            CodeLanguage.TOML -> forEachLine(::addTomlLine)
            CodeLanguage.XCCONFIG -> forEachLine(::addXcconfigLine)
            CodeLanguage.PLAIN -> Unit
        }
    }.found

    private class Tokens(private val text: String) {
        val found = ArrayList<CodeToken>()

        private fun add(kind: CodeToken.Kind, start: Int, end: Int): Int {
            if (end > start) found += CodeToken(kind, start, end)
            return end
        }

        fun addScanned(isGroovy: Boolean, keywords: Set<String>) {
            val scanner = KotlinScanner(text, isGroovy)
            fun kindAt(index: Int) = scanner.kindAt(index) and KotlinScanner.IN_STRING.inv()
            var index = 0
            var signsBefore = 0
            while (index < text.length) {
                val kind = kindAt(index)
                var end = index + 1
                while (end < text.length && kindAt(end) == kind) end++
                // The scanner tells the dollar sign of a template apart from its name only by what follows.
                val next = if (end < text.length) kindAt(end) else KotlinScanner.TEXT
                val isBeforeTemplate = kind == KotlinScanner.TEXT && (next == KotlinScanner.TEMPLATE_NAME || next == KotlinScanner.TEMPLATE_START)
                val signs = if (isBeforeTemplate) (end downTo index + 1).takeWhile { text[it - 1] == '$' }.size else 0
                when (kind) {
                    KotlinScanner.CODE -> addWords(index, end, keywords)
                    KotlinScanner.COMMENT -> add(CodeToken.Kind.COMMENT, index, end)
                    KotlinScanner.TEXT -> add(CodeToken.Kind.TEXT, index, end - signs)
                    KotlinScanner.TEMPLATE_NAME, KotlinScanner.TEMPLATE_START, KotlinScanner.TEMPLATE_END -> add(CodeToken.Kind.KEYWORD, index - signsBefore, end)
                }
                signsBefore = signs
                index = end
            }
        }

        /**
         * Adds the keywords, numbers, and annotations of the code from [start] to before [limit].
         */
        private fun addWords(start: Int, limit: Int, keywords: Set<String>) {
            var index = start
            while (index < limit) {
                index = addWord(index, limit, keywords)
            }
        }

        /**
         * Adds the word, number, or annotation at [index], if there is one, returning where what is there ends.
         */
        private fun addWord(index: Int, limit: Int, keywords: Set<String>): Int {
            val char = text[index]
            return when {
                char.isIdentifierStart() -> endOfWord(index, limit).also { if (text.substring(index, it) in keywords) add(CodeToken.Kind.KEYWORD, index, it) }
                char.isDigit() -> add(CodeToken.Kind.NUMBER, index, endOfNumber(index, limit))
                char == '@' && index + 1 < limit && text[index + 1].isIdentifierStart() && (index == 0 || !text[index - 1].isIdentifierPart()) ->
                    add(CodeToken.Kind.ANNOTATION, index, endOfWord(index + 1, limit))
                else -> index + 1
            }
        }

        private fun endOfWord(start: Int, limit: Int): Int {
            var end = start
            while (end < limit && text[end].isIdentifierPart()) end++
            return end
        }

        /**
         * Where the number at [start] ends: a dot is part of it only before a digit, since a range or a call may follow, and a
         * sign only after an exponent.
         */
        private fun endOfNumber(start: Int, limit: Int): Int {
            val isHexadecimal = text.startsWith("0x", start, ignoreCase = true)
            var end = start + 1
            while (end < limit) {
                val char = text[end]
                val isPart = char.isIdentifierPart() ||
                    (char == '.' && end + 1 < limit && text[end + 1].isDigit()) ||
                    ((char == '-' || char == '+') && !isHexadecimal && text[end - 1].lowercaseChar() == 'e' && end + 1 < limit && text[end + 1].isDigit())
                if (!isPart) break
                end++
            }
            return end
        }

        fun addCurlyBraced(keywords: Set<String>) {
            var index = 0
            while (index < text.length) {
                index = when {
                    text.startsWith("//", index) -> add(CodeToken.Kind.COMMENT, index, endOfLine(index))
                    text.startsWith("/*", index) -> add(CodeToken.Kind.COMMENT, index, endAfter("*/", index + 2))
                    text[index] == '"' -> add(CodeToken.Kind.TEXT, index, endOfQuoted(index, text.length))
                    else -> addWord(index, text.length, keywords)
                }
            }
        }

        fun addJson() {
            var index = 0
            while (index < text.length) {
                index = if (text[index] == '"') {
                    val end = endOfQuoted(index, text.length)
                    var next = end
                    while (next < text.length && text[next].isWhitespace()) next++
                    add(if (next < text.length && text[next] == ':') CodeToken.Kind.NAME else CodeToken.Kind.TEXT, index, end)
                } else {
                    addWord(index, text.length, JSON_KEYWORDS)
                }
            }
        }

        fun addXml() {
            var index = 0
            while (index < text.length) {
                index = when {
                    text.startsWith("<!--", index) -> add(CodeToken.Kind.COMMENT, index, endAfter("-->", index + 4))
                    text.startsWith("<![CDATA[", index) -> add(CodeToken.Kind.TEXT, index, endAfter("]]>", index))
                    text[index] == '<' -> addXmlTag(index)
                    else -> index + 1
                }
            }
        }

        private fun addXmlTag(start: Int): Int {
            var index = start + 1
            while (index < text.length && text[index] in "/?!") index++
            index = add(CodeToken.Kind.KEYWORD, index, endOfXmlName(index))
            while (index < text.length && text[index] != '>' && text[index] != '<') {
                val char = text[index]
                index = when {
                    char == '"' || char == '\'' -> add(CodeToken.Kind.TEXT, index, endAfter(char.toString(), index + 1))
                    char.isIdentifierStart() -> add(CodeToken.Kind.NAME, index, endOfXmlName(index))
                    else -> index + 1
                }
            }
            return index
        }

        private fun endOfXmlName(start: Int): Int {
            var end = start
            while (end < text.length && (text[end].isIdentifierPart() || text[end] in ":-.")) end++
            return end
        }

        fun addPropertiesLine(start: Int, end: Int) {
            if (start < end && text[start] in "#!") {
                add(CodeToken.Kind.COMMENT, start, end)
                return
            }
            var separator = start
            while (separator < end && text[separator] !in "=:") separator++
            if (separator < end) add(CodeToken.Kind.NAME, start, endOfTrimmed(start, separator))
        }

        fun addXcconfigLine(start: Int, end: Int) {
            val comment = text.indexOf("//", start).takeIf { it in start until end } ?: end
            if (text[start] == '#') {
                addQuoted(add(CodeToken.Kind.KEYWORD, start, if (start + 1 < end && text[start + 1].isIdentifierStart()) endOfWord(start + 1, end) else start + 1), end)
                return
            }
            var separator = start
            while (separator < comment && text[separator] != '=') separator++
            if (separator < comment) add(CodeToken.Kind.NAME, start, endOfTrimmed(start, separator))
            add(CodeToken.Kind.COMMENT, comment, end)
        }

        /**
         * Adds the text in quotes from [start] to before [end], if there is any.
         */
        private fun addQuoted(start: Int, end: Int) {
            val quote = text.indexOf('"', start).takeIf { it in start until end } ?: return
            add(CodeToken.Kind.TEXT, quote, endOfQuoted(quote, end))
        }

        fun addTomlLine(start: Int, end: Int) {
            if (start < end && text[start] == '[') {
                val close = text.indexOf(']', start).takeIf { it in start until end } ?: (end - 1)
                addTomlValue(add(CodeToken.Kind.KEYWORD, start, close + 1), end)
                return
            }
            var separator = start
            while (separator < end && text[separator] !in "=#") separator++
            val hasKey = separator < end && text[separator] == '='
            addTomlValue(if (hasKey) add(CodeToken.Kind.NAME, start, endOfTrimmed(start, separator)) else start, end)
        }

        private fun addTomlValue(start: Int, end: Int) {
            var index = start
            while (index < end) {
                index = when (text[index]) {
                    '#' -> add(CodeToken.Kind.COMMENT, index, end)
                    '"' -> add(CodeToken.Kind.TEXT, index, endOfQuoted(index, end))
                    '\'' -> add(CodeToken.Kind.TEXT, index, endOfQuoted(index, end, isEscaping = false))
                    else -> addWord(index, end, JSON_KEYWORDS)
                }
            }
        }

        /**
         * Calls [addLine] with where each line that isn't blank starts, its indentation left out, and ends.
         */
        fun forEachLine(addLine: (start: Int, end: Int) -> Unit) {
            var index = 0
            while (index < text.length) {
                val end = endOfLine(index)
                var start = index
                while (start < end && text[start].isWhitespace()) start++
                if (start < end) addLine(start, end)
                index = end + 1
            }
        }

        private fun endOfLine(start: Int): Int = text.indexOf('\n', start).takeIf { it >= 0 } ?: text.length

        private fun endAfter(terminator: String, start: Int): Int = text.indexOf(terminator, start).takeIf { it >= 0 }?.plus(terminator.length) ?: text.length

        private fun endOfTrimmed(start: Int, end: Int): Int {
            var trimmed = end
            while (trimmed > start && text[trimmed - 1].isWhitespace()) trimmed--
            return trimmed
        }

        /**
         * Where the text in quotes starting at [start] ends: after its closing quote, or with its line, if it has none.
         */
        private fun endOfQuoted(start: Int, limit: Int, isEscaping: Boolean = true): Int {
            var index = start + 1
            while (index < limit && text[index] != '\n') {
                if (text[index] == text[start]) return index + 1
                index += if (isEscaping && text[index] == '\\' && index + 1 < limit && text[index + 1] != '\n') 2 else 1
            }
            return index
        }
    }

    private val JSON_KEYWORDS = setOf("true", "false", "null")

    /**
     * The words that are Kotlin's wherever they stand, and those that are nearly always where code uses them. The ones that
     * are common names too (`value`, `field`, `set`) stay plain, since telling them apart takes parsing.
     */
    private val KOTLIN_KEYWORDS = setOf(
        "abstract", "actual", "annotation", "as", "break", "by", "catch", "class", "companion", "const", "constructor", "continue", "crossinline",
        "data", "do", "else", "enum", "expect", "external", "false", "final", "finally", "for", "fun", "if", "import", "in", "infix", "init", "inline",
        "inner", "interface", "internal", "is", "lateinit", "noinline", "null", "object", "open", "operator", "override", "package", "private",
        "protected", "public", "reified", "return", "sealed", "super", "suspend", "tailrec", "this", "throw", "true", "try", "typealias", "val",
        "var", "vararg", "when", "where", "while",
    )
    private val GROOVY_KEYWORDS = setOf(
        "as", "assert", "break", "case", "catch", "class", "continue", "def", "default", "do", "else", "extends", "false", "final", "finally", "for", "if",
        "implements", "import", "in", "instanceof", "interface", "new", "null", "package", "private", "protected", "public", "return", "static",
        "super", "switch", "this", "throw", "true", "try", "void", "while",
    )
    private val SWIFT_KEYWORDS = setOf(
        "as", "break", "case", "catch", "class", "continue", "default", "defer", "deinit", "do", "else", "enum", "extension", "false", "fileprivate", "for",
        "func", "guard", "if", "import", "in", "init", "inout", "internal", "is", "let", "nil", "override", "private", "protocol", "public", "return",
        "self", "some", "static", "struct", "super", "switch", "throw", "throws", "true", "try", "var", "weak", "where", "while",
    )
    private val SHADER_KEYWORDS = setOf(
        "bool", "break", "const", "continue", "discard", "do", "else", "false", "float", "float2", "float2x2", "float3", "float3x3", "float4", "float4x4",
        "for", "half", "half2", "half3", "half4", "highp", "if", "in", "inout", "int", "int2", "int3", "int4", "layout", "lowp", "mat2", "mat3", "mat4",
        "mediump", "out", "precision", "return", "sampler2D", "shader", "struct", "true", "uniform", "vec2", "vec3", "vec4", "void", "while",
    )
}
