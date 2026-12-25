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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomBlockIcon
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming

/**
 * Finds the functions and properties with a `@BlockSentence` or an `@EventSentence`, top-level ones and members of classes, in the text of a Kotlin file, without compiling it, so that a project
 * that doesn't build keeps its words. A function Blocks can't call (a private, suspending, or generic one, or one that
 * needs a value Blocks don't have) is left out, and so is a property without a declared type they can read.
 */
internal object KotlinWordReader {

    /**
     * An annotation in a regular expression, whose arguments may hold calls of calls.
     */
    const val ANNOTATION_PATTERN = "@[\\w.:]++(?:\\((?:[^()]|\\((?:[^()]|\\([^()]*+\\))*+\\))*+\\))?+"
    private val getter = Regex("(?U)\\s*((?:$ANNOTATION_PATTERN\\s+|[a-z]+\\s+)*?)get\\s*\\(")

    /**
     * A top-level declaration, with the name of the class or interface it is, if any, one in backticks left out.
     */
    private val enclosing = Regex("(?mU)^(?:[^\\s}].*?)??\\b(?:(?:fun\\s+)?(?:class|interface)\\s+(?:(\\w+)|`)|(?:object|fun|va[lr])\\s)")
    private val annotation = Regex("@(Block|Event)Sentence\\s*\\(")
    private val declarationKeyword = Regex("\\b(?:fun|va[lr])\\b")
    private val whitespace = Regex("\\s+")
    private val lineBreaks = Regex("\\s*\\n\\s*")
    private val annotationParameters = listOf("sentence", "category", "icon", "description", "isExpensive", "step")
    private val eventAnnotationParameters = listOf("sentence", "description")
    private val declaration = Regex("(?U)\\s*((?:$ANNOTATION_PATTERN\\s+|[a-z]+\\s+)*?)fun\\s+(?:([\\w.]+)\\s*\\.\\s*)?(\\w+)\\s*\\(")
    private val propertyDeclaration = Regex("(?U)\\s*((?:$ANNOTATION_PATTERN\\s+|[a-z]+\\s+)*?)va[lr]\\s+(?:([\\w.]+)\\s*\\.\\s*)?(\\w+)\\s*:\\s*([\\w.]++)(?!\\s*[?<(])")
    private val parameter = Regex("(?U)\\s*(\\w+)\\s*:\\s*([^=]+?)\\s*(=[\\s\\S]*)?")
    private val givesResult = Regex("\\s*[:=](?!\\s*Unit\\b)")
    private val returnType = Regex("(?U)\\s*:\\s*([\\w.]+)\\s*[={]")
    private val argumentName = Regex("\\s*(\\w+)\\s*=")
    private val uncallable = Regex("\\b(?:private|suspend|Composable)\\b")
    private val plainTypes = setOf("Float", "Int", "String", "Boolean", "SceneUnit", "SceneOffset", "Color", "Key")
    private val modifiers = setOf("public", "internal", "private", "suspend", "inline", "tailrec", "operator", "infix", "external", "expect", "actual", "const", "lateinit", "protected", "open", "override", "final", "abstract")

    /**
     * The packages of the library types a function may take or extend, so that a class of the game's own sharing one's name
     * isn't taken for it.
     */
    private val packages = mapOf(
        "Color" to "androidx.compose.ui.graphics",
        "Key" to "androidx.compose.ui.input.key",
        "SceneUnit" to "com.pandulapeter.kubriko.types",
        "SceneOffset" to "com.pandulapeter.kubriko.types",
        "Actor" to "com.pandulapeter.kubriko.actor",
        "Positionable" to "com.pandulapeter.kubriko.actor.traits",
        "Visible" to "com.pandulapeter.kubriko.actor.traits",
        "Batched" to "com.pandulapeter.kubriko.actor.traits",
        "Manager" to "com.pandulapeter.kubriko.manager",
    )

    /**
     * The words of the file at [path], from the project's root, which holds [source], whose parameters may be of the
     * types [surroundings] know.
     */
    fun read(source: KotlinSource, path: String, surroundings: KotlinSurroundings = KotlinSurroundings()): List<KotlinWord> {
        if (!mayHaveWords(source.text)) return emptyList()
        val code = source.code
        val packageName = source.packageName
        return annotation.findAll(code).mapNotNull { match ->
            val depth = depthAt(code, match.range.first)
            val owner = ownerAt(code, match.range.first)
            if (depth > 1 || (depth == 1 && owner == null)) return@mapNotNull null
            val isEvent = match.groupValues[1] == "Event"
            if (isEvent && owner == null) return@mapNotNull null
            val word = wordAt(source.codeWithStrings, code, match.range, packageName, path, surroundings, isEvent)
            if (owner == null) word else word?.takeIf { it.receiver == null }?.copy(
                qualifiedName = "$packageName.$owner.${word.functionName}",
                owner = "$packageName.$owner",
                isProtected = isProtected(code, match.range),
            )
        }.toList()
    }

