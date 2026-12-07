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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.callUnableToWaitFor
import com.pandulapeter.kubrikoCreator.actors.isInCustomBlockTakingTime
import com.pandulapeter.kubrikoCreator.actors.takesTime
import com.pandulapeter.kubrikoCreator.actors.waitProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.context.EventNotation

/**
 * Why [block] can't be in [event], where its [scope] is its own, for what taking time decides: a Block that takes time
 * where nothing can wait for it, a call of another type's custom Block that does, or a Block making the custom Block it is
 * in take time while one of its calls can't wait, or while it has what a custom Block that takes time can't (local values,
 * or a Run the parent's Event Block, which can't be in one either).
 */
internal fun validateTakingTime(block: BlockDefinition, event: EventDefinition, scope: BlockScope): Rejection? {
    val name = event.name.orEmpty()
    if (block == BlockDefinition.RunParentEvent && scope.isInCustomBlockTakingTime) return Rejection(PlacementProblem.BLOCK_IN_CUSTOM_BLOCK_TAKING_TIME, name)
    if (!block.takesTime(scope)) return null
    if (block is BlockDefinition.CallBlock && !scope.isOwn(block.manager)) return Rejection(PlacementProblem.CUSTOM_BLOCK_TAKES_TIME_ELSEWHERE)
    scope.waitProblem?.let { return Rejection(it) }
    if (!event.type.isCustomBlock || scope.isInCustomBlockTakingTime) return null
    if (event.locals.isNotEmpty() || BlockDefinition.RunParentEvent in event.blocks) return Rejection(PlacementProblem.BLOCK_IN_CUSTOM_BLOCK_TAKING_TIME, name)
    return scope.callUnableToWaitFor(name)?.let { (caller, callingEvent) -> Rejection(PlacementProblem.CUSTOM_BLOCK_CALLED_WHERE_NOTHING_WAITS, name, caller, EventNotation.of(callingEvent)) }
}
