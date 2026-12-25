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
 * The names of the project's conversations, which Blocks start them by and the generated code names their functions after: they
 * look like a type's, but share them with nothing.
 */
public object ConversationNaming {

    /**
     * The name a new conversation gets when it isn't taken yet.
     */
    public const val DEFAULT_NAME: String = "Conversation"

    /**
     * [base], or the first of base2, base3, … that isn't among [takenNames].
     */
    public fun freeName(base: String, takenNames: Collection<String>): String = generateSequence(1) { it + 1 }
        .map { if (it == 1) base else "$base$it" }
        .first { validate(it, takenNames) == null }

    /**
     * Why [name] can't be a conversation's name beside [takenNames]. Names differing only in case are taken too, since each
     * names a file.
     */
    public fun validate(name: String, takenNames: Collection<String>): NameProblem? = BlockTypeNaming.validate(name, emptyList())
        ?: NameProblem.CONVERSATION_TAKEN.takeIf { takenNames.any { it.equals(name, ignoreCase = true) } }

    public fun isValid(name: String): Boolean = validate(name, emptyList()) == null
}
