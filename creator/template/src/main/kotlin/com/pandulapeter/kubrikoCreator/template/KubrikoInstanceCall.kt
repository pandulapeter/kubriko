/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.actors.KotlinText
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator

/**
 * The calls of `Kubriko.newInstance` in a Kotlin file, and what they are handed.
 */
internal object KubrikoInstanceCall {
    private val call = Regex("""(?<![\w.])Kubriko\s*\.\s*newInstance\s*\(""")
    private val import = Regex("""(?m)^import\s+com\.pandulapeter\.kubriko\.(?:Kubriko|\*)\s*;?\s*$""")

    /**
     * The lines of [text], counted from 1, that create a Kubriko instance.
     */
    fun linesIn(text: String): List<Int> {
        if ("newInstance" !in text) return emptyList()
        val code = KotlinText.codeOf(text)
        if (!import.containsMatchIn(code)) return emptyList()
        return call.findAll(code).map { match -> code.lineNumberAt(match.range.first) }.toList()
    }

    /**
     * Whether the instance created on [line] of [text] is handed a SerializationManager, as far as its arguments say.
     */
    fun hasSerialization(text: String, line: Int): Boolean = argumentsOf(KotlinText.codeOf(text), line)?.let { "erialization" in it } == true

    /**
     * Whether that is the one Kubriko Creator writes ([SERIALIZATION]).
     */
    fun hasGameSerialization(text: String, line: Int): Boolean = argumentsOf(KotlinText.codeOf(text), line)?.let { "$SERIALIZATION." in it } == true

    /**
     * Whether the instance created on [line] of [text] is handed anything.
     */
    fun hasArguments(text: String, line: Int): Boolean = argumentsOf(KotlinText.codeOf(text), line)?.isNotBlank() == true

    /**
     * [text] with the Managers of the types built in Kubriko Creator, and the SerializationManager that knows them if
     * [addsSerialization], handed to the instance created on [line], or null if the call isn't written in a way it can be told.
     * What it is handed already isn't added again. They come before the game's own, since of two Managers of one class Kubriko keeps the later one, which the game may have
     * handed to others too.
     *
     * @param packageName The package their classes are in, whose `generated` subpackage has the generated ones.
     */
    fun withGeneratedManagers(text: String, line: Int, packageName: String, addsSerialization: Boolean): String? {
        val code = KotlinText.codeOf(text)
        val arguments = argumentsOf(code, line) ?: return null
        if (arrayArgument.containsMatchIn(arguments)) return null
        val start = checkNotNull(startOf(code, line))
        val added = listOfNotNull(
            "$SERIALIZATION.createSerializationManager()".takeIf { addsSerialization },
            "*${ManagerTypeCodeGenerator.WIRING_NAME}.createManagers().toTypedArray()".takeIf { "${ManagerTypeCodeGenerator.WIRING_NAME}.createManagers(" !in arguments },
        ).ifEmpty { return text }
        val afterParenthesis = text.substring(start)
        val changed = when {
            text.substring(start, start + arguments.length).isBlank() -> text.take(start) + added.joinToString() + text.substring(start + arguments.length)
            afterParenthesis.substringBefore('\n').let { it.isBlank() || it.trimStart().startsWith("//") } -> {
                val indent = afterParenthesis.substringAfter('\n').lineSequence().first { it.isNotBlank() }.takeWhile(Char::isWhitespace)
                val lineEnd = start + afterParenthesis.indexOf('\n')
                text.take(lineEnd) + added.joinToString("") { "\n$indent$it," } + text.substring(lineEnd)
            }
            else -> text.take(start) + added.joinToString("") { "$it, " } + afterParenthesis
        }
        val imports = listOfNotNull(
            "import $packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}.${ManagerTypeCodeGenerator.WIRING_NAME}".takeIf { "${ManagerTypeCodeGenerator.WIRING_NAME}.createManagers(" !in arguments },
            "import $packageName.$SERIALIZATION".takeIf { addsSerialization && !Regex("(?m)^package ${Regex.escape(packageName)}\\s*;?\\s*$").containsMatchIn(code) },
        )
        return imports.fold(changed) { result, import -> result.lines().let { lines -> if (import in lines) result else ProjectUpgrader.withImport(lines, import) } }
    }

    /**
     * What is between the parentheses of the call on [line] of [code].
     */
    private fun argumentsOf(code: String, line: Int): String? {
        val start = startOf(code, line) ?: return null
        var depth = 1
        for (index in start until code.length) {
            when (code[index]) {
                '(', '[', '{' -> depth++
                ')', ']', '}' -> if (--depth == 0) return code.substring(start, index)
            }
        }
        return null
    }

    /**
     * Where the arguments of the only call on [line] of [code] start.
     */
    private fun startOf(code: String, line: Int) = call.findAll(code).filter { code.lineNumberAt(it.range.first) == line }.singleOrNull()?.let { it.range.last + 1 }

    private fun String.lineNumberAt(index: Int) = 1 + (0 until index).count { this[it] == '\n' }

    private val arrayArgument = Regex("""\bmanager\s*=""")
    const val SERIALIZATION = "GameSerialization"
}
