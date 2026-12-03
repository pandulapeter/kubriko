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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD

/**
 * How the Events for the functions of a hand-written parent run: the generated class overrides the parent's function, which
 * still does what it does first, and hands what it was given to the function its Events run in.
 */
internal object KotlinEventCode {
    /**
     * Whether the Actor is in the game, which its Events are only for: not while it is being added, on Kubriko's own thread.
     */
    const val IN_GAME_FIELD = "_isInGame"
    const val IN_GAME_DECLARATION = "\n    @kotlin.concurrent.Volatile\n    private var $IN_GAME_FIELD = false"

    /**
     * The function the Events for [event] run in, whose underscore no custom Block's name has.
     */
    fun functionOf(event: KotlinWord, scope: BlockScope) = CustomEventCode.functionOf(
        event = event.asCustomEvent,
        name = handlerName(event.functionName),
        otherClass = event.otherActorIn(scope.family)?.actorType?.let(scope::classOf) ?: CustomEventCode.ACTOR,
    )

    fun handlerName(function: String) = "_$function"

    /**
     * Overrides the parent's function for [event], whose Blocks only run while the Actor is in the game, or the Manager started.
     */
    fun StringBuilder.appendOverride(event: KotlinWord, kind: BlockTypeKind, imports: MutableSet<String>) {
        imports += importsOf(event)
        val names = event.parameters.map { it.definition.name }
        val arguments = listOfNotNull(event.actorParameter?.definition?.name) +
            event.parameters.filterNot { it.definition is PropertyDefinition.Actor }.map { valueOf(it) }
        appendLine()
        appendLine("    override fun ${event.functionName}(${event.parameters.joinToString { "${it.definition.name}: ${typeOf(it)}" }}) {")
        appendLine("        super<${KotlinParentCode.NAME}>.${event.functionName}(${names.joinToString()})")
        appendLine(
            when (kind) {
                BlockTypeKind.ACTOR -> "        if (!this.$IN_GAME_FIELD || this.$SCENES_FIELD.isInSceneEditor || this.$REMOVED_FIELD) return"
                BlockTypeKind.MANAGER -> "        if (!this.isInitialized.value) return"
            },
        )
        appendLine("        this.${handlerName(event.functionName)}(${arguments.joinToString()})")
        appendLine("    }")
    }

    private fun importsOf(event: KotlinWord) = CustomEventCode.importsOf(event.parameters.map { it.definition }) + event.parameters.mapNotNull { parameter ->
        when (parameter.kotlinType) {
            "SceneUnit" -> "com.pandulapeter.kubriko.types.SceneUnit"
            CustomEventCode.ACTOR -> CustomEventCode.ACTOR_IMPORT
            else -> null
        }
    }

    private fun typeOf(parameter: KotlinWord.Parameter) =
        if (parameter.kotlinType != CustomEventCode.ACTOR && parameter.kotlinType in KotlinWord.actorTraits) "com.pandulapeter.kubriko.actor.traits.${parameter.kotlinType}" else parameter.kotlinType

    /**
     * What the function was given for [parameter], as Blocks read it.
     */
    private fun valueOf(parameter: KotlinWord.Parameter) = parameter.definition.name + when {
        parameter.choices.isNotEmpty() -> ".name"
        parameter.kotlinType == "Int" -> ".toFloat()"
        parameter.kotlinType == "SceneUnit" -> ".raw"
        else -> ""
    }
}
