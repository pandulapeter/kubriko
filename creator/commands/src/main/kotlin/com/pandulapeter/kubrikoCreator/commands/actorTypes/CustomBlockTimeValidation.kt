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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.callUnableToWaitFor
import com.pandulapeter.kubrikoCreator.actors.customBlocksTakingTime
import com.pandulapeter.kubrikoCreator.actors.customBlocksTakingTimeWith
import com.pandulapeter.kubrikoCreator.actors.isInCustomBlockTakingTime
import com.pandulapeter.kubrikoCreator.actors.takesTime
import com.pandulapeter.kubrikoCreator.actors.waitProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.context.EventNotation
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.kotlinUsagesOf

/**
 * Why [block] can't be in [event], where its [scope] is its own, for what taking time decides: a Block that takes time
 * where nothing can wait for it, a call of another type's custom Block that does, or a Block making the custom Block it is
 * in take time ([whyNotTakingTime]), or a Run the parent's Event Block in one that does.
 */
internal fun validateTakingTime(block: BlockDefinition, event: EventDefinition, scope: BlockScope): Rejection? {
    if (block == BlockDefinition.RunParentEvent && scope.isInCustomBlockTakingTime) return Rejection(PlacementProblem.BLOCK_RUN_PARENT_EVENT_IN_CUSTOM_BLOCK_TAKING_TIME, event.name.orEmpty())
    if (!block.takesTime(scope)) return null
    if (block is BlockDefinition.CallBlock && !scope.isOwn(block.manager)) return Rejection(PlacementProblem.CUSTOM_BLOCK_TAKES_TIME_ELSEWHERE)
    scope.waitProblem?.let { return Rejection(it) }
    if (!event.type.isCustomBlock || scope.isInCustomBlockTakingTime) return null
    return scope.whyNotTakingTime(event.name.orEmpty())
}

/**
 * Why the Blocks changed since [before] can't make a custom Block of the type [this] scope is about take time
 * ([whyNotTakingTime]), where they were validated in the changed scope, in which it already does.
 */
internal fun BlockScope.whyNotTakingTimeSince(before: BlockScope): Rejection? = (customBlocksTakingTime - before.customBlocksTakingTime).firstNotNullOfOrNull { whyNotTakingTime(it) }

/**
 * Why the custom Block [name] of the type [this] scope is about can't start taking time, which every custom Block of its
 * name and each calling one of them as its own then does too: one of them runs its parent's (a Run the parent's Event
 * Block, which can't be in one either), Kotlin calls one, or a call of one can't wait for it, which no other type's can.
 */
private fun BlockScope.whyNotTakingTime(name: String): Rejection? {
    val taking = customBlocksTakingTimeWith(name)
    taking.firstOrNull { (_, event) -> BlockDefinition.RunParentEvent in event.blocks }
        ?.let { (_, event) -> return Rejection(PlacementProblem.BLOCK_RUN_PARENT_EVENT_IN_CUSTOM_BLOCK_TAKING_TIME, event.name.orEmpty()) }
    val family = family ?: ActorTypeFamily(emptyList())
    val types = actorTypeNames.mapNotNull(family::definitionOf) + managerTypes + ProjectCustomBlocks.standIn(sharedCustomBlocks)
    taking.distinctBy { (owner, event) -> family.rootOf(owner) to event.name }.firstNotNullOfOrNull { (owner, event) ->
        kotlinUsagesOf(RelationSubject.CustomBlock(owner, event.name.orEmpty()), types, family).firstOrNull()?.let { usage ->
            val caller = ((usage.place as? UsagePlace.InModel)?.place?.owner as? RelationSubject.Type)?.name ?: owner
            Rejection(PlacementProblem.CUSTOM_BLOCK_TAKING_TIME_CALLED_IN_KOTLIN, event.name.orEmpty(), caller)
        }
    }?.let { return it }
    return callUnableToWaitFor(name)?.let { call ->
        Rejection(if (call.isOfOtherType) PlacementProblem.CUSTOM_BLOCK_TAKING_TIME_CALLED_BY_OTHER_TYPE else PlacementProblem.CUSTOM_BLOCK_CALLED_WHERE_NOTHING_WAITS, call.called, call.typeName, EventNotation.of(call.event))
    }
}
