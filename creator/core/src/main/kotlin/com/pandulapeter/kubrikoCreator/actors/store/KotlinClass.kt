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
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.project.KotlinPackages

/**
 * A top-level class of the project that can be extended, as its source text says without compiling it.
 *
 * @param superclass The type whose constructor it calls, as written, or null when it extends none.
 * @param interfaces The other types it is, as written.
 * @param imports What its file imports, which those names go by.
 */
internal data class KotlinClass(
    val qualifiedName: String,
    val path: String,
    val superclass: String?,
    val interfaces: List<String>,
    val members: List<Member>,
    val imports: Set<String>,
) {
    /**
     * @param type Its type as written, for a property.
     */
    data class Member(
        val name: String,
        val modifiers: Set<String>,
        val type: String?,
        val isFunction: Boolean,
    )

    private val packageName get() = qualifiedName.substringBeforeLast('.')

    /**
     * Whether [type], as written in its file, is the one called [name] of [packageName].
     */
    private fun names(type: String, name: String, packageName: String) =
        type == "$packageName.$name" || (type == name && ("$packageName.$name" in imports || "$packageName.*" in imports))

    /**
     * The one of [classes] it extends: one imported by name, then one of its own package, then one of an imported package.
     */
    private fun superclassIn(classes: Map<String, KotlinClass>): KotlinClass? {
        val name = superclass ?: return null
        if ('.' in name) return classes[name]
        return (imports.firstOrNull { it.endsWith(".$name") } ?: "$packageName.$name".takeIf { it in classes })?.let { return classes[it] }
            ?: imports.filter { it.endsWith(".*") }.firstNotNullOfOrNull { classes[it.removeSuffix("*") + name] }
    }

    /**
     * It as a parent Actor types can have, or null when the generated classes couldn't extend it: one that isn't an Actor, whose
     * Traits need a Manager or members only the generated class can give, or that has members of its names.
     */
    fun parentIn(classes: Map<String, KotlinClass>, projectTypes: Set<String>): KotlinParent? {
        val line = generateSequence(this) { it.superclassIn(classes) }.take(MAX_DEPTH).toList()
        if (line.last().superclass != null) return null
        val traits = line.flatMap { declaring -> declaring.interfaces.map { type -> traitsWithPackages.entries.firstOrNull { (trait, packageName) -> declaring.names(type, trait, packageName) }?.key ?: if (declaring.isOfProject(type, projectTypes)) null else return null } }.filterNotNull()
        // The nearest class to declare a member says what it is, by its name and whether it is a function.
        val members = line.flatMap { it.members }.filter { "private" !in it.modifiers }.distinctBy { it.name to it.isFunction }
        val overrides = members.filter { it.isFunction && it.name in generatedOverrides && "override" in it.modifiers && "abstract" !in it.modifiers }
        val (abstract, concrete) = (members - overrides.toSet()).partition { "abstract" in it.modifiers }
        if (traits.isEmpty() || overrides.any { "final" in it.modifiers } || ("Dynamic" in traits && overrides.none { it.name == "update" })) return null
        if (concrete.any { it.isGenerated }) return null
        val properties = abstract.map { member -> line.first { member in it.members }.propertyOf(member) ?: return null }
        return KotlinParent(qualifiedName, path, properties, concrete.mapTo(HashSet()) { it.name }, overrides.mapTo(HashSet()) { it.name })
    }

    private fun isOfProject(type: String, projectTypes: Set<String>) = type in projectTypes || "$packageName.$type" in projectTypes ||
        imports.any { import -> (if (import.endsWith(".*")) import.removeSuffix("*") + type else import.takeIf { it.endsWith(".$type") }) in projectTypes }

    /**
     * The Property the abstract [member] needs, or null when no Property is like it.
     */
    private fun propertyOf(member: Member): PropertyDefinition? = when {
        member.isFunction || "protected" in member.modifiers || "internal" in member.modifiers || PropertyNaming.validate(member.name, emptyList(), BlockTypeKind.ACTOR) != null -> null
        member.type == "Float" -> PropertyDefinition.Number(member.name)
        member.type == "String" -> PropertyDefinition.Text(member.name)
        member.type == "Boolean" -> PropertyDefinition.Toggle(member.name)
        member.type != null && names(member.type, "Color", "androidx.compose.ui.graphics") -> PropertyDefinition.Color(member.name)
        else -> null
    }

    companion object {
        private const val MAX_DEPTH = 20

        /**
         * The functions Kubriko calls that the generated classes also have.
         */
        private val generatedOverrides = setOf("onAdded", "onRemoved", "update")

        /**
         * The Traits every generated Actor is or can be, without a Manager.
         */
        private val traitsWithPackages = listOf("Positionable", "Visible", "Batched", "Dynamic", "LayerAware", "Disposable").associateWith { "com.pandulapeter.kubriko.actor.traits" } +
            ("Actor" to "com.pandulapeter.kubriko.actor")

        /**
         * What a parent may override for good, since no generated class does.
         */
        private val leftToParents = setOf("layerIndex", "drawingOrder", "isVisible", "shouldClip", "dispose")

        /**
         * What begins the names of the functions the generated classes run Events in.
         */
        private val eventFunctions = Regex("on(?:AddedToScene|EveryFrame|EdgeTouched|LeftScene|RemovedFromScene|KeyPressed\\w*|KeyReleased\\w*|CollisionWith\\w*|\\w+Received|\\w+Finished)|whileKeyHeld\\w+")

        /**
         * Whether the generated classes may declare a member of this name themselves.
         */
        private val Member.isGenerated
            get() = name !in leftToParents && if (isFunction) CustomBlockNaming.isDeclaredByGeneratedClasses(name) || eventFunctions.matches(name) else PropertyNaming.validate(name, emptyList(), BlockTypeKind.ACTOR) != null

        private val declaration = Regex("(?mU)^((?:${KotlinWordReader.ANNOTATION_PATTERN}\\s+|[a-z]+[ \\t]+)*)class[ \\t]+(\\w+)")
        private val member = Regex("(?U)((?:\\b[a-z]+\\s+)*)\\b(fun|va[lr])\\s+(?:<[^>]*>\\s*)?(\\w+)\\s*(?::\\s*([\\w.]+\\??))?")
        private val importLine = Regex("(?mU)^import\\s+([\\w.]+(?:\\.\\*)?)\\s*;?\\s*$")
        private val hiding = setOf("private", "internal", "protected", "sealed", "expect", "inline", "value")

        /**
         * The classes the Kotlin file at [path], which holds [text], declares that a generated one can extend without giving
         * their constructor anything.
         */
        fun allIn(text: String, path: String): List<KotlinClass> {
            if ("abstract" !in text && "open" !in text) return emptyList()
            val code = KotlinBodies.codeOf(text)
            val packageName = KotlinPackages.declaredPackage(text.lineSequence()).ifEmpty { return emptyList() }
            val imports = importLine.findAll(code).mapTo(HashSet()) { it.groupValues[1] }
            return declaration.findAll(code).mapNotNull { match ->
                val modifiers = modifiersIn(match.groupValues[1])
                if (("abstract" !in modifiers && "open" !in modifiers) || modifiers.any { it in hiding }) return@mapNotNull null
                classFrom(code, match.range.last + 1, "$packageName.${match.groupValues[2]}", path, imports)
            }.toList()
        }

        /**
         * The class called [qualifiedName], whose name ends at [start] in [code], or null when it has type parameters, or a constructor taking or hiding something.
         */
        private fun classFrom(code: String, start: Int, qualifiedName: String, path: String, imports: Set<String>): KotlinClass? {
            val bodyStart = outsideBrackets(code, start).firstOrNull { (index, char) -> char == '{' || (char == '\n' && endsHeader(code, index)) }?.first ?: code.length
            val header = code.substring(start, bodyStart)
            val colon = outsideBrackets(header, 0).firstOrNull { it.second == ':' }?.first ?: header.length
            val constructor = header.substring(0, colon).trim()
            if (constructor.startsWith('<') || hiding.any { Regex("\\b$it\\s+constructor").containsMatchIn(constructor) }) return null
            val parameters = constructor.substringAfter('(', "").substringBeforeLast(')')
            if (splitOutsideBrackets(parameters).any { '=' !in it }) return null
            val supertypes = splitOutsideBrackets(header.substring((colon + 1).coerceAtMost(header.length)))
            if (supertypes.any { '<' in it || " by " in it }) return null
            val bodyEnd = if (bodyStart < code.length && code[bodyStart] == '{') closingOf(code, bodyStart) else bodyStart
            return KotlinClass(
                qualifiedName = qualifiedName,
                path = path,
                superclass = supertypes.firstOrNull { it.endsWith(')') }?.substringBefore('(')?.trim(),
                interfaces = supertypes.filterNot { it.endsWith(')') },
                members = membersIn(splitOutsideBrackets(parameters).joinToString("\n")) + membersIn(if (bodyEnd > bodyStart) code.substring(bodyStart + 1, bodyEnd) else ""),
                imports = imports,
            )
        }

        private fun membersIn(body: String): List<Member> {
            val ownLevel = StringBuilder()
            outsideBrackets(body, 0).forEach { ownLevel.append(it.second) }
            return member.findAll(ownLevel).map { match -> Member(match.groupValues[3], modifiersIn(match.groupValues[1]), match.groupValues[4].ifEmpty { null }, isFunction = match.groupValues[2] == "fun") }.toList()
        }

        private fun modifiersIn(text: String) = text.split(Regex("\\s+")).filterTo(HashSet()) { it.isNotEmpty() && it[0] != '@' }

        /**
         * Whether a class without a body ends at the line break at [index].
         */
        private fun endsHeader(code: String, index: Int): Boolean {
            val next = code.substring(index).trimStart()
            val before = code.substring(0, index).trimEnd()
            return !next.startsWith(':') && !next.startsWith('{') && !next.startsWith('(') && !before.endsWith(',') && !before.endsWith(':')
        }

        /**
         * The characters of [code] from [start] that are in no brackets, with the opening ones, by their index.
         */
        private fun outsideBrackets(code: String, start: Int): Sequence<Pair<Int, Char>> = sequence {
            var depth = 0
            for (index in start until code.length) {
                val char = code[index]
                if (char in ")}]") depth = (depth - 1).coerceAtLeast(0)
                if (depth == 0) yield(index to char)
                if (char in "({[") depth++
            }
        }

        private fun splitOutsideBrackets(code: String): List<String> {
            val commas = outsideBrackets(code, 0).filter { it.second == ',' }.map { it.first }.toList()
            return (listOf(-1) + commas).zip(commas + code.length) { from, to -> code.substring(from + 1, to).trim() }.filter { it.isNotEmpty() }
        }

        private fun closingOf(code: String, start: Int) = outsideBrackets(code, start).drop(1).firstOrNull { it.second == '}' }?.first ?: code.length
    }
}
