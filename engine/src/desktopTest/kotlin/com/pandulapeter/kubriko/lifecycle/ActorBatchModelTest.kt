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
import com.pandulapeter.kubriko.testFixtures.applyAsOneBatch
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.testFixtures.recordingUncaughtExceptions
import org.junit.Assume
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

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
        var hasFailure = false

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
            if (throwsIn == event) {
                journal.hasFailure = true
                throw IllegalStateException("$id was $event")
            }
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

    /** Changes what it equals without its hash code telling. */
    private class CollidingActor(id: String, journal: Journal, var key: Int) : TestActor(id, journal), Marked {
        override fun equals(other: Any?) = other is CollidingActor && other.key == key

        override fun hashCode() = 1
    }

    /** Has another hash code whenever it is asked, as if another thread changed it between any two looks. */
    private class RestlessActor(id: String, journal: Journal) : TestActor(id, journal), Marked {
        private var hash = 0

        override fun equals(other: Any?) = other === this

        override fun hashCode() = hash++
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

    private class NamedActor(id: String, journal: Journal) : TestActor(id, journal), Identifiable {
        override var name: String? = null
    }

    /** Never keeps its name, so it is given one on every addition, and refuses it now and then. Keeps which it did for the model. */
    private class RefusingActor(id: String, journal: Journal) : TestActor(id, journal), Identifiable {
        val refusals = ArrayDeque<Boolean>()
        private var namingCount = 0
        override var name: String?
            get() = null
            set(_) {
                val isRefused = namingCount++ % 3 == 2
                refusals.addLast(isRefused)
                if (isRefused) throw IllegalStateException("$id refused its name")
            }
    }

    /** Can't be read every now and then, or only halfway. Keeps what each read gave, null for a failed one, for the model. */
    private class FailingGroup(id: String, journal: Journal, private val children: List<Actor>) : TestActor(id, journal), Group {
        val reads = ArrayDeque<List<Actor>?>()
        private var readCount = 0
        override val actors: List<Actor>
            get() {
                val outcome = readCount++ % 4
                reads.addLast(children.takeIf { outcome < 2 })
                return when (outcome) {
                    0, 1 -> children
                    2 -> throw IllegalStateException("$id has no children right now")
                    else -> object : AbstractList<Actor>() {
                        override val size = children.size

                        override fun get(index: Int) = if (index == 0) children[0] else throw ConcurrentModificationException()
                    }
                }
            }
    }

    /** The rules as the documentation states them, with nothing done to make them fast. */
    private class Model {
        val scene = ArrayList<Actor>()

        fun apply(batch: List<Operation>): List<String> {
            val added = ArrayList<Actor>()
            val removed = ArrayList<Actor>()
            val flattened = batch.map { if (it is Operation.Add) flatten(it.actors)?.takeUnless(::isNameRefused).orEmpty() else emptyList() }
            batch.forEachIndexed { index, operation ->
                when (operation) {
                    is Operation.Add -> add(flattened[index], added, removed)
                    is Operation.Remove -> flatten(operation.actors, isLeaving = true).orEmpty().asReversed().forEach { remove(it, removed) }
                    Operation.RemoveAll -> scene.toList().forEach { remove(it, removed) }
                }
            }
            return added.map { "added $it" } + removed.flatMap { listOf("disposed $it", "removed $it") }
        }

        private fun isNameRefused(actors: List<Actor>) = actors.filterIsInstance<RefusingActor>().any { it.refusals.removeFirst() }

        /** Null if one of the groups can't be read, which drops the whole operation and nothing else. */
        private fun flatten(actors: List<Actor>, isLeaving: Boolean = false): List<Actor>? {
            val result = ArrayList<Actor>()
            val queue = ArrayList(actors)
            while (queue.isNotEmpty()) {
                val actor = queue.removeAt(0)
                // Each of several equal ones that are in the scene can leave it.
                val isKnown = if (isLeaving && scene.any { it === actor }) result.any { it === actor } else actor in result
                if (isKnown) continue
                result += actor
                queue += when (actor) {
                    is FreshGroup -> actor.reads.removeFirst()
                    is FailingGroup -> actor.reads.removeFirst() ?: return null
                    is Group -> actor.actors
                    else -> emptyList()
                }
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
            val index = scene.indexOfFirst { it === actor }.takeIf { it >= 0 } ?: scene.indexOf(actor)
            if (index >= 0) removed += scene.removeAt(index)
        }
    }

    private class Pool(private val random: Random, journal: Journal) {
        private var latestKey = 100
        private val keyed = List(6) { KeyedActor("keyed$it", journal, key = it) } + List(6) { KeyedActor("copy$it", journal, key = it) }
        private val colliding = List(4) { CollidingActor("colliding$it", journal, key = it) }
        private val actors = List(8) { TestActor("plain$it", journal) } +
            List(8) { DynamicActor("dynamic$it", journal) } +
            keyed + colliding + List(2) { RestlessActor("restless$it", journal) } +
            List(2) { FirstUnique("first$it", journal) } + List(2) { DerivedUnique("derived$it", journal) } + List(2) { SecondUnique("second$it", journal) } +
            List(3) { EqualUnique("equal$it", journal) } +
            List(3) { NamedActor("named$it", journal) } + RefusingActor("refusing", journal) +
            listOf("added", "disposed", "removed").map { TestActor("throwsWhen${it.replaceFirstChar(Char::uppercase)}", journal, throwsIn = it) }
        private val failing = FailingGroup("failing", journal, List(3) { actors.random(random) })
        private val groups = List(3) { GroupActor("group$it", journal, List(3) { actors.random(random) }) } + FreshGroup("fresh", journal) +
            failing + GroupActor("nesting", journal, listOf(actors.random(random), failing, actors.random(random)))

        private fun pick() = List(1 + random.nextInt(4)) { if (random.nextInt(8) == 0) groups.random(random) else actors.random(random) }

        fun batch(): List<Operation> = when (random.nextInt(20)) {
            in 0 until 8 -> List(1 + random.nextInt(4)) { Operation.Add(pick()) }
            in 8 until 16 -> List(1 + random.nextInt(6)) { if (random.nextBoolean()) Operation.Add(pick()) else Operation.Remove(pick()) }
            16, 17 -> pick().let { listOf(Operation.Remove(it), Operation.Add(it.shuffled(random))) }
            18 -> pick().let { listOf(Operation.Add(it), Operation.Remove(it), Operation.Add(it)) }
            else -> listOf(Operation.Add(pick()), Operation.RemoveAll, Operation.Add(pick()))
        }

        /** Makes an actor, or all that are equal to it, equal to nobody else, or to another one. */
        fun changeAKey() {
            val changed = keyed.random(random)
            val key = if (random.nextBoolean()) keyed.random(random).key else ++latestKey
            if (random.nextBoolean()) changed.key = key else keyed.filter { it == changed }.forEach { it.key = key }
            colliding.random(random).key = random.nextInt(colliding.size + 2)
        }
    }

    private fun check(seed: Int) = recordingUncaughtExceptions { recorded ->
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
            var failedBatchCount = 0
            repeat(BATCH_COUNT) { index ->
                if (random.nextInt(4) == 0) pool.changeAKey()
                val batch = pool.batch()
                val name = "Seed $seed, batch $index"
                actorManager.applyAsOneBatch(name) {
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
                }
                instance.tick()

                assertEquals(model.apply(batch), journal.events, "$name: what happened")
                journal.events.clear()
                if (journal.hasFailure) failedBatchCount++
                journal.hasFailure = false
                assertSameActors(model.scene, actorManager.allActors.value, "$name: the scene")
                model.scene.filterIsInstance<NamedActor>().forEach { assertNotNull(it.name, "$name: the name of $it") }
                assertSameActors(model.scene.filterIsInstance<Dynamic>(), actorManager.activeDynamicActors.value, "$name: what is updated")
                typed.forEach { (type, actors) -> assertSameActors(model.scene.filter(type::isInstance), actors(), "$name: every ${type.simpleName}") }
            }
            // Each such batch rethrows its first failure, on another thread.
            awaitCondition { recorded.size == failedBatchCount }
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
