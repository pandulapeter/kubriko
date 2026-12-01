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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCallers
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.call
import com.pandulapeter.kubrikoCreator.actors.customBlockCallersOf
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.actors.customBlockDeclarersOf
import com.pandulapeter.kubrikoCreator.actors.customBlockOwnerOf
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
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

/**
 * Why [target] can't change what it works out to [result]: a Result Block of what it works out now would be left in it,
 * or a value or a condition still reads it.
 */
internal fun CommandContext.validateResultChange(target: CustomBlockTarget, result: CustomBlockResult?): Rejection? {
    val current = declarationOf(target).result
    if (current == result) return null
    target.declarers.firstOrNull { declarer -> requireType(declarer).customBlocks.any { it.name == target.name && it.blocks.any { block -> block.givesResult(current) } } }
        ?.let { return Rejection(CommandProblem.RESULT_BLOCKS_LEFT, it, checkNotNull(current).kind.serialName) }
    return target.callerTypes.firstOrNull { caller ->
        requireType(caller).events.any { event -> event.blocks.any { block -> block.customBlockCalls.any { it.readsResult != null && target.callers.isCalledBy(caller, it.call) } } }
    }?.let { Rejection(CommandProblem.RESULT_STILL_READ, it, target.name) }
}

private fun BlockDefinition.givesResult(result: CustomBlockResult?) = when (this) {
    is BlockDefinition.ResultNumber -> result == CustomBlockResult.NUMBER
    is BlockDefinition.ResultText -> result == CustomBlockResult.TEXT
    is BlockDefinition.ResultToggle -> result == CustomBlockResult.TOGGLE
    else -> false
}
