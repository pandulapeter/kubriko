/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.particles.implementation

import com.pandulapeter.kubriko.particles.ParticleEmitter

/**
 * The finished particle states of exactly one class, at most [capacity] of them, kept for the emitters whose
 * [ParticleEmitter.particleStateType] is that class.
 */
internal class ParticlePool(private val capacity: Int) {

    private val states = ArrayDeque<ParticleEmitter.ParticleState>()

    fun takeOrNull(): ParticleEmitter.ParticleState? = states.removeLastOrNull()

    fun recycle(state: ParticleEmitter.ParticleState) {
        if (states.size < capacity) {
            states.addLast(state)
        }
    }
}

/** Hands a finished state back to the pool of its own class. */
internal fun ParticleEmitter.ParticleState.recycle() {
    pool?.recycle(this)
}
