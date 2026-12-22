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
import com.pandulapeter.kubriko.particles.implementation.ParticleBatch
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals

/** Ticks from a background `TickSource` that overtake a draw, forced here by ticking from within a particle's own draw. */
class ParticleBatchConcurrencyTest {
    private val batch = ParticleBatch(drawingOrder = 0f)
    private val drawScope = drawingNothing(DrawScope::class.java)

    private var areParticlesAlive = true

    private fun tick() {
        batch.beginFrame(16)
        batch.endFrame()
    }

    private fun drawWhile(whileDrawing: () -> Unit): Int {
        var drawnCount = 0
        batch.beginFrame(16)
        repeat(PARTICLE_COUNT) {
            batch.addParticle(
                TestState {
                    if (drawnCount++ == 0) whileDrawing()
                }
            )
        }
        batch.endFrame()
        with(batch) { drawScope.draw() }
        return drawnCount
    }

    @Test
    fun ticksOvertakingADrawLeaveItsParticlesAlone() = newManualKubriko().use { kubriko ->
        batch.onAdded(kubriko.kubriko)

        val drawnCount = drawWhile {
            areParticlesAlive = false
            repeat(5) { tick() }
        }

        assertEquals(PARTICLE_COUNT, drawnCount)
    }

    @Test
    fun droppingEveryParticleDuringADrawLeavesItsParticlesAlone() = newManualKubriko().use { kubriko ->
        batch.onAdded(kubriko.kubriko)

        assertEquals(PARTICLE_COUNT, drawWhile { batch.dropAll() })
    }

    private inner class TestState(private val onDrawn: () -> Unit) : ParticleEmitter.ParticleState() {
        override val body = BoxBody()

        override fun update(deltaTimeInMilliseconds: Int) = areParticlesAlive

        override fun DrawScope.draw() = onDrawn()
    }

    private companion object {
        const val PARTICLE_COUNT = 4

        /** Stands in for the canvas, which needs the native Skia this module's tests lack. */
        @Suppress("UNCHECKED_CAST")
        fun <T> drawingNothing(type: Class<T>): T = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
            method.returnType.takeIf { it.isInterface }?.let(::drawingNothing)
        } as T
    }
}
