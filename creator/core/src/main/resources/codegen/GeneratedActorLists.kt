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

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager

/**
 * The Actors of each class the Blocks look for, so that finding them costs as many as there are, not every Actor of the
 * Scene. A class's list is looked through again only once something asks for it after the Scene's Actors changed, and
 * made again only if its own Actors did, so frames that add or remove no Actor of it allocate nothing. Each Kubriko
 * instance has its own, which goes with it.
 */
@OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
class GeneratedActorLists : Manager() {
    private lateinit var actorManager: ActorManager
    private var lists = emptyArray<ActorList>()
    private var kept = emptyMap<String, Any>()

    /**
     * The instance this one stands in for, which has none of its own, or null for one a game registers.
     */
    private var owner: Kubriko? = null

    /**
     * An Actor's added Event runs its Blocks on Kubriko's own thread while the game ticks on another, so the lists are
     * read and written under this, which never allocates, and which a lookup never waits for: one that finds it taken
     * does without the lists that once.
     */
    private val lock = kotlin.concurrent.atomics.AtomicInt(0)

    override fun onInitialize(kubriko: Kubriko) {
        actorManager = kubriko.get()
    }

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
     * The list of [key] if the Scene's Actors didn't change since it was looked through, or null.
     */
    @PublishedApi
    internal fun keptOf(key: String): List<Actor>? {
        val actors = actorManager.allActors.value
        return ifUnlocked {
            val list = listOf(key)
            if (list.source === actors) list.actors else null
        }
    }

    /**
     * Looks through the Scene's Actors for those [filter] keeps, and makes a list of them only if they aren't the ones
     * [key] has. Only a list of the Actors still in the Scene is kept, so a thread that looked at an older Scene can't
     * replace one made from a newer one.
     */
    @PublishedApi
    internal fun find(key: String, filter: Filter): List<Actor> {
        val actors = actorManager.allActors.value
        val previous = ifUnlocked { listOf(key).actors } ?: emptyList()
        val found = if (holdsExactly(previous, actors, filter)) previous else collect(actors, filter)
        ifUnlocked {
            if (actors === actorManager.allActors.value) {
                val list = listOf(key)
                list.actors = found
                list.source = actors
            }
        }
        return found
    }

    /**
     * What [create] makes the first time it is asked for by [key], which everything of this Kubriko instance then shares.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> kept(key: String, create: (GeneratedActorLists) -> T): T = withLock {
        (kept[key] ?: create(this).also { kept = kept + (key to it) }) as T
    }

    private fun holdsExactly(previous: List<Actor>, actors: List<Actor>, filter: Filter): Boolean {
        var count = 0
        for (index in actors.indices) {
            val actor = actors[index]
            if (filter.isKept(actor) && (count >= previous.size || previous[count++] !== actor)) return false
        }
        return count == previous.size
    }

    private fun collect(actors: List<Actor>, filter: Filter): List<Actor> {
        val found = ArrayList<Actor>()
        for (index in actors.indices) {
            val actor = actors[index]
            if (filter.isKept(actor)) found.add(actor)
        }
        return found
    }

    /**
     * The list of [key], added the first time it is asked for. Called only under [lock].
     */
    private fun listOf(key: String): ActorList {
        val current = lists
        for (index in current.indices) {
            if (current[index].key == key) return current[index]
        }
        return ActorList(key).also { lists = current + it }
    }

    private inline fun <T> ifUnlocked(action: () -> T): T? {
        if (!lock.compareAndSet(0, 1)) return null
        try {
            return action()
        } finally {
            lock.store(0)
        }
    }

    private inline fun <T> withLock(action: () -> T): T {
        while (!lock.compareAndSet(0, 1)) Unit
        try {
            return action()
        } finally {
            lock.store(0)
        }
    }

    override fun onDispose() = letGo()

    private fun letGo() = withLock {
        lists = emptyArray()
        kept = emptyMap()
    }

    private class ActorList(val key: String) {
        var source: List<Actor>? = null
        var actors: List<Actor> = emptyList()
    }

    companion object {
        private val standIns = kotlin.concurrent.atomics.AtomicReference(emptyArray<GeneratedActorLists>())

        /**
         * The instance [kubriko] has, or for a game whose Managers were wired by hand without it, one standing in for it,
         * which everything looking it up shares. A stand-in is let go at the first lookup after its instance was disposed,
         * since a Kubriko instance tells no one.
         */
        fun of(kubriko: Kubriko): GeneratedActorLists {
            // Asked first, so a disposed instance says so rather than seeming to lack the lists.
            val actorManager = kubriko.get<ActorManager>()
            return try {
                kubriko.get()
            } catch (_: IllegalStateException) {
                standInFor(kubriko, actorManager)
            }
        }

        private fun standInFor(kubriko: Kubriko, actorManager: ActorManager): GeneratedActorLists {
            while (true) {
                val current = standIns.load()
                val live = current.filterNot(::isDisposed)
                val found = live.firstOrNull { it.owner === kubriko }
                if (found != null && live.size == current.size) return found
                val next = if (found != null) live else live + newStandIn(kubriko, actorManager)
                if (standIns.compareAndSet(current, next.toTypedArray())) return found ?: next.last()
            }
        }

        private fun newStandIn(kubriko: Kubriko, actorManager: ActorManager) = GeneratedActorLists().also {
            it.actorManager = actorManager
            it.owner = kubriko
        }

        private fun isDisposed(standIn: GeneratedActorLists) = try {
            standIn.owner?.get<ActorManager>()
            false
        } catch (_: IllegalStateException) {
            standIn.letGo()
            true
        }
    }
}
