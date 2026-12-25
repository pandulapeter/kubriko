/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CallsCustomBlock
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.signaturesOf
import com.pandulapeter.kubrikoCreator.actors.waitProblem
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks

/**
 * What a call in the palette names in place of a Manager type to say that it is of one of the user's own Blocks, which adding
 * it copies into the project. No Manager type has it, since their names start with a capital letter.
 */
private const val MY_BLOCKS_OWNER = "my"

/**
 * Whether [this] is of one of the user's own Blocks, rather than of a custom Block of the project.
 */
internal val CallsCustomBlock.isOfMyBlock: Boolean get() = manager == MY_BLOCKS_OWNER

internal val CallableCustomBlock.isMyBlock: Boolean get() = manager == MY_BLOCKS_OWNER

/**
 * Those of [this] library that [event] of the type [scope] is about can call: only Actor types and the shared custom Blocks call
 * those, one that takes time needs something to wait for it, and a copy of one doesn't call itself.
 */
internal fun MyBlocks.callableFrom(event: EventDefinition, scope: BlockScope): List<CallableCustomBlock> {
    val offered = offeredTo(event, scope)
    return if (scope.forEvent(event).waitProblem == null) offered else offered.filter { it.signature.name !in takingTime }
}

/**
 * Those of [this] library that [event] would call if it could wait for the time they take.
 */
internal fun MyBlocks.waitedForBy(event: EventDefinition, scope: BlockScope): List<CallableCustomBlock> =
    if (scope.forEvent(event).waitProblem == null) emptyList() else offeredTo(event, scope).filter { it.signature.name in takingTime }

private fun MyBlocks.offeredTo(event: EventDefinition, scope: BlockScope): List<CallableCustomBlock> = if (blocks.isEmpty() || scope.kind != BlockTypeKind.ACTOR) {
    emptyList()
} else {
    signaturesOf(ProjectCustomBlocks.standIn(blocks.map { it.definition })).filter { it.name != event.origin?.name }.map { CallableCustomBlock(it, MY_BLOCKS_OWNER) }
}

/**
 * Whether [block] is of one of [this] library that takes time.
 */
internal fun MyBlocks.takesTime(block: BlockDefinition): Boolean = block is BlockDefinition.CallBlock && block.isOfMyBlock && block.block in takingTime
