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
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCallers
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.customBlockCallersOf
import com.pandulapeter.kubrikoCreator.actors.customBlockDeclarersOf
import com.pandulapeter.kubrikoCreator.actors.customBlockOwnerOf
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.SimilarNames

/**
 * A custom Block as the commands changing it see it: the type that owns it ([customBlockOwnerOf]), the types declaring it
 * (which all take the same parameters), and the types whose calls may reach it.
 */
internal class CustomBlockTarget(
    val owner: String,
    val name: String,
    val declarers: List<String>,
    val callerTypes: List<String>,
    val callers: CustomBlockCallers,
)

/**
 * Why [typeName] has no custom Block called [name] of its own or inherited to change.
 */
internal fun CommandContext.validateCustomBlock(typeName: String, name: String): Rejection? = validateType(typeName) ?: run {
    val names = scopeOf(requireType(typeName)).customBlocks.map { it.name }
    if (name in names) null else SimilarNames.rejection(LookupProblem.CUSTOM_BLOCK_UNKNOWN, LookupProblem.CUSTOM_BLOCK_UNKNOWN_SIMILAR, name, names, typeName, name)
}

/**
 * The custom Block [name] that [typeName] has, which the command validated ([validateCustomBlock]).
 */
internal fun CommandContext.customBlockTarget(typeName: String, name: String): CustomBlockTarget {
    val types = requireBlockTypes.types.value
    val family = ActorTypeFamily(requireBlockTypes.actorTypes.value)
    val owner = customBlockOwnerOf(typeName, name, types, family)
    val isManagerType = types.firstOrNull { it.name == owner } is ManagerTypeDefinition
    return CustomBlockTarget(
        owner = owner,
        name = name,
        declarers = customBlockDeclarersOf(owner, name, types, family),
        callerTypes = if (isManagerType) types.map { it.name } else customBlockCallersOf(owner, types, family),
        callers = CustomBlockCallers(name, manager = owner.takeIf { isManagerType }),
    )
}

/**
 * The declaration of [target] its owner has, whose parameters every declaration of it has too.
 */
internal fun CommandContext.declarationOf(target: CustomBlockTarget): EventDefinition =
    target.declarers.firstNotNullOf { declarer -> requireType(declarer).customBlocks.firstOrNull { it.name == target.name } }

/**
 * Applies [change] to every type that declares or calls [target], as one step whose undo puts back each type it changed.
 */
internal suspend fun CommandContext.changeCustomBlock(target: CustomBlockTarget, change: (BlockTypeDefinition) -> BlockTypeDefinition): Applied {
    val changed = (target.declarers + target.callerTypes).distinct().mapNotNull { name -> requireType(name).let { before -> change(before).takeIf { it != before } } }
    return ReplaceTypes.apply(this, ReplaceTypes.Input(changed.ifEmpty { listOf(requireType(target.owner)) }))
}
