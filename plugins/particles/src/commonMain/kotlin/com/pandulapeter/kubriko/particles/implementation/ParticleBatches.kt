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

import com.pandulapeter.kubriko.manager.ActorManager

/**
 * The batches in the scene, one for each drawing order that particles are emitted into.
 *
 * A game may give every particle an order of its own (one sorted by its position does), so the batches that ran empty leave
 * the scene once there are more than [SPARE_COUNT] beyond the occupied ones, all at once, as every removal costs a walk over
 * the scene. They are kept for the orders to come, but only once they are out of the scene: it draws an actor where its
 * order was when the scene was last sorted.
 */
internal class ParticleBatches(private val actorManager: ActorManager) {

    /** Scanned to find an order, which avoids boxing it as the key of a map on every emission. */
    private val batches = ArrayList<ParticleBatch>()

    /** On their way out of the scene. */
    private val leavingBatches = ArrayList<ParticleBatch>()

    /** Out of the scene, and out of what it draws. */
    private val spareBatches = ArrayList<ParticleBatch>()

    /**
     * Collects the batches that have left the scene, and puts back the ones that others took out of it (as
     * [ActorManager.removeAll] does), without their particles, which are dropped like any other removed actor.
     */
    fun followScene() {
        for (i in batches.indices) {
            val batch = batches[i]
            if (batch.attachmentState == ParticleBatch.DETACHED) {
                batch.dropAll()
                attach(batch)
            }
        }
        for (i in leavingBatches.lastIndex downTo 0) {
            val batch = leavingBatches[i]
            when {
                batch.attachmentState != ParticleBatch.DETACHED -> Unit
                // The scene may have been sorted for this tick before the batch left it.
                !batch.isSparedNextTick -> batch.isSparedNextTick = true
                else -> {
                    leavingBatches.removeAt(i)
                    batch.isSparedNextTick = false
                    batch.dropAll()
                    if (spareBatches.size < batches.size + SPARE_COUNT) spareBatches.add(batch)
                }
            }
        }
    }

    fun beginFrame(deltaTimeInMilliseconds: Int) {
        for (i in batches.indices) {
            batches[i].beginFrame(deltaTimeInMilliseconds)
        }
    }

    /** The batch of [drawingOrder], which joins the scene if there was none. */
    fun batchFor(drawingOrder: Float): ParticleBatch {
        for (i in batches.indices) {
            // Not ==, which is never true for NaN; adding 0 makes -0 equal 0.
            if ((batches[i].drawingOrder + 0f).compareTo(drawingOrder + 0f) == 0) {
                return batches[i]
            }
        }
        val batch = if (spareBatches.isEmpty()) ParticleBatch() else spareBatches.removeAt(spareBatches.lastIndex)
        batch.drawingOrder = drawingOrder
        batches.add(batch)
        attach(batch)
        return batch
    }

    fun endFrame() {
        var emptyCount = 0
        for (i in batches.indices) {
            batches[i].endFrame()
            if (batches[i].isEmpty) emptyCount++
        }
        if (emptyCount > batches.size - emptyCount + 2 * SPARE_COUNT) removeEmptyBatches()
    }

    /** All but the [SPARE_COUNT] oldest, which are most likely those of the orders a game always uses. */
    private fun removeEmptyBatches() {
        var emptyCount = 0
        var keptCount = 0
        val removedBatches = ArrayList<ParticleBatch>()
        for (i in batches.indices) {
            val batch = batches[i]
            if (batch.isEmpty && batch.attachmentState == ParticleBatch.ATTACHED && ++emptyCount > SPARE_COUNT) {
                removedBatches.add(batch)
            } else {
                batches[keptCount++] = batch
            }
        }
        while (batches.size > keptCount) batches.removeAt(batches.lastIndex)
        if (removedBatches.isEmpty()) return
        leavingBatches.addAll(removedBatches)
        actorManager.remove(removedBatches)
    }

    private fun attach(batch: ParticleBatch) {
        batch.markPending()
        actorManager.add(batch)
    }

    private companion object {
        const val SPARE_COUNT = 16
    }
}
