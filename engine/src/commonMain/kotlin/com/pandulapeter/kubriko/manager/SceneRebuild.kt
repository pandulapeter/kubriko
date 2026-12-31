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
 * Applies the operations of one batch to [members], and keeps track of who has to be told of it.
 *
 * Which actors are in the scene is a matter of `equals`, and which ones are told of what a matter of instances: one that is taken out
 * and put back hears nothing, but an equal one in its place is another actor, which was never added before.
 */
internal class SceneRebuild(private val members: SceneMembers) {

    /** The scene before the batch. */
    val previous: List<SceneMember?> = ArrayList(members.inOrder)
    private val addedMembers = LinkedHashSet<SceneMember>()
    private val removedMembers = LinkedHashSet<SceneMember>()

    /** Those that weren't in the scene before the batch, even if they aren't after it either. */
    val added: List<Actor> get() = addedMembers.map { it.actor }

    /** Those of [added] that are in the scene after the batch. */
    val remaining: List<Actor> get() = addedMembers.filter { it.isInScene }.map { it.actor }
    val removed: List<Actor> get() = removedMembers.map { it.actor }

    /** Those that were taken out and put back at the end, which neither [added] nor [removed] tells. */
    val moved = ArrayList<Actor>()
    var hasChanged = false
        private set

    /** Adds [newcomers], at most one of which is [Unique] of each class, as [SceneMembers.add] does. */
    fun add(newcomers: List<Actor>, allowsEquals: Boolean) {
        makeRoomFor(newcomers.filter { it is Unique }.associateBy { it::class })
        for (actor in newcomers) {
            val member = members.add(actor, allowsEquals) ?: continue
            hasChanged = true
            if (removedMembers.remove(member)) moved.add(actor) else addedMembers.add(member)
        }
    }

    private fun makeRoomFor(uniques: Map<KClass<out Actor>, Actor>) {
        if (uniques.isEmpty()) return
        for (i in members.inOrder.indices) {
            val member = members.inOrder[i] ?: continue
            val newcomer = uniques[member.actor::class]
            if (newcomer != null && newcomer !== member.actor) remove(member)
        }
    }

    /** Whoever is asked for may only be equal to the one in the scene, whose removal it is then. */
    fun remove(leavers: List<Actor>) {
        for (actor in leavers) members.find(actor)?.let(::remove)
    }

    fun removeAll() {
        for (i in members.inOrder.indices) members.inOrder[i]?.let(::remove)
    }

    private fun remove(member: SceneMember) {
        members.remove(member)
        removedMembers.add(member)
        hasChanged = true
    }

    /** To be called after the last operation. Returns the scene. */
    fun finish(): List<Actor> {
        members.endBatch(removedMembers)
        val inOrder = members.inOrder
        val scene = ArrayList<Actor>(inOrder.size)
        for (i in inOrder.indices) inOrder[i]?.let { scene.add(it.actor) }
        return scene
    }
}
