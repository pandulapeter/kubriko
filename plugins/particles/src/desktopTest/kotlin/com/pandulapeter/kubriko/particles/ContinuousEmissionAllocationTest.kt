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
import com.pandulapeter.kubriko.testFixtures.InterpretedAllocation
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.measureInterpretedAllocatedBytes
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.Test
import kotlin.test.assertEquals

class ContinuousEmissionAllocationTest {

    @Test
    fun aTickOfAnEmitterWhoseParticlesComeAndGoAllocatesNothing() =
        assertEquals(0.0, measureInterpretedAllocatedBytes(EmittingTick::class))

    /**
     * A 16 ms tick that emits a few staggered particles at a changing rate and recycles as many.
     */
    object EmittingTick : InterpretedAllocation {
        override fun measure(): Double = newManualKubriko(
            ActorManager.newInstance(shouldComposeLayers = false),
            ParticleManager.newInstance(cacheSize = 100),
        ).use { kubriko ->
            val emitter = SteadyEmitter()
            kubriko.actorManager.add(emitter)
            kubriko.tickUntil { emitter.emittedCount > 0 }
            kubriko.tick(count = 100)
            measureAllocatedBytesPerRun(warmUpRuns = 2_000, measuredRuns = 2_000) { kubriko.tick() }
        }
    }

    private class SteadyEmitter : ParticleEmitter<SteadyState> {
        override var particleEmissionMode: ParticleEmitter.Mode = ParticleEmitter.Mode.Continuous { 0.2f + emittedCount % 7 * 0.01f }
        override val particleStateType = SteadyState::class
        var emittedCount = 0

        override fun createParticleState() = SteadyState().also { reuseParticleState(it) }

        override fun reuseParticleState(state: SteadyState) {
            emittedCount++
            state.remainingLifetimeInMilliseconds = 100
        }
    }

    private class SteadyState : ParticleEmitter.ParticleState() {
        override val body = BoxBody()
        var remainingLifetimeInMilliseconds = 0

        override fun update(deltaTimeInMilliseconds: Int): Boolean {
            remainingLifetimeInMilliseconds -= deltaTimeInMilliseconds
            return remainingLifetimeInMilliseconds > 0
        }

        override fun DrawScope.draw() = Unit
    }
}
