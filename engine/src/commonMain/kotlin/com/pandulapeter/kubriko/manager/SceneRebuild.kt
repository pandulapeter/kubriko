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
import com.pandulapeter.kubriko.actor.traits.Unique
import kotlin.reflect.KClass

/**
 * Applies the operations of one batch to a working copy of the scene, and keeps track of who has to be told of it.
 *
 * Which actors are in the scene is a matter of `equals`, and which ones are told of what a matter of instances: one that is taken out
 * and put back hears nothing, but an equal one in its place is another actor, which was never added before.
 *
 * @param members The actors of [publishedActors], each by itself. Kept up to date.
 */
internal class SceneRebuild(publishedActors: List<Actor>, private val members: HashMap<Actor, Actor>) {
    val actors = ArrayList(publishedActors)

    /** Those that weren't in the scene before the batch, even if they aren't after it either. */
    val added: List<Actor> get() = addedInstances.map { it.actor }

    /** Those of [added] that are in the scene after the batch. */
    val remaining: List<Actor> get() = addedInstances.filter { it !in removedInstances }.map { it.actor }
    val removed: List<Actor> get() = removedInstances.map { it.actor }

    /** Those that were taken out and put back at the end, which neither [added] nor [removed] tells. */
    val moved = ArrayList<Actor>()
    var hasChanged = false
        private set
    private val addedInstances = LinkedHashSet<Instance>()
    private val removedInstances = LinkedHashSet<Instance>()

    /**
     * No longer [members], but still in [actors]. They leave it together, in one pass, so that a batch of single removals doesn't walk
     * the whole scene for each of them.
     */
    private val leaving = HashSet<Actor>()

    /** Adds [newcomers], at most one of which is [Unique] of each class. */
    fun add(newcomers: List<Actor>) {
        makeRoomFor(newcomers.filter { it is Unique }.associateBy { it::class })
        for (actor in newcomers) {
            if (actor in members) continue
            // Coming back puts an actor at the end, so its old place has to go first.
            if (actor in leaving) compact()
            members[actor] = actor
            actors.add(actor)
            hasChanged = true
            val instance = Instance(actor)
            if (removedInstances.remove(instance)) moved.add(actor) else addedInstances.add(instance)
        }
    }

    private fun makeRoomFor(uniques: Map<KClass<out Actor>, Actor>) {
        if (uniques.isEmpty()) return
        compact()
        actors.removeAll { actor ->
            val newcomer = uniques[actor::class]
            val isReplaced = newcomer != null && newcomer !== actor
            if (isReplaced) {
                members.remove(actor)
                removedInstances.add(Instance(actor))
                hasChanged = true
            }
            isReplaced
        }
    }

    fun remove(leavers: List<Actor>) {
        for (actor in leavers) {
            // The one asked for may only be equal to the one in the scene, whose removal it is.
            val member = members.remove(actor) ?: continue
            leaving.add(member)
            removedInstances.add(Instance(member))
            hasChanged = true
        }
    }

    fun removeAll() {
        compact()
        if (actors.isEmpty()) return
        actors.forEach { removedInstances.add(Instance(it)) }
        actors.clear()
        members.clear()
        hasChanged = true
    }

    /** Makes [actors] what is in the scene. To be called after the last operation. */
    fun compact() {
        if (leaving.isEmpty()) return
        actors.removeAll { it in leaving }
        leaving.clear()
    }

    /** An actor told apart from others equal to it. */
    private class Instance(val actor: Actor) {
        override fun equals(other: Any?) = other is Instance && other.actor === actor

        override fun hashCode() = actor.hashCode()
    }
}
