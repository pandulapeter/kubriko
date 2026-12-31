/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.lifecycle

import com.pandulapeter.kubriko.actor.Actor
import kotlin.random.Random

/**
 * Actors of every odd kind, and random batches of them.
 *
 * @param isThrowing Whether some of them throw in their callbacks, which the engine rethrows once their batch is applied.
 */
internal class BatchModelPool(private val random: Random, journal: Journal, isThrowing: Boolean) {
    private var latestKey = 100
    private val keyed = List(6) { KeyedActor("keyed$it", journal, key = it) } + List(6) { KeyedActor("copy$it", journal, key = it) }
    private val colliding = List(4) { CollidingActor("colliding$it", journal, key = it) }
    private val rehashed = List(3) { RehashedActor("rehashed$it", journal) }
    private val actors = List(8) { TestActor("plain$it", journal) } +
        List(8) { DynamicActor("dynamic$it", journal) } +
        keyed + colliding + rehashed + List(2) { RestlessActor("restless$it", journal) } +
        List(2) { FirstUnique("first$it", journal) } + List(2) { DerivedUnique("derived$it", journal) } + List(2) { SecondUnique("second$it", journal) } +
        List(3) { EqualUnique("equal$it", journal) } +
        List(3) { NamedActor("named$it", journal) } + RefusingActor("refusing", journal) +
        listOf("added", "disposed", "removed").filter { isThrowing }.map { TestActor("throwsWhen${it.replaceFirstChar(Char::uppercase)}", journal, throwsIn = it) }
    private val failing = FailingGroup("failing", journal, List(3) { actors.random(random) })
    private val groups = List(3) { GroupActor("group$it", journal, List(3) { actors.random(random) }) } +
        FreshGroup("fresh", journal) + RehashingGroup("rehashing", journal, rehashed) + failing +
        GroupActor("nesting", journal, listOf(actors.random(random), failing, actors.random(random)))

    private fun pick() = List(1 + random.nextInt(4)) { if (random.nextInt(8) == 0) groups.random(random) else actors.random(random) }

    private fun add() = if (random.nextInt(4) == 0) BatchOperation.AddAllowingEquals(pick()) else BatchOperation.Add(pick())

    fun batch(): List<BatchOperation> = when (random.nextInt(20)) {
        in 0 until 8 -> List(1 + random.nextInt(4)) { add() }
        in 8 until 16 -> List(1 + random.nextInt(6)) { if (random.nextBoolean()) add() else BatchOperation.Remove(pick()) }
        16, 17 -> pick().let { listOf(BatchOperation.Remove(it), BatchOperation.Add(it.shuffled(random))) }
        18 -> pick().let { listOf(BatchOperation.Add(it), BatchOperation.Remove(it), BatchOperation.Add(it)) }
        else -> listOf(add(), BatchOperation.RemoveAll, add())
    }

    /** Makes an actor, or all that are equal to it, equal to nobody else, or to another one. */
    fun changeAKey() {
        val changed = keyed.random(random)
        val key = if (random.nextBoolean()) keyed.random(random).key else ++latestKey
        if (random.nextBoolean()) changed.key = key else keyed.filter { it == changed }.forEach { it.key = key }
        colliding.random(random).key = random.nextInt(colliding.size + 2)
    }
}
