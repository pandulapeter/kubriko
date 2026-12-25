/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import com.pandulapeter.kubrikoCreator.actors.KotlinText

/**
 * Line-based edits of a Kotlin build file (`build.gradle.kts`), which leave every other line as it was.
 */
public object BuildScript {
    /**
     * The source set of a module that isn't multiplatform, whose dependencies are the module's own.
     */
    internal const val MAIN_SOURCE_SET = "main"

    /**
     * Whether [text] refers to the version catalog library with [accessor] anywhere.
     */
    public fun refersTo(text: String, accessor: String): Boolean = Regex("""\b${Regex.escape(accessor)}\b(?![.\w])""").containsMatchIn(text)

    /**
     * Whether the dependencies of [sourceSet] in [text] name a library with one of [accessors].
     */
    internal fun isAddedTo(text: String, sourceSet: String, accessors: Collection<String>): Boolean {
        val lines = text.lines()
        return dependenciesOf(lines, sourceSet)?.any { index -> accessors.any { refersTo(lines[index].substringBefore("//"), it) } } == true
    }

    /**
     * [text] with an `implementation` line for each of [added] in the dependencies of [sourceSet], and without the lines that
     * do nothing but add one of [removed], wherever they are. New lines go where they keep the lines sorted if they are. An
     * `api` line stays, since other modules may use what it hands on to them.
     *
     * @return The changed text, or null if something has to be added but the file has no block for it ([dependenciesOf]).
     */
    internal fun withDependencies(text: String, added: Collection<String>, removed: Collection<String>, sourceSet: String): String? {
        val removedLines = removed.mapTo(mutableSetOf()) { "implementation($it)" }
        val lines = text.lines().filterNot { it.trim() in removedLines }.toMutableList()
        added.forEach { accessor ->
            val block = dependenciesOf(lines, sourceSet) ?: return null
            val start = block.first - 1
            val children = block.filter { lines[it].isNotBlank() }
            val indent = children.firstOrNull()?.let { lines[it].takeWhile(Char::isWhitespace) } ?: (lines[start].takeWhile(Char::isWhitespace) + "    ")
            val line = "implementation($accessor)"
            val existing = children.map { lines[it].trim() }
            val position = when {
                children.isEmpty() -> start + 1
                existing == existing.sorted() -> children.firstOrNull { lines[it].trim() > line } ?: (children.last() + 1)
                else -> children.last() + 1
            }
            lines.add(position, indent + line)
        }
        return lines.joinToString("\n")
    }

    /**
     * The indices of the lines inside the block with the dependencies of [sourceSet], however the file opens it, or null if it
     * has none: `commonMain.dependencies {`, or `dependencies {` in `commonMain {` or `val commonMain by getting {`, and for
     * [MAIN_SOURCE_SET] the file's own `dependencies {`.
     */
    internal fun dependenciesOf(lines: List<String>, sourceSet: String): IntRange? {
        val name = Regex.escape(sourceSet)
        val own = Regex("""(?:$name|(?:getByName|named)\("$name"\))\.dependencies\s*\{""")
        val start = if (sourceSet == MAIN_SOURCE_SET) {
            lines.indexOfFirst { it.trimEnd() == DEPENDENCIES }.takeIf { it >= 0 }
        } else {
            lines.indexOfFirst { own.matches(it.trim()) }.takeIf { it >= 0 } ?: run {
                val whole = Regex("""(?:$name|(?:getByName|named)\("$name"\)|val $name by (?:getting|creating))\s*\{""")
                val outer = lines.indexOfFirst { whole.matches(it.trim()) }.takeIf { it >= 0 } ?: return null
                val outerEnd = blockEnd(lines, outer) ?: return null
                (outer + 1 until outerEnd).firstOrNull { lines[it].trim() == DEPENDENCIES }
            }
        } ?: return null
        return blockEnd(lines, start)?.let { start + 1 until it }
    }

    private const val DEPENDENCIES = "dependencies {"

    /**
     * The index of the line closing the block opened on the line at [start] (counting parentheses too if
     * [countsParentheses]), or null if it isn't closed. Brackets in strings and comments don't count.
     */
    public fun blockEnd(lines: List<String>, start: Int, countsParentheses: Boolean = false): Int? {
        var depth = 0
        KotlinText.codeOf(lines.drop(start).joinToString("\n")).lines().forEachIndexed { index, code ->
            depth += code.count { it == '{' || (countsParentheses && it == '(') } - code.count { it == '}' || (countsParentheses && it == ')') }
            if (depth <= 0) return start + index
        }
        return null
    }
}
