/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import kotlin.math.abs
import kotlin.math.max

/**
 * Finds the solid Actors of one Kubriko instance ([lists]) near a place, wherever they moved to on this frame. Looking for
 * them costs what is near the place, however far any of them went, and allocates nothing.
 */
internal class GeneratedSolidGrid(private val lists: GeneratedActorLists) {
    private val grid = com.pandulapeter.kubriko.collision.SpatialHashGrid()
    private var solids: List<GeneratedSolids.Solid> = emptyList()

    /**
     * Counts how many times [grid] was brought up to date: when an Actor steps for the second time since the last time,
     * which is once a frame.
     */
    private var round = 0

    /**
     * How far the bounds of any collision mask moved at most since [grid] was brought up to date, which searching it makes
     * up for: never farther than [farthestDrift], about a cell of it, since those that did are the [strays].
     */
    private var drift = 0f
    private var farthestDrift = 0f

    /**
     * Those that went farther since then, by jumping for example, which are looked for where they are now, so that none
     * makes the search of another wider: the first [strayCountInGrid] in a grid of their own, the few after them one by one.
     */
    private val strays = ArrayList<GeneratedSolids.Solid>()
    private val strayGrid = com.pandulapeter.kubriko.collision.SpatialHashGrid()
    private var strayCountInGrid = 0

    /**
     * To be called before the Actor of [body] steps.
     */
    fun refresh(body: GeneratedSolids.Body) {
        val current = lists.of<GeneratedSolids.Solid>("GeneratedSolids.Solid")
        if (current !== solids) {
            solids = current
            grid.clear()
            for (index in current.indices) grid.add(current[index].collisionMask)
        } else if (body.steppedRound != round) {
            body.steppedRound = round
            return
        }
        grid.rebuild()
        round++
        var sideSum = 0f
        var count = 0
        for (index in current.indices) {
            val inGrid = current[index]._solid
            val bounds = current[index].collisionMask.axisAlignedBoundingBox
            inGrid.gridRound = round
            inGrid.minX = bounds.min.x.raw
            inGrid.minY = bounds.min.y.raw
            inGrid.maxX = bounds.max.x.raw
            inGrid.maxY = bounds.max.y.raw
            val sides = inGrid.maxX - inGrid.minX + inGrid.maxY - inGrid.minY
            if (!sides.isFinite()) continue
            sideSum += sides
            count++
        }
        farthestDrift = sideSum / max(count, 1)
        drift = 0f
        strays.clear()
        strayGrid.clear()
        strayCountInGrid = 0
        body.steppedRound = round
    }

    /**
     * Notes how far the collision mask of [actor] is from where [grid] has it.
     */
    fun note(actor: GeneratedSolids.Solid) {
        val body = actor._solid
        if (body.gridRound != round || !actor._isInTheWay) return
        val bounds = actor.collisionMask.axisAlignedBoundingBox
        val farthest = max(
            max(abs(bounds.min.x.raw - body.minX), abs(bounds.min.y.raw - body.minY)),
            max(abs(bounds.max.x.raw - body.maxX), abs(bounds.max.y.raw - body.maxY)),
        )
        when {
            // It is nowhere, where nothing meets it.
            !farthest.isFinite() -> Unit
            // It moved again, so it may not be where the grid of the strays has it.
            body.strayRound == round -> strayCountInGrid = 0
            farthest > farthestDrift -> {
                body.strayRound = round
                strays.add(actor)
            }
            farthest > drift -> drift = farthest
        }
    }

    /**
     * Adds those in the way of [actor] whose bounds are at most [reach] from its own to [found], and maybe a few farther ones.
     */
    fun find(actor: GeneratedSolids.Solid, reach: Float, found: ArrayList<GeneratedSolids.Solid>) {
        val bounds = actor.collisionMask.axisAlignedBoundingBox
        val minX = limited(bounds.min.x.raw - reach - drift)
        val minY = limited(bounds.min.y.raw - reach - drift)
        val maxX = limited(bounds.max.x.raw + reach + drift)
        val maxY = limited(bounds.max.y.raw + reach + drift)
        val count = grid.findCandidates(minX, minY, maxX, maxY)
        for (index in 0 until count) {
            val solid = solids[grid.candidateIndices[index]]
            if (solid._solid.strayRound != round) found.addUnlessIt(actor, solid)
        }
        if (strays.isEmpty()) return
        if (strays.size - strayCountInGrid > max(MAXIMUM_LOOSE_STRAY_COUNT, strayCountInGrid / 8)) gatherStrays()
        val strayCount = if (strayCountInGrid == 0) 0 else strayGrid.findCandidates(minX, minY, maxX, maxY)
        for (index in 0 until strayCount) found.addUnlessIt(actor, strays[strayGrid.candidateIndices[index]])
        for (index in strayCountInGrid until strays.size) {
            val place = strays[index].collisionMask.axisAlignedBoundingBox
            if (place.max.x >= minX && place.min.x <= maxX && place.max.y >= minY && place.min.y <= maxY) found.addUnlessIt(actor, strays[index])
        }
    }

    private fun ArrayList<GeneratedSolids.Solid>.addUnlessIt(actor: GeneratedSolids.Solid, solid: GeneratedSolids.Solid) {
        if (solid !== actor && solid._isInTheWay) add(solid)
    }

    private fun gatherStrays() {
        strayGrid.clear()
        for (index in strays.indices) strayGrid.add(strays[index].collisionMask)
        strayGrid.rebuild()
        strayCountInGrid = strays.size
    }

    private fun limited(place: Float) = place.coerceIn(-FARTHEST_PLACE, FARTHEST_PLACE).sceneUnit

    private companion object {

        /**
         * How many [strays] are looked through one by one at most before a grid is worth making of them.
         */
        const val MAXIMUM_LOOSE_STRAY_COUNT = 32

        /**
         * Beyond what any Scene has, and near enough for the grid to count its cells up to.
         */
        const val FARTHEST_PLACE = 100_000_000f
    }
}
