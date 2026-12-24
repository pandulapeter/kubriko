/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * The names of custom Blocks, which are the names of the functions their type's generated class declares, so they may
 * not be one the class (or what it extends) already has.
 */
public object CustomBlockNaming {

    /**
     * The name a new custom Block gets when it isn't taken yet.
     */
    public const val DEFAULT_NAME: String = "doSomething"

    /**
     * The functions a generated Actor or Manager class declares or inherits by these names.
     */
    private val reservedNames = setOf(
        "update", "draw", "save", "dispose", "log", "manager", "equals", "hashCode", "toString", "copy",
        "handleActiveKeys", "autoInitializingLazy", "asStateFlow", "asStateFlowOnMainThread", "processModifier", "processOverlayModifier",
        "bounceOff", "velocityInDirection", "velocityFromKeys", "setFrame", "stepAnimation", "stopCounting", "asText", StateNaming.SWITCH_FUNCTION,
    ) + AnimationNaming.reservedNames

    /**
     * What begins the names of the functions the generated classes run Events in (`onEveryFrame`, `whileKeyHeldSpace`),
     * those Kubriko calls (`onAdded`), and the accessors Kotlin gives Properties (`getScore`, `isAlive`), each followed by
     * an uppercase letter or a digit.
     */
    private val reservedPrefixes = listOf("on", "whileKeyHeld", "get", "set", "is")

    /**
     * The functions Actors tell a Manager type they came or went through (`notifyEnemyAdded`, `notifyEnemyRemoved`), for
     * any Actor type the project has or gets later.
     */
    private val actorWatchFunctions = Regex("notify[^a-z]\\w*(?:Added|Removed)")

    internal fun isDeclaredByGeneratedClasses(function: String) = function in reservedNames

    /**
     * [base], or the first of base2, base3, … that isn't among [takenNames].
     */
    public fun freeName(base: String, takenNames: Collection<String>): String = generateSequence(1) { it + 1 }
        .map { if (it == 1) base else "$base$it" }
        .first { validate(it, takenNames) == null }

    /**
     * The name of a custom Block reading as [sentence]: its first words in camel case, or the [DEFAULT_NAME] if they make none.
     */
    public fun nameFor(sentence: String): String {
        val words = Regex("[A-Za-z0-9]+").findAll(sentence.replace("'", "")).map { it.value.lowercase() }.take(MAXIMUM_WORDS).toList()
        val name = words.joinToString("") { it.replaceFirstChar(Char::uppercaseChar) }.replaceFirstChar(Char::lowercaseChar)
        return name.takeIf(::isValid) ?: DEFAULT_NAME
    }

    private const val MAXIMUM_WORDS = 5

    /**
     * Why [name] can't be the name of a custom Block of a type whose custom Blocks (and its family's) are [takenNames].
     */
    public fun validate(name: String, takenNames: Collection<String>): NameProblem? = when (NameFlaw.of(name, isFirstAllowed = { it in 'a'..'z' }, isAllowed = NameFlaw::isLetterOrDigitAToZ)) {
        NameFlaw.EMPTY -> NameProblem.NAME_EMPTY
        NameFlaw.LETTER_BEYOND_A_TO_Z -> NameProblem.NAME_LETTER_BEYOND_A_TO_Z
        NameFlaw.FIRST_CHARACTER -> NameProblem.CUSTOM_BLOCK_FIRST_CHARACTER
        NameFlaw.CHARACTER -> NameProblem.CUSTOM_BLOCK_CHARACTERS
        null -> when {
            name in KotlinIdentifiers.hardKeywords -> NameProblem.NAME_KEYWORD
            NameFlaw.isReservedOnWindows(name) -> NameProblem.NAME_RESERVED_ON_WINDOWS
            name in reservedNames || startsWithReservedPrefix(name) || actorWatchFunctions.matches(name) -> NameProblem.CUSTOM_BLOCK_RESERVED
            takenNames.any { it.equals(name, ignoreCase = true) } -> NameProblem.CUSTOM_BLOCK_TAKEN
            else -> null
        }
    }

    private fun startsWithReservedPrefix(name: String) =
        reservedPrefixes.any { prefix -> name.length > prefix.length && name.startsWith(prefix) && !name[prefix.length].isLowerCase() }

    public fun isValid(name: String): Boolean = validate(name, emptyList()) == null
}
