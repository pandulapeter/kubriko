/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import com.pandulapeter.kubriko.actor.Actor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.StateFlow
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.reflect.KClass

/**
 * The lists behind [ActorManager.actorsOfType], which the [ActorBatchProcessor] keeps up to date from what each batch
 * changed. Checking an actor's type against a [KClass] is slow on the web, so the whole scene is only checked where the
 * changes alone don't tell the order. Lists are asked for on any thread, and changed on the processor's only.
 */
@OptIn(ExperimentalAtomicApi::class)
internal class TypedActorLists {
    private val lists = AtomicReference<Map<KClass<*>, TypedActorList<*>>>(emptyMap())

    /**
     * The actors of [type], tracked from the first call on. A new list starts from [allActors], which a batch may be
     * replacing at that very moment, so [onNewType] has to make the processor [recompute] it once.
     */
    fun <T : Any> ofType(type: KClass<T>, allActors: StateFlow<List<Actor>>, onNewType: () -> Unit): StateFlow<ImmutableList<T>> {
        while (true) {
            val current = lists.load()
            current[type]?.let {
                @Suppress("UNCHECKED_CAST")
                return it.actors as StateFlow<ImmutableList<T>>
            }
            val list = TypedActorList(type, allActors.value)
            if (lists.compareAndSet(current, current + (type to list))) {
                onNewType()
                return list.actors
            }
        }
    }

    /** Rebuilds the list of [type] from the whole [scene]. */
    fun recompute(type: KClass<*>, scene: List<Actor>) {
        lists.load()[type]?.recompute(scene)
    }

    /** Applies a batch that did nothing but append [added] to the scene. */
    fun append(added: Collection<Actor>) = lists.load().values.forEach { it.append(added) }

    /**
     * Applies a batch that left [scene] behind. [added] are the new actors in it, and [moved] the ones that were taken out and
     * put back at the end by the same batch, which neither [added] nor [removed] tells. [previous] is the scene before it, whose
     * members know who left.
     */
    fun update(
        added: Collection<Actor>,
        removed: Collection<Actor>,
        moved: Collection<Actor>,
        previous: List<SceneMember?>,
        scene: List<Actor>,
    ) {
        val lists = lists.load()
        if (lists.isEmpty()) return
        lists.values.forEach { list ->
            if (list.matchesAny(moved) || (list.matchesAny(removed) && !list.removeThoseWhoLeft(previous))) {
                list.recompute(scene)
            } else {
                list.append(added)
            }
        }
    }

    private class TypedActorList<T : Any>(
        private val type: KClass<T>,
        scene: List<Actor>,
    ) {
        private val _actors = ActorListFlow(matching(scene).toPersistentList())
        val actors: StateFlow<ImmutableList<T>> = _actors

        fun matchesAny(candidates: Collection<Actor>) = candidates.any { type.isInstance(it) }

        fun recompute(scene: List<Actor>) {
            val matching = matching(scene)
            if (!_actors.value.contentEquals(matching)) _actors.publish(matching.toPersistentList())
        }

        fun append(added: Collection<Actor>) {
            val matching = matching(added)
            if (matching.isNotEmpty()) _actors.publish(_actors.value.addingAll(matching))
        }

        /**
         * Goes through both lists together, as they are in the same order. Returns false, having changed nothing, if this one was started
         * from another scene than [previous], which leaves it to be recomputed.
         */
        fun removeThoseWhoLeft(previous: List<SceneMember?>): Boolean {
            val remaining = ArrayList<T>()
            var index = 0
            for (actor in _actors.value) {
                while (index < previous.size && previous[index]?.actor !== actor) index++
                val member = previous.getOrNull(index) ?: return false
                if (member.isInScene) remaining.add(actor)
            }
            _actors.publish(remaining.toPersistentList())
            return true
        }

        private fun matching(candidates: Collection<Actor>): List<T> {
            val result = ArrayList<T>()
            for (candidate in candidates) {
                @Suppress("UNCHECKED_CAST")
                if (type.isInstance(candidate)) result.add(candidate as T)
            }
            return result
        }
    }
}
