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

import com.pandulapeter.kubrikoCreator.actors.ActorNames
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames

/**
 * The interface with an Actor's name ([ActorNames]), which every generated class whose Actors can be in a Scene implements. A
 * class changed by hand before it existed doesn't, so its Actors have no name, and everything still compiles.
 */
internal object NamedActorCode {
    const val INTERFACE = GeneratedNames.NAMED_ACTOR

    fun generate(packageName: String) = GeneratedFile.withHeader(
        "",
        """
        |package $packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}
        |
        |/**
        | * An Actor that Scenes can name, for Blocks to find it by.
        | */
        |interface $INTERFACE {
        |
        |    /**
        |     * The Actor's name, or empty if it has none.
        |     */
        |    val ${ActorNames.PROPERTY}: String
        |}
        |
        """.trimMargin(),
    )

    /**
     * The name of an Actor of a final class, as its state has it.
     */
    fun StringBuilder.appendName() {
        appendLine()
        appendLine("    @set:Exposed(name = \"${ActorNames.PROPERTY}\")")
        appendLine("    override var ${ActorNames.PROPERTY}: String = state.${ActorNames.PROPERTY}")
    }
}
