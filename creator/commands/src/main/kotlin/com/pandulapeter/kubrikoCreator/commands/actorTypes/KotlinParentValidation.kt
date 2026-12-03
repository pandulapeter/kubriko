/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why the Actor types [family], the one to have the parent first, can't extend the hand-written class [parent]: there is none
 * Actor types can extend, or it has a member called like something of theirs.
 */
internal fun CommandContext.validateKotlinParent(parent: String, family: List<ActorTypeDefinition>): Rejection? {
    val known = requireBlockTypes.kotlinParents.value.firstOrNull { it.qualifiedName == parent } ?: return Rejection(CommandProblem.KOTLIN_PARENT_MISSING, parent)
    val clash = known.clashWith(family) ?: sharedCustomBlockNames().firstOrNull { it in known.allNames }
    return clash?.let { Rejection(CommandProblem.KOTLIN_PARENT_CLASH, parent, it) }
}

/**
 * Why [definition] isn't complete: it lacks a Property the hand-written class that is its parent needs.
 */
internal fun CommandContext.validateKotlinProperties(definition: ActorTypeDefinition): Rejection? =
    requireBlockTypes.kotlinParents.value.firstOrNull { it.qualifiedName == definition.parent }?.let { parent ->
        parent.propertiesMissingFrom(definition).firstOrNull()?.let { Rejection(CommandProblem.KOTLIN_PARENT_NEEDS, parent.qualifiedName, it.name) }
    }

/**
 * Why the type [typeName] can't lose its Property [property]: the hand-written class that is its parent needs it.
 */
internal fun CommandContext.validateNotNeeded(typeName: String, property: String): Rejection? =
    requireBlockTypes.kotlinParents.value.firstOrNull { it.qualifiedName == requireBlockTypes.actorType(typeName)?.parent }
        ?.takeIf { parent -> parent.properties.any { it.name == property } }?.let { Rejection(CommandProblem.KOTLIN_PARENT_NEEDS, it.qualifiedName, property) }

/**
 * The hand-written class the family of the Actor type [actorType] extends, if any.
 */
internal fun CommandContext.kotlinParentOf(actorType: String): KotlinParent? {
    val root = ActorTypeFamily(requireBlockTypes.actorTypes.value).rootOf(actorType)
    val parent = requireBlockTypes.actorType(root)?.parent
    return requireBlockTypes.kotlinParents.value.firstOrNull { it.qualifiedName == parent }
}

/**
 * Why the Actor type [actorType] can't have [property]: the hand-written class its family extends leaves no room for it.
 */
internal fun CommandContext.validateAgainstKotlinParent(actorType: String, property: PropertyDefinition): Rejection? = kotlinParentOf(actorType)?.let { parent ->
    parent.clashWith(listOf(ActorTypeDefinition(actorType, properties = listOf(property))))?.let { Rejection(CommandProblem.KOTLIN_PARENT_CLASH, parent.qualifiedName, it) }
}
