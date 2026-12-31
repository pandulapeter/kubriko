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
import com.pandulapeter.kubriko.implementation.identityHashOf

/**
 * Which actors are in the scene, found by themselves first and by `equals` second.
 *
 * No collection of actors can do that: an actor that is a data class with mutable properties changes its hash code and what it equals
 * while it is in the scene, on any thread and at any moment, so that it may not be found anymore, or be taken for another one.
 */
internal class SceneMembers {
    /** The scene, with a gap in the place of everyone who left it, until [compact]. */
    val inOrder = ArrayList<SceneMember?>()

    /** The first member of each slot, the older ones coming first in [byHash], so that the first of several equal ones is found. */
    private var byHash = arrayOfNulls<SceneMember>(MINIMUM_CAPACITY)
    private var byIdentity = arrayOfNulls<SceneMember>(MINIMUM_CAPACITY)
    private var filedCount = 0
    private var latestVisit = 0

    fun reset(actors: List<Actor>) {
        inOrder.clear()
        for (actor in actors) {
            val member = SceneMember(actor)
            member.identityHash = identityHashOf(actor)
            member.hash = actor.hashCode()
            member.index = inOrder.size
            inOrder.add(member)
        }
        fileAll()
    }

    /** Follows the hash codes that changed. There are no gaps between batches, when this is called. */
    fun refresh() {
        var hasChanged = false
        for (i in inOrder.indices) {
            val member = inOrder[i] ?: continue
            val hash = member.actor.hashCode()
            if (hash != member.hash) {
                member.hash = hash
                hasChanged = true
            }
        }
        if (hasChanged) fileAll()
    }

    private fun fileAll() {
        var capacity = byHash.size
        while (capacity < inOrder.size * 2) capacity *= 2
        if (capacity == byHash.size) {
            byHash.fill(null)
            byIdentity.fill(null)
        } else {
            byHash = arrayOfNulls(capacity)
            byIdentity = arrayOfNulls(capacity)
        }
        filedCount = 0
        for (i in inOrder.indices) {
            val member = inOrder[i] ?: continue
            fileByIdentity(member, member.identityHash)
            fileByHash(member)
        }
    }

    /** The very [actor], unless it isn't in the scene. */
    fun itselfInScene(actor: Actor): SceneMember? = itself(actor, identityHashOf(actor))?.takeIf { it.isInScene }

    /** The very [actor], also if the batch took it out of the scene. */
    private fun itself(actor: Actor, identityHash: Int): SceneMember? {
        var member = byIdentity[slotOf(identityHash)]
        while (member != null && member.actor !== actor) member = member.nextByIdentity
        return member
    }

    /** The very [actor] if it is in the scene, otherwise the first one that equals it right now. */
    fun find(actor: Actor): SceneMember? = itselfInScene(actor) ?: equalTo(actor, actor.hashCode())

    private fun equalTo(actor: Actor, hash: Int): SceneMember? {
        var member = byHash[slotOf(hash)]
        while (member != null && (member.hash != hash || actor != member.actor)) member = member.nextByHash
        return member
    }

    /** Puts [actor] at the end of the scene, unless it is in there, or, without [allowsEquals], one that equals it. Returns null then. */
    fun add(actor: Actor, allowsEquals: Boolean): SceneMember? {
        val identityHash = identityHashOf(actor)
        val known = itself(actor, identityHash)
        if (known != null && known.isInScene) return null
        val hash = actor.hashCode()
        if (!allowsEquals && equalTo(actor, hash) != null) return null
        val member = known ?: SceneMember(actor)
        member.hash = hash
        member.index = inOrder.size
        inOrder.add(member)
        fileByHash(member)
        if (known == null) {
            fileByIdentity(member, identityHash)
            if (filedCount * 2 > byHash.size) grow()
        }
        return member
    }

    fun remove(member: SceneMember) {
        inOrder[member.index] = null
        member.index = -1
        val slot = slotOf(member.hash)
        val next = member.nextByHash
        if (byHash[slot] === member) byHash[slot] = next else member.previousByHash.nextByHash = next
        // The first one of a slot knows the last one, which changes with either end.
        (next ?: byHash[slot])?.previousByHash = member.previousByHash
        member.nextByHash = null
    }

    /** To be called after the last operation of a batch, with everyone it took out of the scene, who are only forgotten now. */
    fun endBatch(removed: Collection<SceneMember>) {
        for (member in removed) {
            if (!member.isInScene) unfileByIdentity(member)
        }
        compact()
    }

    private fun compact() {
        var count = 0
        for (i in inOrder.indices) {
            val member = inOrder[i] ?: continue
            member.index = count
            inOrder[count++] = member
        }
        if (count == 0) inOrder.clear() else while (inOrder.size > count) inOrder.removeAt(inOrder.lastIndex)
    }

    /** A number of its own for whoever goes through actors that may come up several times, to mark the members with. */
    fun newVisit() = ++latestVisit

    private fun fileByIdentity(member: SceneMember, identityHash: Int) {
        val slot = slotOf(identityHash)
        member.identityHash = identityHash
        member.nextByIdentity = byIdentity[slot]
        byIdentity[slot] = member
        filedCount++
    }

    private fun unfileByIdentity(member: SceneMember) {
        val slot = slotOf(member.identityHash)
        if (byIdentity[slot] === member) {
            byIdentity[slot] = member.nextByIdentity
        } else {
            var previous = byIdentity[slot]
            while (previous != null && previous.nextByIdentity !== member) previous = previous.nextByIdentity
            previous?.nextByIdentity = member.nextByIdentity
        }
        filedCount--
    }

    private fun fileByHash(member: SceneMember) {
        val slot = slotOf(member.hash)
        val first = byHash[slot]
        member.nextByHash = null
        if (first == null) {
            byHash[slot] = member
            member.previousByHash = member
        } else {
            member.previousByHash = first.previousByHash
            first.previousByHash.nextByHash = member
            first.previousByHash = member
        }
    }

    private fun grow() {
        val filed = byIdentity
        byHash = arrayOfNulls(byHash.size * 2)
        byIdentity = arrayOfNulls(byHash.size)
        filedCount = 0
        for (i in filed.indices) {
            var member = filed[i]
            while (member != null) {
                val next = member.nextByIdentity
                fileByIdentity(member, member.identityHash)
                member = next
            }
        }
        for (i in inOrder.indices) inOrder[i]?.let(::fileByHash)
    }

    private fun slotOf(hash: Int) = (hash xor (hash ushr 16)) and (byHash.size - 1)

    private companion object {
        const val MINIMUM_CAPACITY = 64
    }
}
