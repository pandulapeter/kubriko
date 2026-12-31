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
 * The names of custom Events, which share the generated package (and so the names) with the Actor types and Manager types.
 */
public object CustomEventNaming {

    /**
     * The name a new custom Event gets when it isn't taken yet.
     */
    public const val DEFAULT_NAME: String = "SomethingHappened"

    /**
     * What begins the names of the collision Events' functions (`onCollisionWithBrick`): a custom Event's receiving function
     * is `on<Name>Received`, which one starting with it could be too.
     */
    private const val RESERVED_PREFIX = "CollisionWith"

    /**
     * [base], or the first of base2, base3, … that isn't among [takenNames].
     */
    public fun freeName(base: String, takenNames: Collection<String>): String = generateSequence(1) { it + 1 }
        .map { if (it == 1) base else "$base$it" }
        .first { validate(it, takenNames) == null }

    /**
     * Why [name] can't be a custom Event's name in a project whose types and other custom Events have [takenNames]. Names
     * differing only in case are taken too, as types' are.
     */
    public fun validate(name: String, takenNames: Collection<String>): NameProblem? = BlockTypeNaming.validate(name, emptyList())
        ?: when {
            name.startsWith(RESERVED_PREFIX) -> NameProblem.CUSTOM_EVENT_RESERVED
            takenNames.any { it.equals(name, ignoreCase = true) } -> NameProblem.CUSTOM_EVENT_TAKEN
            else -> null
        }

    public fun isValid(name: String): Boolean = validate(name, emptyList()) == null

    /**
     * The function a type receiving the custom Event [name] runs its Events for it in. It ends with what no other generated
     * function ends with, and no custom Event's name starts with [RESERVED_PREFIX], so it never clashes with one.
     */
    public fun handlerOf(name: String): String = "on${name}Received"

    /**
     * The function of `GeneratedScenes` sending the custom Event [name] at once.
     */
    public fun senderOf(name: String): String = "send$name"

    /**
     * The function of `GeneratedScenes` sending the custom Event [name] once the Actors being added have started.
     */
    public fun queuerOf(name: String): String = "queue$name"

    /**
     * Every name the generated code gives the custom Event [name], which Kotlin naming it calls.
     */
    public fun generatedNamesOf(name: String): List<String> = listOf(handlerOf(name), senderOf(name), queuerOf(name))
}
