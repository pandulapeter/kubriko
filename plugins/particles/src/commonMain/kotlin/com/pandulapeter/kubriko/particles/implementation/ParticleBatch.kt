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

import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.transformForViewport
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.particles.ParticleEmitter
import kotlin.concurrent.Volatile

/**
 * Draws every live particle that shares one [drawingOrder] in a single actor, so spawning and
 * recycling never add or remove an actor per particle. [ParticleBatches] keeps one for each
 * [drawingOrder] in use, to preserve interleaving with the rest of the scene.
 */
internal class ParticleBatch : Visible {

    /** Only to be changed while the batch is out of the scene, which sorts its actors now and then rather than on every frame. */
    override var drawingOrder = 0f

    /** Whether the batch was already out of the scene on the previous tick. Only used by [ParticleBatches] for one that leaves. */
    var isSparedNextTick = false

    override val body = BoxBody()
    override val shouldClip = false
    override val isAlwaysVisible = true

    /**
     * The buffer last published, with a single volatile swap. The next one is filled in whichever of the three is neither
     * this one nor [drawnList], so the render thread never iterates a list the tick thread is mutating, even when a
     * background TickSource ticks several times during one draw.
     */
    @Volatile
    private var renderList: List<ParticleEmitter.ParticleState> = emptyList()

    /** What the render thread is iterating at the moment, if anything. */
    @Volatile
    private var drawnList: List<ParticleEmitter.ParticleState>? = null
    private val buffers = Array(3) { ArrayList<ParticleEmitter.ParticleState>() }
    private var working = buffers[0]
    val isEmpty get() = renderList.isEmpty()

    private var viewportManager: ViewportManager? = null

    /**
     * Whether the batch is in the [com.pandulapeter.kubriko.manager.ActorManager]: [DETACHED], [PENDING] (added, not
     * yet processed) or [ATTACHED]. The manager re-adds a detached batch, and [PENDING] keeps it from being queued twice.
     */
    @Volatile
    var attachmentState = DETACHED
        private set

    override fun onAdded(kubriko: Kubriko) {
        viewportManager = kubriko.get()
        attachmentState = ATTACHED
    }

    override fun onRemoved() {
        attachmentState = DETACHED
    }

    fun markPending() {
        attachmentState = PENDING
    }

    fun dropAll() {
        val source = renderList
        for (i in source.indices) {
            source[i].recycle()
        }
        renderList = emptyList()
        for (buffer in buffers) {
            if (buffer !== drawnList) buffer.clear()
        }
    }

    fun beginFrame(deltaTimeInMilliseconds: Int) {
        val source = renderList
        val drawn = drawnList
        for (buffer in buffers) {
            if (buffer !== source && buffer !== drawn) {
                working = buffer
                break
            }
        }
        working.clear()
        for (i in source.indices) {
            val state = source[i]
            if (state.update(deltaTimeInMilliseconds)) {
                working.add(state)
            } else {
                state.recycle()
            }
        }
    }

    fun addParticle(state: ParticleEmitter.ParticleState) {
        working.add(state)
    }

    fun endFrame() {
        renderList = working
    }

    override fun DrawScope.draw() {
        val viewportManager = viewportManager ?: return
        try {
            drawParticles(claimRenderList(), viewportManager)
        } finally {
            drawnList = null
        }
    }

    /** Checked again once claimed: a tick may have published another list, and be reusing this one, in between. */
    private fun claimRenderList(): List<ParticleEmitter.ParticleState> {
        while (true) {
            val particles = renderList
            drawnList = particles
            if (renderList === particles) return particles
        }
    }

    private fun DrawScope.drawParticles(particles: List<ParticleEmitter.ParticleState>, viewportManager: ViewportManager) {
        if (particles.isEmpty()) return
        val topLeft = viewportManager.topLeft.value
        val bottomRight = viewportManager.bottomRight.value
        val leftBound = topLeft.x.raw
        val topBound = topLeft.y.raw
        val rightBound = bottomRight.x.raw
        val bottomBound = bottomRight.y.raw
        val canvas = drawContext.canvas
        val transform = drawContext.transform
        for (i in particles.indices) {
            val state = particles[i]
            val aabb = state.body.axisAlignedBoundingBox
            if (aabb.left.raw <= rightBound &&
                aabb.top.raw <= bottomBound &&
                aabb.right.raw >= leftBound &&
                aabb.bottom.raw >= topBound
            ) {
                canvas.save()
                state.body.transformForViewport(transform)
                transform.clipRect(
                    left = 0f,
                    top = 0f,
                    right = state.body.size.width.raw,
                    bottom = state.body.size.height.raw,
                )
                with(state) { draw() }
                canvas.restore()
            }
        }
    }

    companion object {
        const val DETACHED = 0
        const val PENDING = 1
        const val ATTACHED = 2
    }
}
