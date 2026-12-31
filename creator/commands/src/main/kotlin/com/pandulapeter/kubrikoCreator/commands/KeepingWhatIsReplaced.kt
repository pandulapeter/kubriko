/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.NameTransform
import com.pandulapeter.kubrikoCreator.actors.StandIn
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.actors.withNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation

/**
 * Runs [change], which changes types there before and after it, and is undone by putting each back as it was: an inverse
 * worked out by hand can lose what its command didn't think of. That gives a function renamed since its old name back in the
 * type's Blocks too, which follow it again ([FollowKotlinWords][com.pandulapeter.kubrikoCreator.commands.actorTypes.FollowKotlinWords]).
 * Only a command that puts one value in place of another is its own inverse instead.
 */
internal suspend fun CommandContext.keepingTypes(change: suspend () -> Unit): Applied {
    // The stand-ins are there before the first of what they hold is.
    val before = requireBlockTypes.types.value + StandIn.entries.map { requireType(it.typeName) }
    val definitions = model.definitionsBesideTypes
    change()
    val replaced = before.filter { type -> requireType(type.name).let { it !== type && it != type } }
    val restoring = replacing(replaced, definitions - model.definitionsBesideTypes)
    return when (restoring.size) {
        0 -> Applied(inverse = null, isUnchanged = true)
        1 -> Applied(inverse = restoring.single())
        else -> Applied(inverse = Invocation(CompositeCommand, CompositeCommand.Input(restoring)))
    }
}

/**
 * Runs [change], which adds what each Scene it changes held before to the map it is given, and whose undo then also puts
 * those Scenes back byte for byte: one written by hand isn't laid out as Kubriko Creator would, and may hold what the change
 * dropped. They go first, which leaves the rest of the undo nothing to change in them.
 */
internal suspend fun keepingScenes(change: suspend (replaced: MutableMap<String, String>) -> Applied): Applied {
    val replaced = LinkedHashMap<String, String>()
    val applied = change(replaced)
    if (applied.failure != null || replaced.isEmpty()) return applied
    val restoring = Invocation(ReplaceScenes, ReplaceScenes.Input(replaced))
    return applied.copy(
        inverse = applied.inverse?.let { Invocation(CompositeCommand, CompositeCommand.Input(listOf(restoring, it.copy(isRestoring = true)), mainIndex = 1)) } ?: restoring,
        isUnchanged = false,
    )
}

/**
 * Makes the types and the project-wide definitions name what [renaming] says.
 *
 * @return What puts back those it changed as they were.
 */
@EditorMutation
internal fun CommandContext.followInTypes(renaming: NameTransform): List<Invocation<*>> {
    val blockTypes = blockTypes ?: return emptyList()
    val previous = model.typesWithStandIns.filter { definition ->
        val renamed = definition.withNames(renaming)
        (renamed != definition).also { hasChanged -> if (hasChanged) blockTypes.put(renamed) }
    }
    val definitions = model.definitionsBesideTypes
    val renamed = definitions.withNames(renaming)
    blockTypes.putDefinitions(renamed - definitions)
    return replacing(previous, definitions - renamed)
}

/**
 * Puts [definitions] in place of those of their names, whatever their kinds.
 */
@EditorMutation
internal fun BlockTypes.putDefinitions(definitions: DefinitionSets) {
    fun <T : Any> put(kind: DefinitionKind<T>) = definitions[kind].takeIf { it.isNotEmpty() }?.let { replaceDefinitions(kind, put = it) }
    DefinitionKinds.all.forEach { put(it) }
}

/**
 * What puts [types] and [definitions] back as they are given.
 */
internal fun replacing(types: List<BlockTypeDefinition>, definitions: DefinitionSets): List<Invocation<*>> = listOfNotNull(
    types.takeIf { it.isNotEmpty() }?.let { Invocation(ReplaceTypes, ReplaceTypes.Input(it)) },
    definitions.takeIf { it != DefinitionSets.EMPTY }?.let { Invocation(ReplaceDefinitions, ReplaceDefinitions.Input(put = it)) },
)

/**
 * [this], which moves something back, with [restoring] after it, which puts back what followed the move.
 */
internal fun Invocation<*>.thenRestoring(restoring: List<Invocation<*>>): Invocation<*> =
    if (restoring.isEmpty()) this else Invocation(CompositeCommand, CompositeCommand.Input(listOf(this) + restoring))
