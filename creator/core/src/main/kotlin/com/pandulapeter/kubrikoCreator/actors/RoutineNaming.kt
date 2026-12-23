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
 * The names of a type's routines ([EventType.ROUTINE], [EventDefinition.routine]), which Start and Stop routine Blocks name:
 * a routine exists while its Event does, and is known by its name across the family, as a Timer is.
 */
public object RoutineNaming {

    /**
     * The name a new routine gets when none is in use yet.
     */
    public const val DEFAULT_NAME: String = "routine"

    public fun isValid(name: String): Boolean = validate(name) == null

    /**
     * Why [name] can't be a routine's name, or null if it can.
     */
    public fun validate(name: String): NameProblem? = when (NameFlaw.of(name, isFirstAllowed = { it in 'a'..'z' }, isAllowed = NameFlaw::isLetterOrDigitAToZ)) {
        NameFlaw.EMPTY -> NameProblem.NAME_EMPTY
        NameFlaw.LETTER_BEYOND_A_TO_Z -> NameProblem.NAME_LETTER_BEYOND_A_TO_Z
        NameFlaw.FIRST_CHARACTER -> NameProblem.ROUTINE_FIRST_CHARACTER
        NameFlaw.CHARACTER -> NameProblem.ROUTINE_CHARACTERS
        null -> null
    }

    /**
     * [base], or the first of it with a number after it that none of [taken] is.
     */
    public fun freeName(taken: Collection<String>, base: String = DEFAULT_NAME): String =
        generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base$it" }.first { it !in taken }

    private fun capitalized(routine: String) = routine.replaceFirstChar { it.uppercase() }

    /**
     * The function the routine [routine] runs in, which no state's routine (`routineWhile…`) can be named.
     */
    internal fun functionOf(routine: String) = "run${capitalized(routine)}Routine"

    internal const val STEP_SUFFIX = "Step"
    internal const val RUN_SUFFIX = "Run"

    /**
     * Where [routine] has got to, -1 while it doesn't run: its function's name after an underscore, as the other fields
     * only it uses start, and [STEP_SUFFIX].
     */
    internal fun stepFieldOf(routine: String) = "_${functionOf(routine)}$STEP_SUFFIX"

    /**
     * How many times [routine] was started or stopped, so a run that was returns at its next step.
     */
    internal fun runFieldOf(routine: String) = "_${functionOf(routine)}$RUN_SUFFIX"

    /**
     * The names the generated code gives the members of [routine] (its function and fields), which Kotlin Blocks may use.
     */
    public fun generatedNamesOf(routine: String): List<String> = listOf(functionOf(routine), stepFieldOf(routine), runFieldOf(routine))
}
