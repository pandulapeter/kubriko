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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why the types [family], the one to have the parent first, can't extend the hand-written class [parent]: there is none types of
 * their kind can extend, or it has a member called like something of theirs.
 */
internal fun CommandContext.validateKotlinParent(parent: String, family: List<BlockTypeDefinition>): Rejection? {
    val kind = family.first().kind
    val known = kotlinParentNamed(parent, kind) ?: return Rejection(if (kind == BlockTypeKind.ACTOR) CommandProblem.KOTLIN_PARENT_MISSING else CommandProblem.KOTLIN_MANAGER_PARENT_MISSING, parent)
    val sharedNames = if (kind == BlockTypeKind.ACTOR) sharedCustomBlockNames() else emptyList()
    val clash = known.clashWith(family) ?: sharedNames.firstOrNull { it in known.allNames }
    return clash?.let { Rejection(CommandProblem.KOTLIN_PARENT_CLASH, parent, it) }
}

/**
 * Why [definition] isn't complete: it lacks a Property the hand-written class that is its parent needs.
 */
internal fun CommandContext.validateKotlinProperties(definition: BlockTypeDefinition): Rejection? = kotlinParentNamed(definition.parent, definition.kind)?.let { parent ->
    parent.propertiesMissingFrom(definition).firstOrNull()?.let { Rejection(CommandProblem.KOTLIN_PARENT_NEEDS, parent.qualifiedName, it.name) }
}

/**
 * Why the type [typeName] can't lose its Property [property]: the hand-written class that is its parent needs it.
 */
internal fun CommandContext.validateNotNeeded(typeName: String, property: String): Rejection? = requireType(typeName).let { kotlinParentNamed(it.parent, it.kind) }
    ?.takeIf { parent -> parent.properties.any { it.name == property } }?.let { Rejection(CommandProblem.KOTLIN_PARENT_NEEDS, it.qualifiedName, property) }

/**
 * The hand-written class the type [typeName], or the family of an Actor type, extends, if any.
 */
internal fun CommandContext.kotlinParentOf(typeName: String): KotlinParent? =
    requireType(typeName).let { type -> kotlinParentNamed(KotlinParent.nameFor(type, ActorTypeFamily(requireBlockTypes.actorTypes.value)), type.kind) }

/**
 * The hand-written class called [name] that types of [kind] can extend, if any.
 */
internal fun CommandContext.kotlinParentNamed(name: String?, kind: BlockTypeKind): KotlinParent? =
    requireBlockTypes.kotlinParents.value.firstOrNull { it.qualifiedName == name && it.kind == kind }

/**
 * Why the type [typeName] can't have [property]: the hand-written class it extends leaves no room for it.
 */
internal fun CommandContext.validateAgainstKotlinParent(typeName: String, property: PropertyDefinition): Rejection? = kotlinParentOf(typeName)?.let { parent ->
    val type = requireType(typeName).withEvents(emptyList()).withProperties(listOf(property))
    parent.clashWith(listOf(type))?.let { Rejection(CommandProblem.KOTLIN_PARENT_CLASH, parent.qualifiedName, it) }
}
