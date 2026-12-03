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

import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.project.KotlinPackages

/**
 * A top-level enum of the project, whose [entries] a word's parameter of that type is one of.
 */
internal data class KotlinEnum(
    val qualifiedName: String,
    val entries: List<String>,
) {
    private val name get() = qualifiedName.substringAfterLast('.')
    private val packageName get() = qualifiedName.substringBeforeLast('.', "")

    /**
     * Whether [type] names it in [code], a file of [codePackage].
     */
    fun isNamedBy(type: String, code: String, codePackage: String): Boolean = type == qualifiedName || (
        type == name && Regex("import\\s+([\\w.]+)\\.$name\\s*(?:\\n|;|$)").find(code).let { import ->
            if (import != null) import.groupValues[1] == packageName else packageName == codePackage || Regex("import\\s+${Regex.escape(packageName)}\\.\\*").containsMatchIn(code)
        }
        )

    companion object {
        private val declaration = Regex("((?:\\b[a-z]+[ \\t]+)*)\\benum\\s+class\\s+(\\w+)")
        private val entry = Regex("\\s*(?:@[\\w.]+(?:\\([^)]*\\))?\\s*)*(\\w+)")

        /**
         * The enums the Kotlin file holding [text] declares, which other files can name.
         */
        fun allIn(text: String): List<KotlinEnum> {
            if ("enum" !in text) return emptyList()
            val code = KotlinBodies.codeOf(text)
            val packageName = KotlinPackages.declaredPackage(text.lineSequence()).ifEmpty { return emptyList() }
            return declaration.findAll(code).filter { "private" !in it.groupValues[1] && isTopLevel(code, it.range.first) }.mapNotNull { match ->
                val start = bodyStart(code, match.range.last + 1) ?: return@mapNotNull null
                KotlinEnum("$packageName.${match.groupValues[2]}", entriesFrom(code, start)).takeIf { it.entries.isNotEmpty() }
            }.toList()
        }

        private fun isTopLevel(code: String, end: Int) = (0 until end).count { code[it] == '{' } == (0 until end).count { code[it] == '}' }

        /**
         * Where the body after the constructor and the supertypes at [from] starts.
         */
        private fun bodyStart(code: String, from: Int): Int? {
            var depth = 0
            return (from until code.length).firstOrNull { index ->
                if (code[index] == '(') depth++ else if (code[index] == ')') depth--
                depth == 0 && code[index] == '{'
            }?.plus(1)
        }

        private fun entriesFrom(code: String, start: Int): List<String> = buildList {
            var depth = 0
            var from = start
            for (index in start until code.length) {
                val isEnd = depth == 0 && (code[index] == ';' || code[index] == '}')
                if (isEnd || (depth == 0 && code[index] == ',')) {
                    entry.matchAt(code.substring(from, index), 0)?.let { add(it.groupValues[1]) }
                    from = index + 1
                }
                if (isEnd) return@buildList
                if (code[index] in "([{") depth++ else if (code[index] in ")]}") depth--
            }
        }
    }
}
