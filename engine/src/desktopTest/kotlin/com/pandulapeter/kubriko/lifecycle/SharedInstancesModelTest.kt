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

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Disposable
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.actor.traits.Identifiable
import com.pandulapeter.kubriko.actor.traits.Unique
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.manager.actorsOfType
import com.pandulapeter.kubriko.testFixtures.Blocker
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import org.junit.Assume
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Gives several instances the same Actors, Groups and Manager, and random things to do with them, at the same time: each instance has
 * to keep to its own naive model, every actor has to hear of each of them, and the Manager has to follow the documented rules of
 * sharing. `KUBRIKO_STRESS=1` tries many more seeds; a failure message starts with the one that reproduces it.
 */
class SharedInstancesModelTest {

    private open class SharedActor(val id: String) : Actor, Disposable, Dynamic, Identifiable {
        override var name: String? = null
        val added = AtomicInteger()
        val updated = AtomicInteger()
        val disposed = AtomicInteger()
        val removed = AtomicInteger()

        override fun onAdded(kubriko: Kubriko) {
            added.incrementAndGet()
        }

        override fun update(deltaTimeInMilliseconds: Int) {
            updated.incrementAndGet()
        }

        override fun dispose() {
            disposed.incrementAndGet()
        }

        override fun onRemoved() {
            removed.incrementAndGet()
        }

        override fun toString() = id
    }

    private class SharedUnique(id: String) : SharedActor(id), Unique

    /** Its children come and go while it is in the scenes. */
    private class SharedGroup(id: String, override var actors: List<Actor>) : SharedActor(id), Group

    private class SharedManager : Manager() {
        val stateManager by manager<StateManager>()
        val events = ArrayList<String>()

        override fun onInitialize(kubriko: Kubriko) {
            events += "initialized"
        }

        override fun onUpdate(deltaTimeInMilliseconds: Int) {
            events += "updated $deltaTimeInMilliseconds"
        }

        override fun onDispose() {
            events += "disposed"
        }
    }

    /** How often each actor should have heard of what, by all the instances together. */
    private class Expected {
        val added = HashMap<SharedActor, Int>()
        val updated = HashMap<SharedActor, Int>()
        val disposed = HashMap<SharedActor, Int>()
        val removed = HashMap<SharedActor, Int>()

        fun check(actors: List<SharedActor>, name: String) = actors.forEach {
            assertEquals(added[it] ?: 0, it.added.get(), "$name: additions of $it")
            assertEquals(updated[it] ?: 0, it.updated.get(), "$name: updates of $it")
            assertEquals(disposed[it] ?: 0, it.disposed.get(), "$name: disposals of $it")
            assertEquals(removed[it] ?: 0, it.removed.get(), "$name: removals of $it")
        }
    }

    private class Instance(val real: ManualKubriko, private val expected: Expected) {
        val scene = ArrayList<SharedActor>()
        val uniques = real.actorManager.actorsOfType<SharedUnique>()

        /** Issues and models [operations], which are applied as one batch once the returned blocker is released. */
        fun issue(operations: List<Pair<Boolean, List<SharedActor>>>, name: String): Blocker {
            val blocker = Blocker()
            real.actorManager.add(blocker)
            assertTrue(blocker.entered.await(5, TimeUnit.SECONDS), "$name: the blocker never ran.")
            val before = scene.toList()
            val heardOfAddition = LinkedHashSet<SharedActor>()
            val left = LinkedHashSet<SharedActor>()
            operations.forEach { (isAddition, actors) ->
                if (isAddition) real.actorManager.add(actors) else real.actorManager.remove(actors)
                val flattened = flatten(actors)
                if (isAddition) {
                    val unique = flattened.lastOrNull { it is SharedUnique }
                    val replaced = scene.filter { unique != null && it is SharedUnique && it !== unique }
                    scene -= replaced.toSet()
                    left += replaced
                    (flattened.filter { it !is SharedUnique } + listOfNotNull(unique)).filter { it !in scene }.forEach {
                        scene += it
                        if (!left.remove(it)) heardOfAddition += it
                    }
                } else {
                    flattened.filter { it in scene }.forEach {
                        scene -= it
                        left += it
                    }
                }
            }
            // One that left and came back within the batch hears nothing of it.
            heardOfAddition.filter { it !in before }.forEach { expected.added.merge(it, 1, Int::plus) }
            left.forEach {
                expected.disposed.merge(it, 1, Int::plus)
                expected.removed.merge(it, 1, Int::plus)
            }
            return blocker
        }