    /**
     * Where [source] declares [word], or null if it doesn't.
     */
    fun placeOf(source: KotlinSource, word: KotlinWord): Int? {
        val code = source.code
        return annotation.findAll(code).firstNotNullOfOrNull { match ->
            val end = closingOf(code, match.range.last) ?: return@firstNotNullOfOrNull null
            val declared = listOfNotNull(declaration.matchAt(code, end + 1), propertyDeclaration.matchAt(code, end + 1)).firstOrNull() ?: return@firstNotNullOfOrNull null
            val owner = ownerAt(code, match.range.first)
            declared.groups[3]?.range?.first?.takeIf { declared.groupValues[3] == word.functionName && owner == word.owner?.substringAfterLast('.') }
        }
    }

    /**
     * Whether a file holding [text] is worth reading for words.
     */
    fun mayHaveWords(text: String): Boolean = "@BlockSentence" in text || "@EventSentence" in text

    /**
     * Whether the declaration [annotation] is on says it is protected, before or after that.
     */
    private fun isProtected(code: String, annotation: IntRange): Boolean {
        val keyword = declarationKeyword.find(code, closingOf(code, annotation.last) ?: return false) ?: return false
        return "protected" in code.substring(declarationStart(code, annotation.first), keyword.range.first).split(whitespace)
    }

    internal fun depthAt(code: String, end: Int) = (0 until end).count { code[it] in "{(" } - (0 until end).count { code[it] in "})" }

    private fun wordAt(text: String, code: String, annotation: IntRange, packageName: String, path: String, surroundings: KotlinSurroundings, isEvent: Boolean): KotlinWord? {
        val argumentsEnd = closingOf(code, annotation.last) ?: return null
        val arguments = argumentsIn(text, code, annotation.last + 1, argumentsEnd, if (isEvent) eventAnnotationParameters else annotationParameters)
        if (uncallable.containsMatchIn(code.substring(declarationStart(code, annotation.first), annotation.first))) return null
        propertyDeclaration.matchAt(code, argumentsEnd + 1)?.takeUnless { isEvent }?.let { property ->
            val getterModifiers = getter.matchAt(code, property.range.last + 1)?.groupValues?.get(1).orEmpty()
            // A property is read, never waited for, so one naming a step would take no time without saying so.
            if (uncallable.containsMatchIn(property.groupValues[1] + getterModifiers) || !arguments["step"].isNullOrEmpty()) return null
            return wordOf(property, arguments, parameters = emptyList(), result = resultOf(property.groupValues[4]) ?: return null, code, packageName, path, isProperty = true)
        }
        val function = declaration.matchAt(code, argumentsEnd + 1)?.takeIf { !uncallable.containsMatchIn(it.groupValues[1]) } ?: return null
        val end = closingOf(code, function.range.last) ?: return null
        val parameters = splitAtCommas(code, function.range.last + 1, end).filter { code.substring(it).isNotBlank() }.mapNotNull { range ->
            val match = parameter.matchEntire(code.substring(range)) ?: return null
            val default = match.groups[3]?.let { text.substring(range.first + it.range.first + 1, range.last + 1).trim() }
            KotlinEnum.namedBy(match.groupValues[2], code, packageName, surroundings.enums)?.let { return@mapNotNull choiceOf(match.groupValues[1], it, default) }
            actorClassOf(match.groupValues[2], code, packageName, surroundings)?.let { return@mapNotNull KotlinWord.Parameter(PropertyDefinition.Actor(match.groupValues[1]), it, hasDefault = default != null) }
            val kotlinType = libraryNameOf(match.groupValues[2], code)
            val plain = kotlinType?.let { definitionOf(match.groupValues[1], it, default) }
            val definition = plain ?: kotlinType?.let { definitionOf(match.groupValues[1], it, default = null) }
            if (kotlinType == null || definition == null) if (default == null || isEvent) return null else return@mapNotNull null
            KotlinWord.Parameter(definition, kotlinType, hasDefault = default != null, isDefaultKnown = default != null && plain != null)
        }
        if (isEvent && (givesResult.matchesAt(code, end + 1) || !areGivenToBlocks(parameters))) return null
        val result = if (isEvent) null else resultOf(returnType.matchAt(code, end + 1)?.groupValues?.get(1))
        val step = arguments["step"]?.ifEmpty { null }?.takeUnless { isEvent }
        if (step != null && (result != null || !hasStep(code, step, receiver = function.groupValues[2], at = annotation.first, mayBeProtected = isProtected(code, annotation)))) return null
        return wordOf(function, arguments, parameters, result, code, packageName, path, isProperty = false)?.copy(isEvent = isEvent, step = step)
    }

