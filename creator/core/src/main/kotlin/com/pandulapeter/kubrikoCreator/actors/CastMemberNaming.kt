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
 * The names of the members of the cast, which Blocks give where they give a type's, so they share them with the types.
 */
public object CastMemberNaming {

    /**
     * The name a new member gets when it isn't taken yet.
     */
    public const val DEFAULT_NAME: String = "Hero"

    /**
     * [base], or the first of base2, base3, … that isn't among [takenNames].
     */
    public fun freeName(base: String, takenNames: Collection<String>): String = generateSequence(1) { it + 1 }
        .map { if (it == 1) base else "$base$it" }
        .first { validate(it, takenNames) == null }

    /**
     * What a note reads as before its text, which what a member of that name says would read as too.
     */
    private const val NOTE = "Note"

    /**
     * Why [name] can't be a member's name in a project whose types, custom Events, and other members have [takenNames]. Names
     * differing only in case are taken too, as types' are.
     */
    public fun validate(name: String, takenNames: Collection<String>): NameProblem? = BlockTypeNaming.validate(name, emptyList())
        ?: NameProblem.CAST_MEMBER_READS_AS_NOTE.takeIf { name.equals(NOTE, ignoreCase = true) }
        ?: NameProblem.CAST_MEMBER_TAKEN.takeIf { takenNames.any { it.equals(name, ignoreCase = true) } }

    public fun isValid(name: String): Boolean = validate(name, emptyList()) == null
}
