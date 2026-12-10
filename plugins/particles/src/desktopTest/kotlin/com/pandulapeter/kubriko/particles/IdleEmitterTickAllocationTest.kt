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
import com.pandulapeter.kubriko.testFixtures.BareEngineTick
import com.pandulapeter.kubriko.testFixtures.InterpretedAllocation
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.measureInterpretedAllocatedBytes
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.Test
import kotlin.test.assertTrue

class IdleEmitterTickAllocationTest {

    @Test
    fun aTickWithAnIdleEmitterAllocatesNoMoreThanABareOne() {
        val idleEmitterBytes = measureInterpretedAllocatedBytes(IdleEmitterTick::class)
        val bareBytes = measureInterpretedAllocatedBytes(BareEngineTick::class)
        assertTrue(idleEmitterBytes <= bareBytes, "A tick with an idle emitter allocates $idleEmitterBytes bytes, a bare one $bareBytes.")
    }

    /**
     * A 16 ms tick of an emitter whose one burst has died out, which the Manager still looks at every tick.
     */
    object IdleEmitterTick : InterpretedAllocation {
        override fun measure(): Double = newManualKubriko(
            ActorManager.newInstance(shouldComposeLayers = false),
            ParticleManager.newInstance(cacheSize = 10),
        ).use { kubriko ->
            val emitter = BurstEmitter()
            kubriko.actorManager.add(emitter)
            kubriko.tickUntil { emitter.emittedCount > 0 }
            kubriko.tick(count = 10)
            measureAllocatedBytesPerRun(warmUpRuns = 2_000, measuredRuns = 2_000) { kubriko.tick() }
        }
    }

    private class BurstEmitter : ParticleEmitter<ShortLivedState> {
        override var particleEmissionMode: ParticleEmitter.Mode = ParticleEmitter.Mode.Burst(emissionsPerBurst = 1)
        override val particleStateType = ShortLivedState::class
        var emittedCount = 0

        override fun createParticleState() = ShortLivedState().also { emittedCount++ }

        override fun reuseParticleState(state: ShortLivedState) {
            emittedCount++
        }
    }

    private class ShortLivedState : ParticleEmitter.ParticleState() {
        override val body = BoxBody()

        override fun update(deltaTimeInMilliseconds: Int) = false

        override fun DrawScope.draw() = Unit
    }
}