    /**
     * Whether [code] declares the function [step] where the word [at] it does is (in the same class, or at the top
     * level), extending [receiver] as the word does (empty for none), that a routine can call every frame: taking the
     * frame's milliseconds, an `Int`, and returning a `Boolean`, and reachable wherever the word is: protected only
     * where it [mayBeProtected].
     */
    private fun hasStep(code: String, step: String, receiver: String, at: Int, mayBeProtected: Boolean): Boolean {
        val extension = if (receiver.isEmpty()) "" else Regex.escape(receiver) + "\\s*\\.\\s*"
        val declaration = Regex("(?U)\\bfun\\s+$extension${Regex.escape(step)}\\s*\\(\\s*\\w+\\s*:\\s*Int\\s*\\)\\s*:\\s*Boolean\\b(?!\\s*\\?)")
        return declaration.findAll(code).any { match ->
            val modifiers = code.substring(declarationStart(code, match.range.first), match.range.first)
            depthAt(code, match.range.first) == depthAt(code, at) && ownerAt(code, match.range.first) == ownerAt(code, at) &&
                !uncallable.containsMatchIn(modifiers) && (mayBeProtected || "protected" !in modifiers.split(whitespace))
        }
    }

    /**
     * The class or interface whose member is declared at [index] in [code], or null for a top-level declaration.
     */
    internal fun ownerAt(code: String, index: Int) = if (depthAt(code, index) == 1) enclosing.findAll(code.substring(0, index)).lastOrNull()?.groupValues?.get(1)?.ifEmpty { null } else null

    /**
     * Whether the Blocks of an Event can read all its [parameters]: one Actor at most, no place, which no Block reads, and
     * values named as their own are.
     */
    private fun areGivenToBlocks(parameters: List<KotlinWord.Parameter>): Boolean {
        val (actors, values) = parameters.map { it.definition }.partition { it is PropertyDefinition.Actor }
        return actors.size <= 1 && values.none { it is PropertyDefinition.Place } && values.indices.all { index -> PropertyNaming.validateLocal(values[index].name, values.take(index).map { it.name }, BlockTypeKind.ACTOR) == null }
    }

    /**
     * The word [declaration] makes, whose groups are its modifiers, receiver, and name, or null when no Block could reach it.
     */
    private fun wordOf(
        declaration: MatchResult,
        arguments: Map<String, String>,
        parameters: List<KotlinWord.Parameter>,
        result: CustomBlockResult?,
        code: String,
        packageName: String,
        path: String,
        isProperty: Boolean,
    ): KotlinWord? {
        return KotlinWord(
            qualifiedName = if (packageName.isEmpty()) return null else "$packageName.${declaration.groupValues[3]}",
            receiver = declaration.groupValues[2].ifEmpty { null }?.let { libraryNameOf(it, code) ?: return null },
            path = path,
            parameters = parameters,
            sentence = arguments["sentence"] ?: return null,
            category = arguments["category"],
            icon = arguments["icon"]?.let { icon -> CustomBlockIcon.entries.firstOrNull { it.name.replace("_", "").equals(icon, ignoreCase = true) } },
            description = arguments["description"],
            result = result,
            isProperty = isProperty,
            isExpensive = arguments["isExpensive"] == "true",
        )
    }

    /**
     * The parameter [name] taking an entry of [enum], starting as [default] when that names one.
     */
    private fun choiceOf(name: String, enum: KotlinEnum, default: String?): KotlinWord.Parameter {
        val entry = default?.let(enum::entryNamedBy)
        return KotlinWord.Parameter(
            definition = PropertyDefinition.Text(name, entry ?: enum.entries.first()),
            kotlinType = enum.qualifiedName,
            hasDefault = default != null,
            isDefaultKnown = entry != null,
            choices = enum.entries,
        )
    }

    private fun resultOf(kotlinType: String?) = when (kotlinType) {
        "Float" -> CustomBlockResult.NUMBER
        "String" -> CustomBlockResult.TEXT
        "Boolean" -> CustomBlockResult.TOGGLE
        else -> null
    }

