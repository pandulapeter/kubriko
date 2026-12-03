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

import com.pandulapeter.kubrikoCreator.actors.CustomBlockIcon
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.project.KotlinPackages

/**
 * Finds the top-level functions with a `@BlockSentence` in the text of a Kotlin file, without compiling it, so that a project
 * that doesn't build keeps its words. A function Blocks can't call (a private, suspending, or generic one, or one that
 * needs a value Blocks don't have) is left out.
 */
internal object KotlinWordReader {
    private const val ANNOTATION = "@BlockSentence"
    private val annotation = Regex("@BlockSentence\\s*\\(")
    private val annotationParameters = listOf("sentence", "category", "icon", "description")
    private val declaration = Regex("\\s*((?:@[\\w.]+(?:\\([^)]*\\))?\\s+|[a-z]+\\s+)*?)fun\\s+(?:([\\w.]+)\\s*\\.\\s*)?(\\w+)\\s*\\(")
    private val parameter = Regex("\\s*(\\w+)\\s*:\\s*([^=]+?)\\s*(=[\\s\\S]*)?")
    private val returnType = Regex("\\s*:\\s*([\\w.]+)\\s*[={]")
    private val argumentName = Regex("\\s*(\\w+)\\s*=")
    private val literal = Regex("\"((?:\\\\.|[^\"\\\\])*)\"")
    private val escape = Regex("\\\\(.)")
    private val uncallable = Regex("\\b(?:private|suspend|Composable)\\b")

    /**
     * The packages of the library types a function may take or extend, so that a class of the game's own sharing one's name
     * isn't taken for it.
     */
    private val packages = mapOf(
        "Color" to "androidx.compose.ui.graphics",
        "Key" to "androidx.compose.ui.input.key",
        "SceneUnit" to "com.pandulapeter.kubriko.types",
        "Actor" to "com.pandulapeter.kubriko.actor",
        "Positionable" to "com.pandulapeter.kubriko.actor.traits",
        "Visible" to "com.pandulapeter.kubriko.actor.traits",
        "Batched" to "com.pandulapeter.kubriko.actor.traits",
        "Manager" to "com.pandulapeter.kubriko.manager",
    )

    /**
     * The words of the file at [path], from the project's root, which holds [text].
     */
    fun read(text: String, path: String): List<KotlinWord> {
        if (ANNOTATION !in text) return emptyList()
        val code = KotlinBodies.codeOf(text)
        val packageName = KotlinPackages.declaredPackage(text.lineSequence())
        return annotation.findAll(code).filter { isTopLevel(code, it.range.first) }.mapNotNull { wordAt(text, code, it.range.last, packageName, path) }.toList()
    }

    private fun isTopLevel(code: String, end: Int) = (0 until end).count { code[it] == '{' } == (0 until end).count { code[it] == '}' }

    private fun wordAt(text: String, code: String, argumentsStart: Int, packageName: String, path: String): KotlinWord? {
        val argumentsEnd = closingOf(code, argumentsStart) ?: return null
        val arguments = argumentsIn(text, code, argumentsStart + 1, argumentsEnd)
        val function = declaration.matchAt(code, argumentsEnd + 1)?.takeIf { !uncallable.containsMatchIn(it.groupValues[1]) } ?: return null
        val end = closingOf(code, function.range.last) ?: return null
        val parameters = splitAtCommas(code, function.range.last + 1, end).filter { code.substring(it).isNotBlank() }.mapNotNull { range ->
            val match = parameter.matchEntire(code.substring(range)) ?: return null
            val default = match.groups[3]?.let { text.substring(range.first + it.range.first + 1, range.last + 1).trim() }
            val kotlinType = libraryNameOf(match.groupValues[2], code)
            val definition = kotlinType?.let { definitionOf(match.groupValues[1], it, default) }
            if (definition == null) if (default == null) return null else return@mapNotNull null
            KotlinWord.Parameter(definition, kotlinType)
        }
        val name = function.groupValues[3]
        return KotlinWord(
            qualifiedName = if (packageName.isEmpty()) return null else "$packageName.$name",
            receiver = function.groupValues[2].ifEmpty { null }?.let { libraryNameOf(it, code) ?: return null },
            path = path,
            parameters = parameters,
            sentence = arguments["sentence"] ?: return null,
            category = arguments["category"],
            icon = arguments["icon"]?.let { icon -> CustomBlockIcon.entries.firstOrNull { it.name.replace("_", "").equals(icon, ignoreCase = true) } },
            description = arguments["description"],
            result = when (returnType.matchAt(code, end + 1)?.groupValues?.get(1)) {
                "Float" -> CustomBlockResult.NUMBER
                "String" -> CustomBlockResult.TEXT
                "Boolean" -> CustomBlockResult.TOGGLE
                else -> null
            },
        )
    }

    /**
     * What the annotation's arguments between [start] and [end] say, by parameter, leaving out the blank ones.
     */
    private fun argumentsIn(text: String, code: String, start: Int, end: Int): Map<String, String> = splitAtCommas(code, start, end).mapIndexedNotNull { index, range ->
        val name = argumentName.matchAt(code.substring(range), 0)?.groupValues?.get(1) ?: annotationParameters.getOrNull(index)
        val value = literal.findAll(text.substring(range)).joinToString("") { it.groupValues[1] }.replace(escape) { it.groupValues[1] }
        name?.takeIf { value.isNotBlank() }?.to(value)
    }.toMap()

    /**
     * [type] without its package, or null when it has the name of a library's type but [code] means another by it.
     */
    private fun libraryNameOf(type: String, code: String): String? {
        val name = type.substringAfterLast('.')
        val libraryPackage = packages[name] ?: return name
        return name.takeIf { type == "$libraryPackage.$name" || (type == name && Regex("import\\s+${Regex.escape(libraryPackage)}\\.(?:$name|\\*)(?!\\s+as\\b)").containsMatchIn(code)) }
    }

    private fun definitionOf(name: String, kotlinType: String, default: String?): PropertyDefinition? = when (kotlinType) {
        "Float", "Int", "SceneUnit" -> PropertyDefinition.Number(name, default?.removeSuffix(".sceneUnit")?.removeSuffix("f")?.toFloatOrNull() ?: 0f)
        "String" -> PropertyDefinition.Text(name, default?.let(literal::matchEntire)?.groupValues?.get(1).orEmpty())
        "Boolean" -> PropertyDefinition.Toggle(name, default == "true")
        "Color" -> PropertyDefinition.Color(name)
        "Key" -> PropertyDefinition.Key(name)
        else -> null
    }

    /**
     * The index of the parenthesis closing the one at [start].
     */
    private fun closingOf(code: String, start: Int): Int? {
        var depth = 0
        return (start until code.length).firstOrNull { index ->
            if (code[index] == '(') depth++ else if (code[index] == ')') depth--
            depth == 0
        }
    }

    /**
     * Where what the commas between [start] and [end] separate is. Angle brackets hold commas only in a type, since in a
     * default they can be comparisons.
     */
    private fun splitAtCommas(code: String, start: Int, end: Int): List<IntRange> = buildList {
        var depth = 0
        var from = start
        var isInDefault = false
        (start..end).forEach { index ->
            when (if (index == end) ',' else code[index]) {
                '(', '[', '{' -> depth++
                ')', ']', '}' -> depth--
                '<' -> if (!isInDefault) depth++
                '>' -> if (!isInDefault && code[index - 1] != '-') depth--
                '=' -> if (depth == 0) isInDefault = true
                ',' -> if (depth == 0 || index == end) {
                    add(from until index)
                    from = index + 1
                    isInDefault = false
                }
            }
        }
    }
}
