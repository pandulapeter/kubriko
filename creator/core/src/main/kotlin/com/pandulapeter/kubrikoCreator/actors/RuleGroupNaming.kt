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
 * The names of the groups of rules a Decide the state Event holds ([EventDefinition.group]), which let a child put its rules
 * before, after, or in place of its parent's of a group. Several Events may share one, so no name is ever taken.
 */
public object RuleGroupNaming {

    public fun isValid(name: String): Boolean = validate(name) == null

    /**
     * Why [name] can't name a group of rules, or null if it can.
     */
    public fun validate(name: String): NameProblem? = when (NameFlaw.of(name, isFirstAllowed = { it in 'a'..'z' }, isAllowed = NameFlaw::isLetterOrDigitAToZ)) {
        NameFlaw.EMPTY -> NameProblem.NAME_EMPTY
        NameFlaw.LETTER_BEYOND_A_TO_Z -> NameProblem.NAME_LETTER_BEYOND_A_TO_Z
        NameFlaw.FIRST_CHARACTER -> NameProblem.RULE_GROUP_FIRST_CHARACTER
        NameFlaw.CHARACTER -> NameProblem.RULE_GROUP_CHARACTERS
        null -> null
    }

    /**
     * What the function of the rules of [group] adds to the name of the one of the group without a name.
     */
    internal fun suffixOf(group: String?): String = group?.replaceFirstChar { it.uppercase() }.orEmpty()
}
