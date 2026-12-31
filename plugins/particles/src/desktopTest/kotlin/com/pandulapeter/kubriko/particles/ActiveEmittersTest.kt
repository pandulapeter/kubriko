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

import com.pandulapeter.kubriko.particles.implementation.ActiveEmitters
import kotlinx.collections.immutable.toPersistentList
import java.util.IdentityHashMap
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class ActiveEmittersTest {

    @Test
    fun everyEmitterCarriesItsOwnFractionWhoeverElseComesAndGoes() = repeat(200) { seed ->
        val random = Random(seed)
        val activeEmitters = ActiveEmitters()
        val carriedFractions = IdentityHashMap<EqualEmitter, Float>()
        var emitters = List(random.nextInt(8)) { EqualEmitter() }

        repeat(100) { step ->
            emitters = when (random.nextInt(4)) {
                0 -> emitters.filter { random.nextInt(4) != 0 }
                1 -> emitters + List(random.nextInt(4)) { EqualEmitter() }
                2 -> emitters.shuffled(random)
                else -> emitters.filter { random.nextInt(4) != 0 } + EqualEmitter()
            }
            carriedFractions.keys.retainAll { emitter -> emitters.any { it === emitter } }
            activeEmitters.follow(emitters.toPersistentList())

            for (index in 0 until activeEmitters.size) {
                val emitter = activeEmitters[index] as EqualEmitter
                val amount = random.nextFloat() * 2
                val total = amount + (carriedFractions[emitter] ?: 0f)
                carriedFractions[emitter] = total - total.toInt()
                assertEquals(total.toInt(), activeEmitters.takeWholeParticles(index, amount), "Seed $seed, step $step, emitter $index")
            }
        }
    }

    /** Equal to every other one. */
    private class EqualEmitter : ParticleEmitter<ParticleEmitter.ParticleState> {
        override var particleEmissionMode: ParticleEmitter.Mode = ParticleEmitter.Mode.Inactive
        override val particleStateType = ParticleEmitter.ParticleState::class

        override fun createParticleState(): ParticleEmitter.ParticleState = throw UnsupportedOperationException()

        override fun reuseParticleState(state: ParticleEmitter.ParticleState) = Unit

        override fun equals(other: Any?) = other is EqualEmitter

        override fun hashCode() = 0
    }
}
