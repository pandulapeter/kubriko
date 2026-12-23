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
import com.pandulapeter.kubriko.actor.traits.Unique
import com.pandulapeter.kubriko.testFixtures.Blocker
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.testFixtures.recordingUncaughtExceptions
import org.junit.Assume
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Puts random batches of operations on actors of every odd kind through the scene and through a naive model of the documented rules,
 * and compares the two after each: which instances are in the scene, in what order, in every list derived from it, and which callbacks
 * ran, in what order. `KUBRIKO_STRESS=1` tries many more seeds; a failure message starts with the one that reproduces it.
 */
class ActorBatchModelTest {

    private sealed interface Operation {
        class Add(val actors: List<Actor>) : Operation
        class Remove(val actors: List<Actor>) : Operation
        data object RemoveAll : Operation
    }

    private interface Marked

    /** Everything that happened to the actors, in order, written on the processor's thread. */
    private class Journal {
        val events = ArrayList<String>()
        var scene: () -> List<Actor> = { emptyList() }

        fun note(event: String, actor: TestActor) {
            events += "$event ${actor.id}"
            if (scene().any { it === actor }) events += "${actor.id} is in the scene during $event"
        }
    }

    private open class TestActor(val id: String, val journal: Journal, private val throwsIn: String? = null) : Actor, Disposable {
        override fun onAdded(kubriko: Kubriko) = note("added")

        override fun dispose() = note("disposed")

        override fun onRemoved() = note("removed")

        private fun note(event: String) {
            journal.note(event, this)
            if (throwsIn == event) throw IllegalStateException("$id was $event")
        }

        override fun toString() = id
    }

    private class DynamicActor(id: String, journal: Journal) : TestActor(id, journal), Dynamic, Marked {
        override fun update(deltaTimeInMilliseconds: Int) = Unit
    }

    /** Equal to whichever has the same [key], which changes while it is in the scene as a data class's hash code does. */
    private class KeyedActor(id: String, journal: Journal, var key: Int) : TestActor(id, journal), Marked {
        override fun equals(other: Any?) = other is KeyedActor && other.key == key

        override fun hashCode() = key
    }

    private open class FirstUnique(id: String, journal: Journal) : TestActor(id, journal), Unique

    private class DerivedUnique(id: String, journal: Journal) : FirstUnique(id, journal), Marked

    private class SecondUnique(id: String, journal: Journal) : TestActor(id, journal), Unique

    /** Equal to every other one, yet each replaces the one before it. */
    private class EqualUnique(id: String, journal: Journal) : TestActor(id, journal), Unique, Marked {
        override fun equals(other: Any?) = other is EqualUnique

        override fun hashCode() = 1
    }

    private class GroupActor(id: String, journal: Journal, children: List<Actor>) : TestActor(id, journal), Group {
        override val actors = children + this
    }

    /** Builds its children anew whenever they are read, and keeps them for the model to read the same ones. */
    private class FreshGroup(id: String, journal: Journal) : TestActor(id, journal), Group {
        val reads = ArrayDeque<List<Actor>>()
        private var childCount = 0
        override val actors: List<Actor> get() = List(2) { DynamicActor("$id.${childCount++}", journal) }.also(reads::addLast)
    }

    /** The rules as the documentation states them, with nothing done to make them fast. */
    private class Model {
        val scene = ArrayList<Actor>()

        fun apply(batch: List<Operation>): List<String> {
            val added = ArrayList<Actor>()
            val removed = ArrayList<Actor>()
            val flattened = batch.map { if (it is Operation.Add) flatten(it.actors) else emptyList() }
            batch.forEachIndexed { index, operation ->
                when (operation) {
                    is Operation.Add -> add(flattened[index], added, removed)
                    is Operation.Remove -> flatten(operation.actors).asReversed().forEach { remove(it, removed) }
                    Operation.RemoveAll -> scene.toList().forEach { remove(it, removed) }
                }
            }
            return added.map { "added $it" } + removed.flatMap { listOf("disposed $it", "removed $it") }
        }

        private fun flatten(actors: List<Actor>): List<Actor> {
            val result = ArrayList<Actor>()
            val queue = ArrayList(actors)
            while (queue.isNotEmpty()) {
                val actor = queue.removeAt(0)
                if (actor in result) continue
                result += actor
                if (actor is Group) queue += if (actor is FreshGroup) actor.reads.removeFirst() else actor.actors
            }
            return result
        }

        private fun add(actors: List<Actor>, added: MutableList<Actor>, removed: MutableList<Actor>) {
            val uniques = actors.filter { it is Unique }
            val latest = uniques.map { it::class }.distinct().map { type -> uniques.last { it::class == type } }
            scene.filter { member -> latest.any { it::class == member::class && it !== member } }.forEach { remove(it, removed) }
            (actors.filter { it !is Unique } + latest).forEach { actor ->
                if (actor in scene) return@forEach
                scene += actor
                // One that was only taken out and put back within the batch is told of neither.
                val index = removed.indexOfFirst { it === actor }
                if (index >= 0) removed.removeAt(index) else added += actor
            }
        }

