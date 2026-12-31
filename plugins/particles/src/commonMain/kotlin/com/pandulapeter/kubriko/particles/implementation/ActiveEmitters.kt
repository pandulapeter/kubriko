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
import kotlinx.collections.immutable.ImmutableList

/**
 * The emitters of the scene as the tick walks them, each with the fraction of a particle it carries over to the next tick.
 * They are told apart by identity, as an emitter that is a data class changes its `equals` and `hashCode` while it is in
 * the scene.
 */
internal class ActiveEmitters {
    private var published: ImmutableList<ParticleEmitter<*>>? = null
    private var carriedFractions = FloatArray(0)

    /** Walking the published persistent list would allocate an iterator on every tick, while this copy is indexed in O(1). */
    private val emitters = ArrayList<ParticleEmitter<*>>()

    val size get() = emitters.size

    operator fun get(index: Int) = emitters[index]

    /** Makes this hold [published], where those that were already here keep what they carry. */
    fun follow(published: ImmutableList<ParticleEmitter<*>>) {
        if (published === this.published) return
        this.published = published
        val previousEmitters = emitters.toTypedArray()
        val previousFractions = carriedFractions
        emitters.clear()
        emitters.addAll(published)
        carriedFractions = FloatArray(emitters.size)
        var remainingCount = previousEmitters.size
        // The scene mostly keeps its order, so the next one is usually found at once.
        var expectedIndex = 0
        for (index in emitters.indices) {
            if (remainingCount == 0) return
            val previousIndex = previousEmitters.indexOfInstance(emitters[index], expectedIndex)
            if (previousIndex >= 0) {
                carriedFractions[index] = previousFractions[previousIndex]
                expectedIndex = previousIndex + 1
                remainingCount--
            }
        }
    }

    private fun Array<ParticleEmitter<*>>.indexOfInstance(emitter: ParticleEmitter<*>, startIndex: Int): Int {
        for (index in startIndex until size) if (this[index] === emitter) return index
        for (index in 0 until startIndex) if (this[index] === emitter) return index
        return -1
    }

    /** Returns how many whole particles [amount] makes with what the emitter at [index] carries, which keeps the rest. */
    fun takeWholeParticles(index: Int, amount: Float): Int {
        val total = amount + carriedFractions[index]
        val count = total.toInt()
        carriedFractions[index] = total - count
        return count
    }
}
