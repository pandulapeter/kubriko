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
 * Whether an Actor is of a class a hand-written function takes.
 */
internal enum class ActorFit {
    ALWAYS,

    /**
     * Only the running game knows, so the call checks it.
     */
    SOMETIMES,
    NEVER,
}

/**
 * Whether [actor] is a [kotlinType] in the Blocks [this] scope is about: one of the Traits every generated Actor has, or a
 * generated class.
 */
internal fun BlockScope.fitOf(actor: ActorValue, kotlinType: String): ActorFit {
    val actorType = when (actor) {
        ActorValue.THIS -> if (kind == BlockTypeKind.ACTOR) typeName else return ActorFit.NEVER
        ActorValue.OTHER -> (otherActor ?: return ActorFit.NEVER).actorType
    }
    val ancestors = actorType?.let { family?.ancestorsOf(it) }.orEmpty()
    return when {
        kotlinType == KotlinWord.ACTOR_CLASS || (actorType != null && kotlinType in KotlinWord.actorTraits) -> ActorFit.ALWAYS
        kotlinType in KotlinWord.actorTraits -> ActorFit.SOMETIMES
        actorType != null && (kotlinType == classOf(actorType) || ancestors.any { kotlinType == classOf(it) }) -> ActorFit.ALWAYS
        else -> {
            val named = family?.let { KotlinWord.actorTypeOfClass(kotlinType, it) }
            if (named != null && (actorType == null || named == actorType || family.ancestorsOf(named).contains(actorType))) ActorFit.SOMETIMES else ActorFit.NEVER
        }
    }
}

/**
 * The Actors a call in the Blocks [this] scope is about can give the parameter called [parameter] of [word], the one it
 * gives unless told otherwise first.
 */
public fun BlockScope.actorsFor(word: KotlinWord, parameter: String): List<ActorValue> {
    val kotlinType = word.parameters.firstOrNull { it.definition.name == parameter }?.kotlinType ?: return emptyList()
    return listOf(ActorValue.OTHER, ActorValue.THIS).filter { fitOf(it, kotlinType) != ActorFit.NEVER }
}

/**
 * The first parameter of [word] that needs an Actor none of those here can be, or null if it can be called here.
 */
public fun BlockScope.parameterWithoutActor(word: KotlinWord): String? =
    word.parameters.firstOrNull { it.definition is PropertyDefinition.Actor && !it.hasDefault && actorsFor(word, it.definition.name).isEmpty() }?.definition?.name
