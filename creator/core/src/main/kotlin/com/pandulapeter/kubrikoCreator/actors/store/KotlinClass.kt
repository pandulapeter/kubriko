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
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.InputTrait
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinManagerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.PluginManagers
import com.pandulapeter.kubrikoCreator.project.KotlinPackages

/**
 * A top-level class of the project that can be extended, or an interface, as its source text says without compiling it.
 *
 * @param superclass The type whose constructor it calls, as written, or null when it extends none.
 * @param interfaces The other types it is, as written.
 * @param imports What its file imports, which those names go by.
 * @param isAbstract Whether only the classes extending it have instances.
 * @param needs The parameters its constructor has to be given, whose types are as written.
 */
internal data class KotlinClass(
    val qualifiedName: String,
    val path: String,
    val superclass: String?,
    val interfaces: List<String>,
    val members: List<Member>,
    val imports: Set<String>,
    val isInterface: Boolean = false,
    val isAbstract: Boolean = isInterface,
    val needs: List<Parameter> = emptyList(),
) {
    data class Parameter(val name: String, val type: String)

    /**
     * @param type Its type as written, for a property.
     * @param parameters The names of its parameters, for a function.
     * @param parameterTypes Their types, without the packages some are written with.
     */
    data class Member(
        val name: String,
        val modifiers: Set<String>,
        val type: String?,
        val isFunction: Boolean,
        val parameters: List<String> = emptyList(),
        val parameterTypes: List<String> = emptyList(),
    ) {
        /**
         * Its name, and those of the properties whose accessors a function of this name would be on the JVM.
         */
        val takenNames: List<String>
            get() {
                val accessed = if (isFunction) accessor.matchEntire(name)?.groupValues?.get(1) else null
                return listOfNotNull(name, accessed?.replaceFirstChar { it.lowercase() }, accessed?.let { "is$it" })
            }
    }

    private val packageName get() = qualifiedName.substringBeforeLast('.')

    /**
     * Whether it is a Manager that can be created with nothing given to it.
     */
    val isManager get() = !isAbstract && needs.isEmpty() && extendsManager

    /**
     * Whether it is a Manager itself, rather than through another hand-written class.
     */
    val extendsManager get() = superclass != null && names(superclass, "Manager", "com.pandulapeter.kubriko.manager")

    /**
     * Whether [type], as written in its file, is the one called [name] of [packageName].
     */
    private fun names(type: String, name: String, packageName: String) =
        type == "$packageName.$name" || (type == name && ("$packageName.$name" in imports || "$packageName.*" in imports))

    /**
     * The one of [classes] that [type] names in its file: one imported by name, then one of its own package, then one of an
     * imported package.
     */
    private fun named(type: String, classes: Map<String, KotlinClass>): KotlinClass? {
        if ('.' in type) return classes[type]
        return (imports.firstOrNull { it.endsWith(".$type") } ?: "$packageName.$type".takeIf { it in classes })?.let { return classes[it] }
            ?: imports.filter { it.endsWith(".*") }.firstNotNullOfOrNull { classes[it.removeSuffix("*") + type] }
    }

    private fun traitNamed(type: String) = traitsWithPackages.entries.firstOrNull { (trait, packageName) -> names(type, trait, packageName) }?.key

    /**
     * It as a parent Actor types can have, or null when the generated classes couldn't extend it: one that isn't an Actor, whose
     * Traits need members only the generated class can give, or that has members of its names. The game gets the Managers of the
     * input Traits it has ([PluginManagers]).
     */
    fun parentIn(classes: Map<String, KotlinClass>): KotlinParent? {
        if (isInterface || needs.size > 1 || needs.any { !isBody(it.type) }) return null
        val line = lineIn(classes)
        if (line.last().superclass != null) return null
        val traits = HashSet<String>()
        val types = typesOf(line, classes, traits) ?: return null
        if ("Batched" in traits) traits += "Visible"
        val members = membersOf(types)
        val inputs = InputTrait.entries.filter { it.trait in traits }
        val overrideKeys = members.associateWith { member -> member.overrideKeyAmong(inputs) }.filterValues { it != null }
        val overrides = overrideKeys.keys.toList()
        val (abstract, concrete) = (members - overrides.toSet()).partition { "abstract" in it.modifiers }
        if (traits.isEmpty() || overrides.any { "final" in it.modifiers } || ("Dynamic" in traits && overrides.none { it.name == "update" })) return null
        val body = concrete.firstOrNull { !it.isFunction && it.name == "body" && "override" in it.modifiers }
        if (body != null && (needs.isEmpty() || body.type == null || types.none { body in it.members && it.names(body.type, "BoxBody", BODY_PACKAGE) })) return null
        val ownMembers = concrete.filterTo(HashSet()) { member ->
            member == body || ("override" in member.modifiers && traits.any { member.name == givenByTraits[it] && member.isFunction == (member.name == "draw") })
        }
        val ownNames = ownMembers.mapTo(HashSet()) { it.name }
        if (givenByTraits.any { (trait, member) -> trait in traits && trait in needingMembers && member !in ownNames }) return null
        // What a Batched Actor is drawn as is its look, whatever it draws itself.
        val isDrawn = (if ("Batched" in traits) "look" else "draw") in ownNames
        if ((concrete - ownMembers).any { it.isGenerated || KotlinManagerCode.isField(it.name) } || (!isDrawn && "draw" in ownNames)) return null
        // The generated class would get another one with its look.
        if (!isDrawn && "Visible" in traits && "Batched" !in traits && concrete.any { it.name == "shouldClip" }) return null
        val (read, needed) = abstract.partition { member -> types.first { member in it.members }.isAppearance(member) }
        val properties = needed.map { member -> types.first { member in it.members }.propertyOf(member, BlockTypeKind.ACTOR) ?: return null }
        return KotlinParent(
            qualifiedName = qualifiedName,
            path = path,
            properties = properties,
            memberNames = concrete.flatMapTo(HashSet()) { it.takenNames } + inputs.flatMap { it.functionNames },
            overrides = overrideKeys.values.filterNotNullTo(HashSet()),
            types = types.mapTo(LinkedHashSet()) { it.qualifiedName },
            bodyParameter = needs.singleOrNull()?.name,
            hasBody = body != null,
            isDrawn = isDrawn,
            hasCollisionMask = "collisionMask" in ownNames,
            inputTraits = inputs.mapTo(HashSet()) { it.trait },
            appearance = read.mapTo(HashSet()) { it.name },
        )
    }

    /**
     * The key the generated class knows this member by when it overrides one of the functions Kubriko calls (an input
     * function's overloads tell apart by their parameters), or null when it is none of them.
     */
    private fun Member.overrideKeyAmong(inputs: List<InputTrait>): String? {
        if (!isFunction || "override" !in modifiers || "abstract" in modifiers) return null
        if (name in generatedOverrides) return name
        return inputs.firstNotNullOfOrNull { it.keyOf(name, parameters.size) }
    }

    /**
     * It and the hand-written classes it extends, nearest first.
     */
    fun lineIn(classes: Map<String, KotlinClass>): List<KotlinClass> =
        generateSequence(this) { declaring -> declaring.superclass?.let { declaring.named(it, classes) } }.take(MAX_DEPTH).toList()

    /**
     * The classes of [line] and the hand-written interfaces they are, with the Traits among those added to [traits], or null
     * when one is something unknown.
     */
    fun typesOf(line: List<KotlinClass>, classes: Map<String, KotlinClass>, traits: MutableSet<String>): List<KotlinClass>? {
        val types = line.toMutableList()
        var index = 0
        var steps = 0
        while (index < types.size) {
            if (steps++ > MAX_STEPS) return null
            val declaring = types[index++]
            declaring.interfaces.forEach { type ->
                val trait = declaring.traitNamed(type)
                if (trait != null) {
                    traits += trait
                } else {
                    // Moved behind each type that is it, since those say what it does.
                    val known = declaring.named(type, classes)?.takeIf { it.isInterface } ?: return null
                    val position = types.indexOf(known)
                    if (position >= 0) types.removeAt(position)
                    if (position in 0..<index) index--
                    types += known
                }
            }
        }
        return types
    }

    /**
     * What [types] declare that a class extending them sees. The nearest type to declare a member says what it is, by its name
     * and, for a function, what it takes.
     */
    fun membersOf(types: List<KotlinClass>): List<Member> = types.flatMap { it.members }.filter { "private" !in it.modifiers }.distinctBy { Triple(it.name, it.isFunction, it.parameterTypes) }

    /**
     * Whether the abstract [member] is a part of how the Actor looks, which every generated class has.
     */
    private fun isAppearance(member: Member) = !member.isFunction && member.type != null && member.modifiers.none { it == "protected" || it == "internal" } &&
        ((member.name == "color" && names(member.type, "Color", "androidx.compose.ui.graphics")) || (member.name == "opacity" && member.type == "Float"))

    private fun isBody(type: String) = names(type, "BoxBody", BODY_PACKAGE) || names(type, "PointBody", BODY_PACKAGE)

    /**
     * Whether it overrides a function called [name] with other names for its [parameters], which calls would then have to use.
     */
    fun renamesParametersOf(name: String, parameters: List<String>) =
        members.any { it.isFunction && it.name == name && "override" in it.modifiers && it.parameters.size == parameters.size && it.parameters != parameters }

    /**
     * Whether a class that is this type can override its function called [name] taking [parameterTypes], or null when it
     * declares none.
     */
    fun isOpen(name: String, parameterTypes: List<String>): Boolean? = members.firstOrNull { it.isFunction && it.name == name && it.parameterTypes == parameterTypes }
        ?.let { "final" !in it.modifiers && (isInterface || "open" in it.modifiers || "override" in it.modifiers) }

    /**
     * The Property a type of [kind] needs for the abstract [member], or null when no Property is like it.
     */
    fun propertyOf(member: Member, kind: BlockTypeKind): PropertyDefinition? = when {
        member.isFunction || "protected" in member.modifiers || "internal" in member.modifiers || PropertyNaming.validate(member.name, emptyList(), kind) != null -> null
        member.type == "Float" -> PropertyDefinition.Number(member.name)
        member.type == "String" -> PropertyDefinition.Text(member.name)
        member.type == "Boolean" -> PropertyDefinition.Toggle(member.name)
        member.type != null && names(member.type, "Color", "androidx.compose.ui.graphics") -> PropertyDefinition.Color(member.name)
        else -> null
    }

    companion object {
        private const val MAX_DEPTH = 20
        private const val MAX_STEPS = 1000
        private const val BODY_PACKAGE = "com.pandulapeter.kubriko.actor.body"

        /**
         * The functions Kubriko calls that the generated classes also have.
         */
        private val generatedOverrides = setOf("onAdded", "onRemoved", "update")

        /**
         * The Traits a parent may have: those every generated Actor is or can be, and those hearing input.
         */
        private val traitsWithPackages = listOf("Positionable", "Visible", "Batched", "Dynamic", "LayerAware", "Disposable", "Group", "Unique").associateWith { "com.pandulapeter.kubriko.actor.traits" } +
            ("Actor" to "com.pandulapeter.kubriko.actor") + ("Collidable" to "com.pandulapeter.kubriko.collision") +
            InputTrait.entries.associate { it.trait to it.packageName }

        /**
         * The member each of these Traits is about, which a parent may have itself.
         */
        private val givenByTraits = mapOf("Visible" to "draw", "Batched" to "look", "Collidable" to "collisionMask", "Group" to "actors")

        /**
         * Those whose member the generated classes don't have for their parent.
         */
        private val needingMembers = setOf("Collidable", "Group")

        /**
         * What a parent may override for good, since no generated class does.
         */
        private val leftToParents = setOf("layerIndex", "drawingOrder", "isVisible", "shouldClip")

        /**
         * What begins the names of the functions the generated classes run Events in.
         */
        private val eventFunctions = Regex("on(?:AddedToScene|EveryFrame|EdgeTouched|LeftScene|RemovedFromScene|KeyPressed\\w*|KeyReleased\\w*|CollisionWith\\w*|\\w+Received|\\w+Finished|\\w+Started|\\w+Ended)(?:While\\w+)?|whileKeyHeld\\w+")

        private val accessor = Regex("(?:get|set)([A-Z]\\w*)")

        /**
         * Whether the generated classes may declare a member of this name, or one with such an accessor, themselves.
         */
        private val Member.isGenerated
            get() = if (isFunction) {
                name != "dispose" && (CustomBlockNaming.isDeclaredByGeneratedClasses(name) || eventFunctions.matches(name) || takenNames.any { (it != name || it.startsWith("is")) && PropertyNaming.isDeclaredByGeneratedClasses(it) })
            } else {
                name !in leftToParents && PropertyNaming.validate(name, emptyList(), BlockTypeKind.ACTOR) == NameProblem.PROPERTY_RESERVED
            }

        private val declaration = Regex("(?mU)^((?:${KotlinWordReader.ANNOTATION_PATTERN}\\s+|[a-z]+[ \\t]+)*)(class|interface)[ \\t]+(\\w+)")
        private const val MODIFIERS = "public|private|protected|internal|abstract|open|final|override|lateinit|const|suspend|inline|operator|infix|tailrec"
        private val member = Regex("(?U)((?:\\b(?:$MODIFIERS)\\s+)*)\\b(fun|va[lr])\\s+(?:<[^>]*>\\s*)?(?:[\\w.<>?]+\\.)?(\\w+)\\s*(?::\\s*([\\w.]+\\??))?")
        private val nestedDeclaration = Regex("\\b(?:class|object|interface)\\b")
        private val secondaryConstructor = Regex("\\bconstructor\\s*\\(")
        private val importLine = Regex("(?mU)^import\\s+([\\w.`]+(?:\\.\\*)?)\\s*;?\\s*$")
        private val hiding = setOf("private", "internal", "protected", "sealed", "expect", "inline", "value")

        /**
         * The classes the Kotlin file at [path], which holds [text], declares that others can extend, and its Managers.
         */
        fun allIn(text: String, path: String): List<KotlinClass> {
            if ("abstract" !in text && "open" !in text && "interface" !in text && "Manager" !in text) return emptyList()
            val code = KotlinBodies.codeOf(text)
            val packageName = KotlinPackages.declaredPackage(text.lineSequence()).ifEmpty { return emptyList() }
            val imports = importLine.findAll(code).mapTo(HashSet()) { it.groupValues[1].replace("`", "") }
            return declaration.findAll(code).mapNotNull { match ->
                val modifiers = modifiersIn(match.groupValues[1])
                val isInterface = match.groupValues[2] == "interface"
                val isAbstract = isInterface || "abstract" in modifiers
                if (!isInterface && modifiers.any { it in hiding }) return@mapNotNull null
                classFrom(code, match.range.last + 1, "$packageName.${match.groupValues[3]}", path, imports, isInterface)?.copy(isAbstract = isAbstract)
                    ?.takeIf { isAbstract || "open" in modifiers || it.isManager }
            }.toList()
        }

        /**
         * The class called [qualifiedName], whose name ends at [start] in [code], or null when it has type parameters or hides its constructor.
         */
        private fun classFrom(code: String, start: Int, qualifiedName: String, path: String, imports: Set<String>, isInterface: Boolean): KotlinClass? {
            val bodyStart = outsideBrackets(code, start).firstOrNull { (index, char) -> char == '{' || (char == '\n' && endsHeader(code, index)) }?.first ?: code.length
            val header = code.substring(start, bodyStart)
            val colon = outsideBrackets(header, 0).firstOrNull { it.second == ':' }?.first ?: header.length
            val constructor = header.substring(0, colon).trim()
            if (constructor.startsWith('<') || hiding.any { Regex("\\b$it\\s+constructor").containsMatchIn(constructor) }) return null
            val parameters = constructor.substringAfter('(', "").substringBeforeLast(')')
            val supertypes = splitOutsideBrackets(header.substring((colon + 1).coerceAtMost(header.length)))
            if (supertypes.any { '<' in it || " by " in it }) return null
            val bodyEnd = if (bodyStart < code.length && code[bodyStart] == '{') closingOf(code, bodyStart) else bodyStart
            val body = if (bodyEnd > bodyStart) code.substring(bodyStart + 1, bodyEnd) else ""
            if ('(' !in constructor && secondaryConstructor.containsMatchIn(ownLevelOf(body))) return null
            return KotlinClass(
                qualifiedName = qualifiedName,
                path = path,
                superclass = supertypes.firstOrNull { it.endsWith(')') }?.substringBefore('(')?.trim(),
                interfaces = supertypes.filterNot { it.endsWith(')') },
                members = membersIn(splitOutsideBrackets(parameters).joinToString("\n"), isInterface = false) + membersIn(body, isInterface),
                imports = imports,
                isInterface = isInterface,
                needs = splitOutsideBrackets(parameters).filter { '=' !in it }.map { parameter ->
                    val declaration = parameter.substringBefore(':').trim().split(' ')
                    Parameter(name = declaration.last(), type = (if ("vararg" in declaration) "vararg " else "") + parameter.substringAfter(':').trim())
                },
            )
        }

        /**
         * The members [body] declares itself, an interface's being abstract unless they say what they do.
         */
        private fun membersIn(body: String, isInterface: Boolean): List<Member> {
            val ownCharacters = outsideBrackets(body, 0).toList()
            val ownLevel = ownLevelOf(body)
            val matches = member.findAll(ownLevel).toList()
            return matches.mapIndexed { index, match ->
                val rest = ownLevel.substring(match.range.last + 1, matches.getOrNull(index + 1)?.range?.first ?: ownLevel.length)
                val isAbstract = isInterface && rest.substring(0, nestedDeclaration.find(rest)?.range?.first ?: rest.length).none { it in "{=" }
                val parameters = if (match.groupValues[2] == "fun") parametersFrom(body, ownCharacters.getOrNull(ownLevel.indexOf('(', match.groups[3]!!.range.last))?.first) else emptyList()
                Member(
                    name = match.groupValues[3],
                    modifiers = modifiersIn(match.groupValues[1]) + if (isAbstract) setOf("abstract") else emptySet(),
                    type = match.groupValues[4].ifEmpty { null },
                    isFunction = match.groupValues[2] == "fun",
                    parameters = parameters.map { it.substringBefore(':').trim().substringAfterLast(' ') },
                    parameterTypes = parameters.map { it.substringAfter(':').substringBefore('=').trim().substringAfterLast('.') },
                )
            }
        }

        /**
         * The parameters, as written, in the parentheses of [code] opening at [start].
         */
        private fun parametersFrom(code: String, start: Int?): List<String> {
            val end = start?.let { outsideBrackets(code, it).drop(1).firstOrNull { (_, char) -> char == ')' }?.first } ?: return emptyList()
            return splitOutsideBrackets(code.substring(start + 1, end))
        }

        private fun ownLevelOf(body: String) = buildString { outsideBrackets(body, 0).forEach { append(it.second) } }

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

        /**
         * The parts of [code] between its commas in no brackets, type arguments' angle brackets included: one opens right
         * after a name in a part's type, never in a default value after its `=`, and an arrow's `>` closes none.
         */
        private fun splitOutsideBrackets(code: String): List<String> {
            var typeArgumentDepth = 0
            var isInDefaultValue = false
            val commas = outsideBrackets(code, 0).filter { (index, char) ->
                when {
                    isInDefaultValue -> Unit
                    char == '=' && typeArgumentDepth == 0 -> isInDefaultValue = true
                    char == '<' && code.getOrNull(index - 1)?.isLetterOrDigit() == true -> typeArgumentDepth++
                    char == '>' && typeArgumentDepth > 0 && code.getOrNull(index - 1) != '-' -> typeArgumentDepth--
                }
                (char == ',' && typeArgumentDepth == 0).also { if (it) isInDefaultValue = false }
            }.map { it.first }.toList()
            return (listOf(-1) + commas).zip(commas + code.length) { from, to -> code.substring(from + 1, to).trim() }.filter { it.isNotEmpty() }
        }

        private fun closingOf(code: String, start: Int) = outsideBrackets(code, start).drop(1).firstOrNull { it.second == '}' }?.first ?: code.length
    }
}
