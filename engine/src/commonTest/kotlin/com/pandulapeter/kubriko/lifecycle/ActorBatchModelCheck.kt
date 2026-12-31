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

import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.manager.ActorManager
import kotlin.random.Random
import kotlin.reflect.KClass
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

/**
 * Puts random batches of operations on actors of every odd kind through the scene and through [ActorBatchModel], and compares the two
 * after each: which instances are in the scene, in what order, in every list derived from it, and which callbacks ran, in what order.
 *
 * @param isThrowing See [BatchModelPool].
 * @param applyAsOneBatch Has the operations it is given applied together, with nothing left to do once it returns. Gets their name too.
 * @param dispose Disposes the instance. Gets the number of batches a callback failed in.
 */
internal class ActorBatchModelCheck(
    private val actorManager: ActorManager,
    private val isThrowing: Boolean,
    private val tick: () -> Unit,
    private val applyAsOneBatch: (name: String, operations: () -> Unit) -> Unit,
    private val dispose: (failedBatchCount: Int) -> Unit,
) {
    private val typed = HashMap<KClass<*>, () -> List<Any>>()

    fun run(seed: Int) {
        val random = Random(seed)
        val journal = Journal()
        val pool = BatchModelPool(random, journal, isThrowing)
        val model = ActorBatchModel()
        journal.scene = { actorManager.allActors.value }
        track(Marked::class)
        var failedBatchCount = 0
        repeat(BATCH_COUNT) { index ->
            if (random.nextInt(4) == 0) pool.changeAKey()
            val batch = pool.batch()
            val name = "Seed $seed, batch $index"
            applyAsOneBatch(name) {
                batch.forEach(::issue)
                when (index) {
                    BATCH_COUNT / 3 -> track(KeyedActor::class)
                    BATCH_COUNT / 2 -> track(FirstUnique::class)
                }
            }
            tick()

            assertEquals(model.apply(batch), journal.events, "$name: what happened")
            journal.events.clear()
            if (journal.hasFailure) failedBatchCount++
            journal.hasFailure = false
            assertSameActors(model.scene, actorManager.allActors.value, "$name: the scene")
            model.scene.filterIsInstance<NamedActor>().forEach { assertNotNull(it.name, "$name: the name of $it") }
            assertSameActors(model.scene.filterIsInstance<Dynamic>(), actorManager.activeDynamicActors.value, "$name: what is updated")
            typed.forEach { (type, actors) -> assertSameActors(model.scene.filter(type::isInstance), actors(), "$name: every ${type.simpleName}") }
        }
        dispose(failedBatchCount)
        assertEquals(model.scene.map { "disposed $it" }, journal.events.filter { "is in the scene" !in it }, "Seed $seed: what disposing did")
    }

    private fun <T : Any> track(type: KClass<T>) = actorManager.actorsOfType(type).let { typed[type] = { it.value } }

    private fun issue(operation: BatchOperation) = when (operation) {
        is BatchOperation.Add -> actorManager.add(operation.actors)
        is BatchOperation.AddAllowingEquals -> actorManager.addAllowingEquals(operation.actors)
        is BatchOperation.Remove -> actorManager.remove(operation.actors)
        BatchOperation.RemoveAll -> actorManager.removeAll()
    }

    private fun assertSameActors(expected: List<Any>, actual: List<Any>, description: String) {
        assertEquals(expected.map { it.toString() }, actual.map { it.toString() }, description)
        expected.zip(actual).forEach { (one, other) -> assertSame(one, other, description) }
    }

    private companion object {
        const val BATCH_COUNT = 150
    }
}
