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
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.manager.ActorManager
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

class EmissionFrameRateTest {

    private class Emitter(rate: Float, private val lifetime: Int) : ParticleEmitter<Emitter.Particle> {
        var emitted = 0
        var alive = 0
        override var particleEmissionMode: ParticleEmitter.Mode = ParticleEmitter.Mode.Continuous { rate }
        override val particleStateType = Particle::class

        inner class Particle : ParticleEmitter.ParticleState() {
            var timeLeft = 0
            override val body = BoxBody()

            override fun update(deltaTimeInMilliseconds: Int): Boolean {
                timeLeft -= deltaTimeInMilliseconds
                return (timeLeft > 0).also { if (!it) alive-- }
            }

            override fun DrawScope.draw() = Unit
        }

        override fun createParticleState() = Particle().also(::reuseParticleState)

        override fun reuseParticleState(state: Particle) {
            state.timeLeft = lifetime
            emitted++
            alive++
        }
    }

    @Test
    fun asManyParticlesComeAndLiveAtAnyFrameRate() = repeat(300) { seed ->
        val random = Random(seed)
        val rate = random.nextFloat() * 0.5f
        val lifetime = random.nextInt(1, 1_000)
        val longestFrame = listOf(5, 17, 210, 2_000).random(random)
        val emitter = Emitter(rate, lifetime)
        val tickSource = TickSource.manual()
        val kubriko = Kubriko.newInstance(
            ActorManager.newInstance(initialActors = listOf(emitter), shouldComposeLayers = false),
            ParticleManager.newInstance(),
            tickSource = tickSource,
        )
        try {
            tickSource.start()
            var time = 0L
            repeat(200) {
                val delta = random.nextInt(longestFrame + 1)
                tickSource.tick(delta)
                time += delta
                val name = "Seed $seed, $rate a millisecond living $lifetime ms, after $time ms"
                assertTrue(abs(emitter.emitted - rate.toDouble() * time) <= 1.0 + time * 1e-5, "$name: ${emitter.emitted} emitted")
                val living = rate.toDouble() * minOf(time, lifetime.toLong())
                assertTrue(abs(emitter.alive - living) <= 3 + rate * longestFrame, "$name: ${emitter.alive} alive, and not $living")
            }
        } finally {
            kubriko.dispose()
        }
    }
}
