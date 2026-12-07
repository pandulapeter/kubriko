/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import kotlin.concurrent.Volatile

/**
 * The Actors of each class the Blocks look for, so that finding them costs as many as there are, not every Actor of the
 * Scene. A class's list is made again only once something asks for it after the Scene's Actors changed, which is when
 * the engine makes a new list of its own, so a frame that adds and removes no Actor allocates nothing. Each Kubriko
 * instance has its own, which goes with it.
 */
@OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
class GeneratedActorLists : Manager() {
    private val actorManager by manager<ActorManager>()
    private val lists = kotlin.concurrent.atomics.AtomicReference(emptyArray<ActorList>())

    /**
     * The Actors of the Scene that are a [T], in the Scene's order, [key] being the name of [T] as the caller writes it.
     */
    @Suppress("UNCHECKED_CAST")
    inline fun <reified T : Actor> of(key: String): List<T> = (keptOf(key) ?: find(key) { it is T }) as List<T>

    /**
     * Tells the Actors [of] keeps.
     */
    fun interface Filter {
        fun isKept(actor: Actor): Boolean
    }

    /**
     * The list of [key] if the Scene's Actors didn't change since it was made, or null.
     */
    @PublishedApi
    internal fun keptOf(key: String): List<Actor>? {
        val kept = listOf(key).kept
        return if (kept != null && kept.source === actorManager.allActors.value) kept.actors else null
    }

    /**
     * Makes the list of [key] from the Scene's Actors that [filter] keeps.
     */
    @PublishedApi
    internal fun find(key: String, filter: Filter): List<Actor> {
        val actors = actorManager.allActors.value
        val found = ArrayList<Actor>()
        for (index in actors.indices) {
            val actor = actors[index]
            if (filter.isKept(actor)) found.add(actor)
        }
        listOf(key).kept = Kept(actors, found)
        return found
    }

    /**
     * An Actor's added Event runs its Blocks on Kubriko's own thread, so a list is added by swapping the whole array.
     */
    private fun listOf(key: String): ActorList {
        while (true) {
            val current = lists.load()
            for (index in current.indices) {
                if (current[index].key == key) return current[index]
            }
            val added = ActorList(key)
            if (lists.compareAndSet(current, current + added)) return added
        }
    }

    override fun onDispose() {
        lists.store(emptyArray())
    }

    private class ActorList(val key: String) {
        @Volatile
        var kept: Kept? = null
    }

    /**
     * The Scene's Actors a list was made from, and the list, handed over in one read.
     */
    private class Kept(val source: List<Actor>, val actors: List<Actor>)
}
