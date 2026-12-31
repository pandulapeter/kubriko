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
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.AfterTest
import kotlin.test.Test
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
}