    /**
     * What the annotation's arguments between [start] and [end] say, by its parameter among [parameterNames], leaving out the blank ones.
     */
    private fun argumentsIn(text: String, code: String, start: Int, end: Int, parameterNames: List<String>): Map<String, String> = splitAtCommas(code, start, end).mapIndexedNotNull { index, range ->
        val named = argumentName.matchAt(code.substring(range), 0)
        val name = named?.groupValues?.get(1) ?: parameterNames.getOrNull(index)
        val literal = text.substring(range.first + (named?.value?.length ?: 0), range.last + 1)
        val value = KotlinLiterals.textOf(literal) ?: literal.trim().takeIf { it == "true" }
        if (name == null || value.isNullOrBlank()) null else name to value.trim().replace(lineBreaks, " ")
    }.toMap()

    /**
     * [type] without its package, or null when it has the name of a library's type but [code] means another by it.
     */
    private fun libraryNameOf(type: String, code: String): String? {
        val name = type.substringAfterLast('.')
        val libraryPackage = packages[name] ?: return name
        return name.takeIf { type == "$libraryPackage.$name" || (type == name && Regex("import\\s+${Regex.escape(libraryPackage)}\\.(?:$name\\b|\\*)(?!\\s+as\\b)").containsMatchIn(code)) }
    }

    /**
     * The class of Actors [type] names in [code], a file of [packageName]: a Trait every generated Actor has or
     * a generated class, or null when it is none. As in Kotlin, a whole package's import gives way to one by name and to the
     * file's own package.
     */
    private fun actorClassOf(type: String, code: String, packageName: String, surroundings: KotlinSurroundings): String? {
        val name = type.substringAfterLast('.')
        if (name in KotlinWord.actorTraits) return libraryNameOf(type, code)
        val generatedPackage = surroundings.generatedPackage ?: return null
        if (!name.all { it.isLetterOrDigit() || it == '_' }) return null
        if (type != name) return name.takeIf { type == "$generatedPackage.$name" }
        val imported = Regex("(?U)import\\s+([\\w.`]+)\\.$name\\s*(?:\\n|;|$)").find(code)?.groupValues?.get(1)?.replace("`", "")
        val isGenerated = if (imported == null) "$packageName.$name" !in surroundings.classNames && Regex("import\\s+${Regex.escape(generatedPackage)}\\.\\*").containsMatchIn(code) else imported == generatedPackage
        return name.takeIf { isGenerated && it !in plainTypes }
    }

    /**
     * The parameter [name] as Blocks give it a value, starting as [default], or null when they can't or it isn't a plain one.
     */
    private fun definitionOf(name: String, kotlinType: String, default: String?): PropertyDefinition? = when (kotlinType) {
        "Float", "Int", "SceneUnit" -> (if (default == null) 0f else KotlinLiterals.numberOf(default))?.let { PropertyDefinition.Number(name, it) }
        "String" -> (if (default == null) "" else KotlinLiterals.textOf(default))?.let { PropertyDefinition.Text(name, it) }
        "Boolean" -> (if (default == null) false else default.toBooleanStrictOrNull())?.let { PropertyDefinition.Toggle(name, it) }
        "Color" -> PropertyDefinition.Color(name).takeIf { default == null }
        "Key" -> PropertyDefinition.Key(name).takeIf { default == null }
        "SceneOffset" -> PropertyDefinition.Place(name).takeIf { default == null }
        else -> null
    }

    /**
     * Where the declaration annotated at [annotation] starts, with the annotations and modifiers before that one.
     */
    internal fun declarationStart(code: String, annotation: Int): Int {
        var start = annotation
        while (true) {
            var end = start
            while (end > 0 && code[end - 1].isWhitespace()) end--
            val nameEnd = if (end > 0 && code[end - 1] == ')') openingOf(code, end - 1) else end
            var nameStart = nameEnd
            while (nameStart > 0 && (code[nameStart - 1].isLetterOrDigit() || code[nameStart - 1] in "_.:")) nameStart--
            start = when {
                nameStart == nameEnd -> return start
                nameStart > 0 && code[nameStart - 1] == '@' -> nameStart - 1
                nameEnd == end && code.substring(nameStart, nameEnd) in modifiers -> nameStart
                else -> return start
            }
        }
    }

    /**
     * The index of the parenthesis the one at [end] closes, or 0.
     */
    private fun openingOf(code: String, end: Int): Int {
        var depth = 0
        return (end downTo 0).firstOrNull { index ->
            if (code[index] == ')') depth++ else if (code[index] == '(') depth--
            depth == 0
        } ?: 0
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
