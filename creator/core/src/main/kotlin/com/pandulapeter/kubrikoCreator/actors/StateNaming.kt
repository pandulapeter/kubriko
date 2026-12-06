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

public object StateNaming {

    /**
     * The name a new state gets when it isn't taken yet.
     */
    public const val DEFAULT_NAME: String = "idle"

    /**
     * [base], or the first of base2, base3, … that isn't among [takenNames].
     */
    public fun freeName(base: String, takenNames: Collection<String>): String = generateSequence(1) { it + 1 }
        .map { if (it == 1) base else "$base$it" }
        .first { validate(it, takenNames) == null }

    public fun isValid(name: String): Boolean = validate(name, emptyList()) == null

    /**
     * Why [name] can't be the name of a state of an Actor type whose family's states are [takenNames], or null if it can.
     */
    public fun validate(name: String, takenNames: Collection<String>): NameProblem? = when (NameFlaw.of(name, isFirstAllowed = { it in 'a'..'z' }, isAllowed = NameFlaw::isLetterOrDigitAToZ)) {
        NameFlaw.EMPTY -> NameProblem.NAME_EMPTY
        NameFlaw.LETTER_BEYOND_A_TO_Z -> NameProblem.NAME_LETTER_BEYOND_A_TO_Z
        NameFlaw.FIRST_CHARACTER -> NameProblem.STATE_FIRST_CHARACTER
        NameFlaw.CHARACTER -> NameProblem.STATE_CHARACTERS
        null -> when {
            name in KotlinIdentifiers.hardKeywords -> NameProblem.NAME_KEYWORD
            takenNames.any { it.equals(name, ignoreCase = true) } -> NameProblem.STATE_TAKEN
            else -> null
        }
    }

    /**
     * Why [name] can't be what a state calls the Actor it carries ([CarriedActor.name]), or null if it can.
     */
    public fun validateCarriedName(name: String): NameProblem? = when (NameFlaw.of(name, isFirstAllowed = { it in 'a'..'z' }, isAllowed = NameFlaw::isLetterOrDigitAToZ)) {
        NameFlaw.EMPTY -> NameProblem.NAME_EMPTY
        NameFlaw.LETTER_BEYOND_A_TO_Z -> NameProblem.NAME_LETTER_BEYOND_A_TO_Z
        NameFlaw.FIRST_CHARACTER -> NameProblem.CARRIED_ACTOR_FIRST_CHARACTER
        NameFlaw.CHARACTER -> NameProblem.CARRIED_ACTOR_CHARACTERS
        null -> null
    }

    /**
     * The constant the generated code names [state] by: `STATE_` and the name in capitals, a word per capital letter, which
     * no Property's name can be, since those start lowercase.
     */
    public fun constantOf(state: String): String = "STATE_" + state.replace(capital, "_$0").uppercase()

    /**
     * The name of the function its started Event runs in, which Kotlin Blocks may call.
     */
    internal fun startedHookOf(state: String) = "on" + state.replaceFirstChar { it.uppercase() } + "Started"

    internal fun endedHookOf(state: String) = "on" + state.replaceFirstChar { it.uppercase() } + "Ended"

    /**
     * The name of the function the routine of [state] runs in.
     */
    internal fun routineOf(state: String) = "routineWhile" + state.replaceFirstChar { it.uppercase() }

    /**
     * What the function of an Event limited to [state] adds to the name of the function it would run in otherwise.
     */
    internal fun whileSuffixOf(state: String) = "While" + state.replaceFirstChar { it.uppercase() }

    /**
     * The names the generated code gives the members of [state] (its constant, its Events' functions, and its routine's), which Kotlin
     * Blocks may use.
     */
    public fun generatedNamesOf(state: String): List<String> = listOf(constantOf(state), startedHookOf(state), endedHookOf(state), routineOf(state))

    /**
     * Whether [name] is the generated function of an Event limited to [state] (`onEveryFrameWhileFleeing`), which Kotlin
     * calling it has to follow when the state is renamed.
     */
    public fun isLimitedFunctionOf(name: String, state: String): Boolean {
        val suffix = whileSuffixOf(state)
        return name.endsWith(suffix) && name.length > suffix.length + 2 && (name.startsWith("on") || name.startsWith("whileKeyHeld"))
    }

    /**
     * [name], the function of an Event limited to [oldName] ([isLimitedFunctionOf]), as it is for [newName].
     */
    public fun limitedFunctionRenamed(name: String, oldName: String, newName: String): String = name.removeSuffix(whileSuffixOf(oldName)) + whileSuffixOf(newName)

    /**
     * The field the generated class keeps the state its Actor is in, as one of the [constantOf] constants.
     */
    public const val CURRENT_STATE_FIELD: String = "currentState"

    /**
     * The function the generated class switches state with, which Kotlin Blocks may call with a [constantOf] constant.
     */
    public const val SWITCH_FUNCTION: String = "switchState"

    private val capital = Regex("[A-Z]")
}
