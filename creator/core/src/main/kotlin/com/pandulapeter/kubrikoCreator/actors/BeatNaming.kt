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
 * The names of the beats of the project's storylines ([Storylines]), which look like a type's, but share them with nothing.
 */
public object BeatNaming {

    /**
     * The name a new beat gets when it isn't taken yet.
     */
    public const val DEFAULT_NAME: String = "Beat"

    /**
     * [base], or the first of base2, base3, … that isn't among [takenNames].
     */
    public fun freeName(base: String, takenNames: Collection<String>): String = generateSequence(1) { it + 1 }
        .map { if (it == 1) base else "$base$it" }
        .first { validate(it, takenNames) == null }

    /**
     * Why [name] can't be a beat's name beside [takenNames], those of every storyline.
     */
    public fun validate(name: String, takenNames: Collection<String>): NameProblem? = BlockTypeNaming.validate(name, emptyList())
        ?: NameProblem.BEAT_TAKEN.takeIf { takenNames.any { it.equals(name, ignoreCase = true) } }

    public fun isValid(name: String): Boolean = validate(name, emptyList()) == null
}
