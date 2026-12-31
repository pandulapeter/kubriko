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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition

/**
 * A Manager type reacting to Actors of [actorType] (or of a type inheriting from it) being added or removed: its
 * actorAdded or actorRemoved Events. The Actors tell the Manager through [notifyFunction] as they start
 * ([StartsCode]), so that its Blocks find them among the others, and from `onRemoved`, which Kubriko calls on a thread of its own, so the
 * Manager only counts them there and runs the Events on its next frame. One that never started is told of neither way.
 * Both classes are generated from the same list ([of]), so a Manager counts exactly what its Actors tell it.
 *
 * @param isBesideParent Whether the Manager type extends a hand-written class.
 * @param index Where the Manager keeps its count among those of the same kind (added or removed).
 */
internal data class ActorWatch(
    val manager: String,
    val actorType: String,
    val isAdded: Boolean,
    val isBesideParent: Boolean = false,
    val index: Int = 0,
) {
    val notifyFunction get() = "notify$actorType${if (isAdded) "Added" else "Removed"}"

    /**
     * How the Manager runs the Events this is about, in the function [EventFunctions] names for them.
     */
    val eventCall get() = (if (isAdded) EventFunctions.actorAdded(actorType) else EventFunctions.actorRemoved(actorType)) + (if (isBesideParent) EventFunctions.BESIDE_PARENT_SUFFIX else "") + "()"

    companion object {

        /**
         * What [manager] reacts to: its actorAdded Events first, then its actorRemoved ones, each by Actor type, only for
         * the Events whose code is generated and that have Blocks to run.
         */
        fun of(manager: ManagerTypeDefinition, actorTypeNames: Collection<String>) = manager.events
            .filter { (it.type == EventType.ACTOR_ADDED || it.type == EventType.ACTOR_REMOVED) && it.blocks.isNotEmpty() && GeneratedCode.isGenerated(it, BlockTypeKind.MANAGER, actorTypeNames, stateNames = emptyList()) }
            .map { ActorWatch(manager.name, checkNotNull(it.trigger.otherActorType), it.type == EventType.ACTOR_ADDED, isBesideParent = manager.kotlinParent != null) }
            .distinct()
            .sortedWith(compareBy({ !it.isAdded }, { it.actorType }))
            .let { watches -> watches.map { watch -> watch.copy(index = watches.filter { it.isAdded == watch.isAdded }.indexOf(watch)) } }
    }
}