        private fun remove(actor: Actor, removed: MutableList<Actor>) {
            val index = scene.indexOf(actor)
            if (index >= 0) removed += scene.removeAt(index)
        }
    }

    private class Pool(private val random: Random, journal: Journal) {
        private var latestKey = 100
        private val keyed = List(6) { KeyedActor("keyed$it", journal, key = it) } + List(6) { KeyedActor("copy$it", journal, key = it) }
        private val actors = List(8) { TestActor("plain$it", journal) } +
            List(8) { DynamicActor("dynamic$it", journal) } +
            keyed +
            List(2) { FirstUnique("first$it", journal) } + List(2) { DerivedUnique("derived$it", journal) } + List(2) { SecondUnique("second$it", journal) } +
            List(3) { EqualUnique("equal$it", journal) } +
            listOf("added", "disposed", "removed").map { TestActor("throwsWhen${it.replaceFirstChar(Char::uppercase)}", journal, throwsIn = it) }
        private val groups = List(3) { GroupActor("group$it", journal, List(3) { actors.random(random) }) } + FreshGroup("fresh", journal)

        private fun pick() = List(1 + random.nextInt(4)) { if (random.nextInt(8) == 0) groups.random(random) else actors.random(random) }

        fun batch(): List<Operation> = when (random.nextInt(20)) {
            in 0 until 8 -> List(1 + random.nextInt(4)) { Operation.Add(pick()) }
            in 8 until 16 -> List(1 + random.nextInt(6)) { if (random.nextBoolean()) Operation.Add(pick()) else Operation.Remove(pick()) }
            16, 17 -> pick().let { listOf(Operation.Remove(it), Operation.Add(it.shuffled(random))) }
            18 -> pick().let { listOf(Operation.Add(it), Operation.Remove(it), Operation.Add(it)) }
            else -> listOf(Operation.Add(pick()), Operation.RemoveAll, Operation.Add(pick()))
        }

        /** Gives one of the actors, and the one equal to it, a hash code of its own. */
        fun changeAKey() {
            val changed = keyed.random(random)
            val equals = keyed.filter { it == changed }
            latestKey++
            equals.forEach { it.key = latestKey }
        }
    }

    private fun check(seed: Int) = recordingUncaughtExceptions { _ ->
        newManualKubriko().use { instance ->
            val random = Random(seed)
            val journal = Journal()
            val pool = Pool(random, journal)
            val model = Model()
            val actorManager = instance.actorManager
            journal.scene = { actorManager.allActors.value }
            val typed = HashMap<KClass<*>, () -> List<Any>>()

            fun <T : Any> track(type: KClass<T>) = actorManager.actorsOfType(type).let { typed[type] = { it.value } }
            track(Marked::class)
            repeat(BATCH_COUNT) { index ->
                if (random.nextInt(4) == 0) pool.changeAKey()
                val batch = pool.batch()
                val name = "Seed $seed, batch $index"
                val blocker = Blocker()
                actorManager.add(blocker)
                assertTrue(blocker.entered.await(5, TimeUnit.SECONDS), "$name: the blocker never ran.")
                batch.forEach { operation ->
                    when (operation) {
                        is Operation.Add -> actorManager.add(operation.actors)
                        is Operation.Remove -> actorManager.remove(operation.actors)
                        Operation.RemoveAll -> actorManager.removeAll()
                    }
                }
                when (index) {
                    BATCH_COUNT / 3 -> track(KeyedActor::class)
                    BATCH_COUNT / 2 -> track(FirstUnique::class)
                }
                blocker.release.countDown()
                actorManager.awaitProcessed()
                actorManager.remove(blocker)
                actorManager.awaitProcessed()
                instance.tick()

                assertEquals(model.apply(batch), journal.events, "$name: what happened")
                journal.events.clear()
                assertSameActors(model.scene, actorManager.allActors.value, "$name: the scene")
                assertSameActors(model.scene.filterIsInstance<Dynamic>(), actorManager.activeDynamicActors.value, "$name: what is updated")
                typed.forEach { (type, actors) -> assertSameActors(model.scene.filter(type::isInstance), actors(), "$name: every ${type.simpleName}") }
            }
            instance.dispose()
            assertEquals(model.scene.map { "disposed $it" }, journal.events.filter { "is in the scene" !in it }, "Seed $seed: what disposing did")
        }
    }

    private fun assertSameActors(expected: List<Any>, actual: List<Any>, description: String) {
        assertEquals(expected.map { it.toString() }, actual.map { it.toString() }, description)
        expected.zip(actual).forEach { (one, other) -> assertSame(one, other, description) }
    }

    @Test
    fun everyBatchDoesWhatTheRulesSay() = (0 until 20).forEach(::check)

    @Test
    fun everyBatchEverDoesWhatTheRulesSay() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val firstSeed = Random.nextInt(1_000_000)
        repeat(500) { check(firstSeed + it) }
    }

    private companion object {
        const val BATCH_COUNT = 150
    }
}
