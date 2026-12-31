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

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.testFixtures.Blocker
import com.pandulapeter.kubriko.testFixtures.CountingActor
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Actors that change what they equal while they are in the scene, as a data class with mutable properties does. */
class ActorManagerChangingEqualityTest {

    private val instance = newManualKubriko()
    private val actorManager = instance.actorManager

    @AfterTest
    fun disposeInstance() = instance.dispose()

    private open class KeyedActor(@Volatile var key: Int) : CountingActor() {
        override fun equals(other: Any?) = other is KeyedActor && other.key == key

        override fun hashCode() = key
    }

    private class CollidingActor(key: Int) : KeyedActor(key) {
        override fun hashCode() = 1
    }

    /** As if another thread changed it between any two looks at it. */
    private class RestlessActor : CountingActor() {
        private var hash = 0

        override fun equals(other: Any?) = other === this

        override fun hashCode() = hash++
    }

    private class RekeyedWhenAddedActor : CountingActor() {
        private var key = 0

        override fun onAdded(kubriko: Kubriko) {
            super.onAdded(kubriko)
            key++
        }

        override fun equals(other: Any?) = other is RekeyedWhenAddedActor && other.key == key

        override fun hashCode() = key
    }

    private fun addAndAwait(vararg actors: Actor) {
        actorManager.add(*actors)
        actorManager.awaitProcessed()
    }

    private fun removeAndAwait(vararg actors: Actor) {
        actorManager.remove(*actors)
        actorManager.awaitProcessed()
    }

    private fun assertScene(vararg expected: Actor) {
        val scene = actorManager.allActors.value
        assertEquals(expected.size, scene.size, "How many are in the scene")
        expected.zip(scene).forEach { (one, other) -> assertSame(one, other) }
    }

    private fun assertOnlyOneLeaves(leaving: KeyedActor, staying: KeyedActor, vararg inOrder: KeyedActor) {
        val typed = actorManager.actorsOfType(KeyedActor::class)
        addAndAwait(*inOrder)
        inOrder.forEach { it.key = 9 }

        removeAndAwait(leaving)

        assertScene(staying)
        assertEquals(listOf(1, 1, 0, 0), listOf(leaving.removed.get(), leaving.disposed.get(), staying.removed.get(), staying.disposed.get()))
        assertSame(staying, typed.value.single())

        removeAndAwait(staying)

        assertScene()
        assertEquals(1, staying.removed.get())
        assertTrue(typed.value.isEmpty())
    }

    @Test
    fun theFirstOfTwoThatBecameEqualLeavesAlone() {
        val first = KeyedActor(key = 1)
        val second = KeyedActor(key = 2)
        assertOnlyOneLeaves(leaving = first, staying = second, first, second)
    }

    @Test
    fun theSecondOfTwoThatBecameEqualLeavesAlone() {
        val first = KeyedActor(key = 1)
        val second = KeyedActor(key = 2)
        assertOnlyOneLeaves(leaving = second, staying = first, first, second)
    }

    @Test
    fun oneOfTwoThatBecameEqualWithoutANewHashCodeLeavesAlone() {
        val first = CollidingActor(key = 1)
        val second = CollidingActor(key = 2)
        assertOnlyOneLeaves(leaving = second, staying = first, first, second)
    }

    @Test
    fun bothOfTwoThatBecameEqualLeaveWithOneCall() {
        val first = KeyedActor(key = 1)
        val second = KeyedActor(key = 2)
        addAndAwait(first, second)
        first.key = 2

        removeAndAwait(first, second)

        assertScene()
        assertEquals(listOf(1, 1), listOf(first.removed.get(), second.removed.get()))
    }

    @Test
    fun anActorWhoseHashCodeChangesMeanwhileIsStillRemoved() {
        val actor = RestlessActor()
        addAndAwait(actor)

        removeAndAwait(actor)

        assertScene()
        assertEquals(1, actor.removed.get())
    }

    @Test
    fun anActorWhoseHashCodeChangesMeanwhileIsInTheSceneOnce() {
        val actor = RestlessActor()
        addAndAwait(actor)

        addAndAwait(actor)

        assertScene(actor)
        assertEquals(1, actor.added.get())
    }

    @Test
    fun anActorThatChangesWhenAddedAndLeavesWithTheSameBatchIsInNoList() {
        val typed = actorManager.actorsOfType(RekeyedWhenAddedActor::class)
        val actor = RekeyedWhenAddedActor()
        val blocker = Blocker()
        actorManager.add(blocker)
        assertTrue(blocker.entered.await(5, TimeUnit.SECONDS))
        actorManager.add(actor)
        actorManager.remove(actor)
        blocker.release.countDown()
        actorManager.awaitProcessed()

        assertScene(blocker)
        assertEquals(1, actor.added.get())
        assertEquals(1, actor.removed.get())
        assertTrue(typed.value.isEmpty())
    }

    @Test
    fun callbacksStayPairedWhileAnotherThreadChangesWhatActorsEqual() {
        val seed = Random.nextInt()
        val actors = List(40) { KeyedActor(key = it) }
        val typed = actorManager.actorsOfType(KeyedActor::class)
        val isDone = AtomicBoolean()
        val changing = thread {
            val random = Random(seed)
            while (!isDone.get()) actors.random(random).key = random.nextInt(60)
        }
        try {
            val random = Random(seed + 1)
            repeat(300) { round ->
                repeat(4) {
                    val picked = List(1 + random.nextInt(12)) { actors.random(random) }
                    if (random.nextInt(5) < 3) actorManager.add(picked) else actorManager.remove(picked)
                }
                actorManager.awaitProcessed()
                val scene = actorManager.allActors.value
                actors.forEachIndexed { index, actor ->
                    val count = scene.count { it === actor }
                    val description = "Seed $seed, round $round, actor $index, $count times in the scene"
                    assertTrue(count <= 1, description)
                    assertEquals(count, actor.added.get() - actor.removed.get(), description)
                    assertEquals(actor.removed.get(), actor.disposed.get(), description)
                    assertEquals(count, typed.value.count { it === actor }, description)
                }
            }
            actors.filter { actor -> actorManager.allActors.value.any { it === actor } }.forEach { actorManager.remove(it) }
            actorManager.awaitProcessed()
            assertScene()
        } finally {
            isDone.set(true)
            changing.join()
        }
    }
}