        private fun flatten(actors: List<SharedActor>): List<SharedActor> {
            val result = LinkedHashSet<SharedActor>()
            val queue = ArrayDeque(actors)
            while (queue.isNotEmpty()) {
                val actor = queue.removeFirst()
                if (result.add(actor) && actor is SharedGroup) queue += actor.actors.map { it as SharedActor }
            }
            return result.toList()
        }

        fun tick(delta: Int) {
            real.tick(delta)
            scene.forEach { expected.updated.merge(it, 1, Int::plus) }
        }

        fun check(name: String) {
            assertSameActors(scene, real.actorManager.allActors.value.filterIsInstance<SharedActor>(), "$name: the scene")
            assertSameActors(scene, real.actorManager.activeDynamicActors.value.filterIsInstance<SharedActor>(), "$name: what is updated")
            assertSameActors(scene.filterIsInstance<SharedUnique>(), uniques.value, "$name: the uniques")
        }

        private fun assertSameActors(expected: List<SharedActor>, actual: List<SharedActor>, description: String) {
            assertEquals(expected.map { it.id }, actual.map { it.id }, description)
            expected.zip(actual).forEach { (one, other) -> assertSame(one, other, description) }
        }

        fun dispose() {
            real.dispose()
            scene.forEach { expected.disposed.merge(it, 1, Int::plus) }
        }
    }

    private fun check(seed: Int) {
        val random = Random(seed)
        val expected = Expected()
        val sharedManager = SharedManager()
        val expectedManagerEvents = arrayListOf("initialized")
        val unstarted = List(INSTANCE_COUNT) { newManualKubriko(sharedManager, shouldStart = false) }
        val startOrder = unstarted.shuffled(random)
        startOrder.forEach { it.tickSource.start() }
        val instances = unstarted.map { Instance(it, expected) }
        try {
            assertSame(startOrder.first().kubriko.get<StateManager>(), sharedManager.stateManager, "Seed $seed: whose Manager it is")
            val actors = List(10) { SharedActor("plain$it") } + List(3) { SharedUnique("unique$it") }
            val groups = ArrayList<SharedGroup>()
            repeat(4) { index -> groups += SharedGroup("group$index", List(3) { (actors + groups).random(random) }) }
            val everyone = actors + groups

            fun pick() = List(1 + random.nextInt(4)) { everyone.random(random) }
            repeat(ROUND_COUNT) { round ->
                val name = "Seed $seed, round $round"
                val changed = groups.random(random)
                changed.actors = List(random.nextInt(5)) { everyone.random(random) }
                val blockers = instances.map { instance -> instance.issue(List(1 + random.nextInt(6)) { random.nextBoolean() to pick() }, name) }
                blockers.shuffled(random).forEach { it.release.countDown() }
                instances.forEach { it.real.actorManager.awaitProcessed() }
                instances.shuffled(random).forEach {
                    it.tick(round)
                    expectedManagerEvents += "updated $round"
                }
                instances.forEachIndexed { index, instance -> instance.check("$name, instance $index") }
                expected.check(everyone, name)
                everyone.filter { it.added.get() > 0 }.forEach { assertTrue(it.name != null, "$name: $it has no name") }
                assertEquals(expectedManagerEvents, sharedManager.events, "$name: the shared Manager")
            }
            val disposalOrder = instances.shuffled(random)
            disposalOrder.first().dispose()
            expectedManagerEvents += "disposed"
            disposalOrder.drop(1).forEach {
                it.tick(16)
                it.check("Seed $seed, after another was disposed")
                it.dispose()
            }
            expected.check(everyone, "Seed $seed, after the disposals")
            assertEquals(expectedManagerEvents, sharedManager.events, "Seed $seed: the shared Manager after the disposals")
        } finally {
            unstarted.forEach { it.dispose() }
        }
    }

    @Test
    fun instancesSharingActorsAndAManagerKeepToTheRules() = (0 until 20).forEach(::check)

    @Test
    fun instancesSharingActorsAndAManagerKeepToTheRulesForManySeeds() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val firstSeed = Random.nextInt(1_000_000)
        repeat(500) { check(firstSeed + it) }
    }

    private companion object {
        const val INSTANCE_COUNT = 3
        const val ROUND_COUNT = 60
    }
}
