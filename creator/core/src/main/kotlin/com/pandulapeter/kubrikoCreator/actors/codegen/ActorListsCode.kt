/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.GeneratedNames

/**
 * The Manager keeping the Actors of each class the Blocks look for, per Kubriko instance (`codegen/GeneratedActorLists.kt`
 * among the resources, which Creator's own tests compile and run). Its text names nothing of the project's, so it never
 * changes with the types: a type converted to code keeps finding Actors through it, and one changed by hand needs only its
 * one function.
 */
internal object ActorListsCode {
    const val NAME = GeneratedNames.ACTOR_LISTS

    /**
     * The field an Actor or Manager type finds it in.
     */
    const val FIELD = "_actorLists"

    /**
     * The Actors of the Scene that are a [actorClass], for the Blocks finding Actors of a type.
     */
    fun of(actorClass: String) = "$FIELD.of<$actorClass>(\"$actorClass\")"

    /**
     * The instance a Kubriko instance ([kubriko], a Kotlin expression) has, or one of the caller's own in a game whose
     * Managers were wired by hand without it.
     */
    fun lookup(kubriko: String) = "$NAME.of($kubriko)"

    /**
     * The Manager's file, in the generated package of [packageName].
     */
    fun generate(packageName: String): String {
        val source = checkNotNull(ActorListsCode::class.java.getResource("/codegen/$NAME.kt")) { "$NAME.kt isn't among the resources." }.readText()
        val body = source.replace("\r\n", "\n").substringAfter("\npackage ").substringAfter('\n')
        return GeneratedFile.withHeader("", "package $packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}\n$body")
    }
}
