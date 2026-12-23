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
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.particles.implementation.ParticlePool
import kotlin.reflect.KClass

/**
 * An [Actor] that emits particles.
 *
 * Implementations of this interface define how particles are created, reused, and rendered. Removing the emitter from the
 * scene stops the emission, while the particles it already emitted live on until their own end.
 *
 * @param S The type of the particle state managed by this emitter.
 */
interface ParticleEmitter<S : ParticleEmitter.ParticleState> : Actor {

    /**
     * The current emission mode of the emitter. The [ParticleManager] sets it to [Mode.Inactive] after a [Mode.Burst].
     */
    var particleEmissionMode: Mode

    /**
     * The class of the particle state. Used for internal management and pooling: only finished states of exactly this class
     * are reused, so it has to be the one [createParticleState] returns rather than a base class of it.
     */
    val particleStateType: KClass<S>

    /**
     * Creates a new [ParticleState] instance.
     *
     * This is called by the [ParticleManager] when a new particle is needed and the pool is empty. The new state is emitted
     * as it is, without being passed to [reuseParticleState].
     */
    fun createParticleState(): S

    /**
     * Re-initializes an existing [ParticleState] instance for reuse.
     *
     * This is called by the [ParticleManager] when a particle is being emitted from the pool.
     * Use this to reset the particle's position, velocity, life, etc. The pool is shared by every emitter with the same
     * [particleStateType], so the state may have been created by another one.
     */
    fun reuseParticleState(state: S)

    /**
     * The untyped entry point the [ParticleManager] calls with a pooled state of [particleStateType]: it casts the
     * state and forwards it to [reuseParticleState]. Implementations override [reuseParticleState], not this.
     */
    @Suppress("UNCHECKED_CAST")
    fun reuseParticleInternal(state: ParticleState) = reuseParticleState(state as S)

    /**
     * Defines how particles are emitted over time.
     */
    sealed class Mode {

        /**
         * Particles are emitted continuously.
         *
         * @param getEmissionsPerMillisecond Returns the number of particles to emit per millisecond, asked on every tick.
         */
        data class Continuous(val getEmissionsPerMillisecond: EmissionRate) : Mode()

        /**
         * A fixed number of particles are emitted at once, after which the emitter turns [Inactive]. Set it again for
         * another burst.
         *
         * @param emissionsPerBurst The number of particles to emit.
         */
        data class Burst(val emissionsPerBurst: Int) : Mode()

        /**
         * No particles are emitted.
         */
        data object Inactive : Mode()
    }

    /**
     * Provides how many particles a [Mode.Continuous] emitter emits per millisecond, usually written as a lambda:
     * `Mode.Continuous { 0.1f }`. It returns a primitive, so asking for the rate on every tick allocates nothing, which a
     * `() -> Float` would.
     */
    fun interface EmissionRate {
        /**
         * Returns the number of particles to emit per millisecond.
         */
        operator fun invoke(): Float
    }

    /**
     * Represents the state and behavior of a single particle.
     * Acts as a lightweight replacement for a [Visible], [Dynamic] actor.
     */
    abstract class ParticleState {
        /**
         * Where the state goes once it is finished: the pool of its own class, set when it is created, since looking it up
         * by the state's class would allocate a class reference for every finished particle.
         */
        internal var pool: ParticlePool? = null

        /**
         * The bounding box of the particle, used for visibility and clipping: nothing is drawn outside it.
         */
        abstract val body: BoxBody

        /**
         * The drawing order of the particle among the [Visible] actors of layer 0, which every particle is drawn on. Smaller
         * values are drawn on top.
         */
        open val drawingOrder: Float = 0f

        /**
         * Updates the particle's state.
         *
         * @param deltaTimeInMilliseconds The time elapsed since the last update.
         * @return True if the particle is still alive, false if it should be removed.
         */
        abstract fun update(deltaTimeInMilliseconds: Int): Boolean

        /**
         * Draws the particle.
         */
        abstract fun DrawScope.draw()
    }
}
