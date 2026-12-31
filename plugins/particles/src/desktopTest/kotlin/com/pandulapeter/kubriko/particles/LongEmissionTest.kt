/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.particles

import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.particles.implementation.ParticleBatch
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Emission over a long session. */
class LongEmissionTest {

    private var kubriko: ManualKubriko? = null

    @AfterTest
    fun tearDown() {
        kubriko?.dispose()
    }

    @Test
    fun anEmitterWhoseHashCodeChangesEmitsAsOftenAsAnyOther() {
        val kubriko = newParticleKubriko()
        val moving = DataEmitter()
        kubriko.actorManager.add(moving)
        kubriko.actorManager.awaitProcessed()

        repeat(20_000) {
            moving.x += 1
            kubriko.tick(deltaTimeInMilliseconds = 10)
        }

        assertTrue(moving.emitted in 1_990..2_010, "${moving.emitted} particles emitted in 200 s at 10 a second")
    }

    @Test
    fun particlesSortedByTheirPositionLeaveNoActorsBehind() {
        val kubriko = newParticleKubriko()
        val emitter = SortedEmitter()
        kubriko.actorManager.add(emitter)
        val actorCounts = List(4) {
            kubriko.play(ticks = 2_500)
            kubriko.actorManager.allActors.value.size
        }
        emitter.particleEmissionMode = ParticleEmitter.Mode.Inactive
        kubriko.play(ticks = 100)

        assertTrue(actorCounts.all { it < 100 }, "Actors for a dozen particles, after every 2,500 ticks: $actorCounts")
        assertTrue(kubriko.actorManager.allActors.value.size < 100, "${kubriko.actorManager.allActors.value.size} actors for no particle")
    }

    @Test
    fun aBatchInTheSceneNeverChangesItsDrawingOrder() {
        val kubriko = newParticleKubriko()
        val random = Random(SEED)
        // A few orders that come back, among ones that never do.
        val emitter = SortedEmitter(nextOrder = { if (random.nextBoolean()) random.nextInt(5).toFloat() else random.nextFloat() })
        kubriko.actorManager.add(emitter)
        val ordersInScene = IdentityHashMap<ParticleBatch, Float>()
        val reusedBatches = Collections.newSetFromMap(IdentityHashMap<ParticleBatch, Boolean>())
        val knownOrders = IdentityHashMap<ParticleBatch, Float>()

        repeat(5_000) { tick ->
            if (random.nextInt(4) == 0) kubriko.actorManager.awaitProcessed()
            if (random.nextInt(500) == 0) kubriko.actorManager.removeAll().also { kubriko.actorManager.add(emitter) }
            kubriko.tick()

            val batches = kubriko.actorManager.allActors.value.filterIsInstance<ParticleBatch>()
            batches.forEach { batch ->
                val order = ordersInScene[batch]
                assertTrue(order == null || order == batch.drawingOrder, "Seed $SEED, tick $tick: $order became ${batch.drawingOrder}")
                if (knownOrders.put(batch, batch.drawingOrder).let { it != null && it != batch.drawingOrder }) reusedBatches.add(batch)
            }
            val occupiedOrders = batches.filterNot { it.isEmpty }.map { it.drawingOrder }
            assertEquals(occupiedOrders.distinct(), occupiedOrders, "Seed $SEED, tick $tick")
            ordersInScene.clear()
            batches.forEach { ordersInScene[it] = it.drawingOrder }
        }

        assertTrue(reusedBatches.isNotEmpty(), "Every new order got a new batch")
    }

    /** Ticks without getting further ahead of what the scene adds and removes than a game does. */
    private fun ManualKubriko.play(ticks: Int) = repeat(ticks / 10) {
        tick(count = 10)
        actorManager.awaitProcessed()
    }

    private fun newParticleKubriko() = newManualKubriko(
        ActorManager.newInstance(shouldComposeLayers = false),
        ParticleManager.newInstance(),
    ).also { kubriko = it }

    /** 10 particles a second, from a data class that moves, as one following its owner does. */
    private data class DataEmitter(var x: Int = 0) : ParticleEmitter<ShortParticle> {
        override var particleEmissionMode: ParticleEmitter.Mode = ParticleEmitter.Mode.Continuous { 0.01f }
        override val particleStateType = ShortParticle::class
        var emitted = 0

        override fun createParticleState() = ShortParticle(0f).also { emitted++ }

        override fun reuseParticleState(state: ShortParticle) {
            emitted++
            state.reset(0f)
        }
    }

    /** One particle a tick, each drawn in an order of its own unless [nextOrder] says otherwise, as one sorted by where it is. */
    private class SortedEmitter(nextOrder: (() -> Float)? = null) : ParticleEmitter<ShortParticle> {
        override var particleEmissionMode: ParticleEmitter.Mode = ParticleEmitter.Mode.Continuous { 1f / 16f }
        override val particleStateType = ShortParticle::class
        private var y = 0f
        private val nextOrder = nextOrder ?: {
            y += 0.37f
            -y
        }

        override fun createParticleState() = ShortParticle(nextOrder())

        override fun reuseParticleState(state: ShortParticle) = state.reset(nextOrder())
    }

    private class ShortParticle(order: Float) : ParticleEmitter.ParticleState() {
        override val body = BoxBody()
        override var drawingOrder = order
        private var remaining = 200

        fun reset(order: Float) {
            drawingOrder = order
            remaining = 200
        }

        override fun update(deltaTimeInMilliseconds: Int): Boolean {
            remaining -= deltaTimeInMilliseconds
            return remaining > 0
        }

        override fun DrawScope.draw() = Unit
    }

    private companion object {
        const val SEED = 20261231
    }
}
