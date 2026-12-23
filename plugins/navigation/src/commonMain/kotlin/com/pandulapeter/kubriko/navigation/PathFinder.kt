/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation

import com.pandulapeter.kubriko.collision.SpatialHashGrid
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.navigation.implementation.CellLayer
import com.pandulapeter.kubriko.navigation.implementation.RouteSearch
import com.pandulapeter.kubriko.navigation.implementation.Surroundings
import com.pandulapeter.kubriko.navigation.implementation.WalkingArea
import com.pandulapeter.kubriko.navigation.implementation.distanceBetween
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Finds ways around the masks of a [SpatialHashGrid], for a game that keeps its own list of what is in the way or needs a path at
 * once. Most games use a [Navigator] instead, which knows the scene's [NavigationObstacle]s, spreads the searches over ticks,
 * and searches again when something changes.
 *
 * A search looks at an area of 192 × 192 cells around both ends, each cell as wide as the radius of the one walking, and at
 * no more of it than it has to, but a place where one fits that can't be reached takes looking at all of it that can, which
 * [startSearch] and [continueSearch] spread over ticks. What it learns of a cell is
 * kept for later searches, so tell it with [invalidate] whatever changes in the grid, or on the ground, once the grid is rebuilt.
 *
 * That is kept apart for each radius, and only for the last eight, so walkers of more sizes than that are better rounded to a few.
 *
 * Once its buffers have grown, nothing allocates. Not thread-safe, and nothing else may query the grid during a call.
 *
 * @param obstacles What is in the way. Its owner fills and rebuilds it.
 * @param ground What can't be walked on for other reasons, or null for nothing.
 */
class PathFinder(
    obstacles: SpatialHashGrid,
    ground: NavigationGround? = null,
) {
    private val surroundings = Surroundings(obstacles, ground)
    private val hasGround = ground != null

    /**
     * Where the way [begin] starts to look for may lead.
     */
    internal val area = WalkingArea()
    private val search = RouteSearch(surroundings, area)
    private var isDestinationInArea = true

    /** Whether anything was forgotten since the search began, so that the cells it went over may have other places to stand at now. */
    private var hasChangedMeanwhile = false

    /**
     * What the way [startSearch] started to look for is written into, or null while nothing is looked for.
     */
    private var searchedPath: NavigationPath? = null

    /**
     * What [confineTo] took.
     */
    private var topLeft = SceneOffset(Float.NEGATIVE_INFINITY.sceneUnit, Float.NEGATIVE_INFINITY.sceneUnit)
    private var bottomRight = SceneOffset(Float.POSITIVE_INFINITY.sceneUnit, Float.POSITIVE_INFINITY.sceneUnit)

    /**
     * The layers of the radii searched for last, the latest first.
     */
    private val layers = ArrayList<CellLayer>(MAXIMUM_LAYER_COUNT)

    /**
     * Writes the shortest way from [from] to [to] for a walker of [radius] into [path], and returns whether it leads anywhere.
     *
     * Where nobody fits at [to] or no way leads there, the path ends at the nearest place to it that can be reached, leaving out those
     * that are nearer by less than a tenth of how much longer the way there is, and where
     * [to] is too far for one search, at a place on the way there: see [NavigationPath.reachesDestination] and
     * [NavigationPath.isComplete]. A walker that overlaps something at [from] is led out of it.
     *
     * @param from Where the walker is, in scene units.
     * @param to Where it goes.
     * @param radius How much room it needs around its center. Has to be more than zero.
     * @param path What the way is written into, replacing what it has.
     * @param walker The walker's own mask, if it is in the grid, which isn't in its way.
     */
    fun findPath(
        from: SceneOffset,
        to: SceneOffset,
        radius: SceneUnit,
        path: NavigationPath,
        walker: CollisionMask? = null,
    ): Boolean {
        startSearch(from, to, radius, path, walker)
        do {
            val isOver = continueSearch(Int.MAX_VALUE)
        } while (!isOver)
        return path.count > 1
    }

    /**
     * Starts looking for the way [findPath] would find, for [continueSearch] to go on with, so that a search that has to look at a lot
     * can be spread over ticks. A search that isn't over yet is given up.
     *
     * What changes in the grid until it is over may be missed, but if [invalidate] tells of it, the way ends before the first step that
     * isn't clear any more, with [NavigationPath.isComplete] false. [isFree], [isLineFree], and [invalidate] may be called meanwhile,
     * while [findPath] gives the search up.
     *
     * @param from Where the walker is, in scene units.
     * @param to Where it goes.
     * @param radius How much room it needs around its center. Has to be more than zero.
     * @param path What the way is written into once it is found, empty until then.
     * @param walker The walker's own mask, if it is in the grid, which isn't in its way.
     * @return Whether the search is over already, as it is where the way is straight.
     */
    fun startSearch(
        from: SceneOffset,
        to: SceneOffset,
        radius: SceneUnit,
        path: NavigationPath,
        walker: CollisionMask? = null,
    ): Boolean {
        cancelSearch()
        area.set(topLeft.x.raw, topLeft.y.raw, bottomRight.x.raw, bottomRight.y.raw, radius.raw)
        if (begin(from.x.raw, from.y.raw, to.x.raw, to.y.raw, radius.raw, walker, path)) return true
        searchedPath = path
        return false
    }

    /**
     * Goes on with the search [startSearch] started, and returns whether it is over, with the way written into its path, which stays empty
     * if there is none.
     *
     * @param maximumCellCount How many cells to look at before leaving the rest for the next call. Has to be more than zero.
     */
    fun continueSearch(maximumCellCount: Int): Boolean {
        require(maximumCellCount > 0) { "The number of cells to look at has to be more than zero, not $maximumCellCount." }
        val path = searchedPath ?: return true
        if (search.advance(maximumCellCount) == RouteSearch.NOT_OVER) return false
        searchedPath = null
        finish(path)
        return true
    }

    /**
     * Gives up the search [startSearch] started, if it isn't over yet.
     */
    fun cancelSearch() {
        if (searchedPath == null) return
        searchedPath = null
        endSearch()
    }

    /**
     * Keeps the ways of the searches started from now on within an area, with all of the walker's radius: the scene's bounds, or the
     * part of a larger scene that is worth looking at, or is loaded. A destination outside it is one that can't be reached, and a
     * walker that is outside goes in. Nothing limits them until this is called.
     *
     * What is known of the cells is kept, so the area may change with every search.
     *
     * @param topLeft The corner of the area with the lowest coordinates, in scene units.
     * @param bottomRight The corner of the area with the highest coordinates.
     */
    fun confineTo(topLeft: SceneOffset, bottomRight: SceneOffset) {
        require(topLeft.x.raw <= bottomRight.x.raw && topLeft.y.raw <= bottomRight.y.raw) { "The area from $topLeft to $bottomRight has its corners the wrong way around." }
        this.topLeft = topLeft
        this.bottomRight = bottomRight
    }

    /**
     * Whether a walker of [radius] fits at [position].
     *
     * @param position The place of its center, in scene units.
     * @param radius How much room it needs around its center. Has to be more than zero.
     * @param walker The walker's own mask, if it is in the grid, which isn't in its way.
     */
    fun isFree(position: SceneOffset, radius: SceneUnit, walker: CollisionMask? = null): Boolean {
        if (!isFinite(position.x.raw, position.y.raw)) return false
        val previous = surroundings.excluded
        surroundings.excluded = walker
        val room = surroundings.roomAt(position.x.raw, position.y.raw, farthestRoom = radius.raw)
        surroundings.excluded = previous
        return room >= fittingRoomOf(radius.raw)
    }

    /**
     * Whether a walker of [radius] can walk straight from [from] to [to], which it is never said to over more than a thousand radii.
     *
     * @param from Where the walker is, in scene units.
     * @param to Where it goes.
     * @param radius How much room it needs around its center. Has to be more than zero.
     * @param walker The walker's own mask, if it is in the grid, which isn't in its way.
     */
    fun isLineFree(from: SceneOffset, to: SceneOffset, radius: SceneUnit, walker: CollisionMask? = null) =
        isLineFree(from.x.raw, from.y.raw, to.x.raw, to.y.raw, radius.raw, walker)

    internal fun isLineFree(fromX: Float, fromY: Float, toX: Float, toY: Float, radius: Float, walker: CollisionMask?): Boolean {
        if (!isFinite(fromX, fromY) || !isFinite(toX, toY) || distanceBetween(fromX, fromY, toX, toY) > radius * LONGEST_LINE_IN_RADII) return false
        val previous = surroundings.excluded
        surroundings.excluded = walker
        val isFree = surroundings.isClear(fromX, fromY, toX, toY, fittingRoomOf(radius), groundStep = radius / 2)
        surroundings.excluded = previous
        return isFree
    }

    /**
     * What looking along a line of [length] costs, in cells looked at.
     */
    internal fun costOfLine(length: Float, radius: Float) = when {
        length > radius * LONGEST_LINE_IN_RADII -> LOWEST_COST_OF_A_LINE
        else -> max(LOWEST_COST_OF_A_LINE, (length / radius * (if (hasGround) COST_PER_RADIUS_OF_GROUND else COST_PER_RADIUS)).toInt())
    }

    /**
     * Forgets what is known of an area, since something in it was added, removed, or moved: call it with where it was as well as
     * with where it is.
     *
     * @param topLeft The corner of the area with the lowest coordinates, in scene units.
     * @param bottomRight The corner of the area with the highest coordinates.
     */
    fun invalidate(topLeft: SceneOffset, bottomRight: SceneOffset) = invalidate(topLeft.x.raw, topLeft.y.raw, bottomRight.x.raw, bottomRight.y.raw)

    internal fun invalidate(minX: Float, minY: Float, maxX: Float, maxY: Float) {
        hasChangedMeanwhile = true
        for (index in layers.indices) layers[index].forget(minX, minY, maxX, maxY)
    }

    /**
     * Forgets everything known, since the grid was filled with something else.
     */
    fun invalidateAll() {
        hasChangedMeanwhile = true
        for (index in layers.indices) layers[index].forgetAll()
    }

    /**
     * Starts a search for [advance] to go on with, unless the way is straight, or there is none to look for: then it is
     * written into [path], and true is returned.
     */
    internal fun begin(fromX: Float, fromY: Float, toX: Float, toY: Float, radius: Float, walker: CollisionMask?, path: NavigationPath): Boolean {
        require(radius > 0f && radius.isFinite()) { "A walker's radius has to be more than zero, not $radius." }
        path.clear()
        if (!isFinite(fromX, fromY) || !isFinite(toX, toY) || !isWithinReach(fromX, fromY, radius)) return true
        // One too far to measure to is only a direction to go in.
        val share = if (isWithinReach(toX, toY, radius)) 1f else radius * FARTHEST_PLACE_IN_RADII / max(abs(toX - fromX), abs(toY - fromY))
        val endX = area.nearestX(if (share == 1f) toX else fromX + (toX - fromX) * share)
        val endY = area.nearestY(if (share == 1f) toY else fromY + (toY - fromY) * share)
        isDestinationInArea = endX == toX && endY == toY
        if (isLineFree(fromX, fromY, endX, endY, radius, walker)) {
            path.setLine(fromX, fromY, endX, endY)
            path.reachesDestination = isDestinationInArea
            return true
        }
        val layer = layerOf(radius)
        forgetAround(walker)
        surroundings.excluded = walker
        search.begin(layer, fromX, fromY, endX, endY)
        hasChangedMeanwhile = false
        return false
    }

    /**
     * Goes on with the search over up to [maximumCellCount] cells, and returns how many of them it didn't take, or
     * [RouteSearch.NOT_OVER] if there is more to do.
     */
    internal fun advance(maximumCellCount: Int) = search.advance(maximumCellCount)

    /**
     * Writes what the search found into [path], and returns how many cells it led over, which is what this costs.
     */
    internal fun finish(path: NavigationPath): Int {
        search.trace(path)
        if (!isDestinationInArea) path.reachesDestination = false
        val cellCount = path.count
        pullTaut(path)
        if (hasChangedMeanwhile) endBeforeBlocked(path)
        endSearch()
        return cellCount
    }

    /**
     * Forgets the cells that were looked at as if the walker weren't there. To be called once a search is over or given up.
     */
    internal fun endSearch() {
        val walker = surroundings.excluded
        surroundings.excluded = null
        forgetAround(walker)
    }

    private fun forgetAround(walker: CollisionMask?) {
        if (walker == null) return
        val bounds = walker.axisAlignedBoundingBox
        invalidate(bounds.minXRaw, bounds.minYRaw, bounds.maxXRaw, bounds.maxYRaw)
    }

    /**
     * Leaves out every place of [path] that one can walk straight past, but those before the first where the walker fits, which
     * lead it out of what it overlaps.
     */
    private fun pullTaut(path: NavigationPath) {
        val layer = layers[0]
        val room = layer.fittingRoom
        var kept = 0
        var from = 0
        while (from < path.count - 1) {
            val x = path.xs[from]
            val y = path.ys[from]
            var reached = from + 1
            var step = 1
            // Steps grow while the line is clear, and shrink once it isn't, since looking along it costs its length.
            while (step > 0) {
                val next = min(reached + step, path.count - 1)
                if (next > reached && surroundings.isClear(x, y, path.xs[next], path.ys[next], room, groundStep = layer.cellSize / 2)) {
                    reached = next
                    step *= 2
                } else {
                    step /= 2
                }
            }
            kept++
            path.set(kept, path.xs[reached], path.ys[reached])
            from = reached
        }
        path.shortenTo(kept + 1)
    }

    /**
     * Ends [path] before its first step that isn't clear, but for those that lead the walker out of what it overlaps.
     */
    private fun endBeforeBlocked(path: NavigationPath) {
        val layer = layers[0]
        val room = layer.fittingRoom
        val last = path.count - 1
        var index = 0
        while (index < last && surroundings.roomAt(path.xs[index], path.ys[index], farthestRoom = layer.radius) < room) index++
        while (index < last && surroundings.isClear(path.xs[index], path.ys[index], path.xs[index + 1], path.ys[index + 1], room, groundStep = layer.cellSize / 2)) index++
        if (index >= last) return
        path.shortenTo(index + 1)
        path.reachesDestination = false
        path.isComplete = false
    }

    private fun layerOf(radius: Float): CellLayer {
        var index = 0
        while (index < layers.size && layers[index].radius != radius) index++
        val layer = when {
            index < layers.size -> layers.removeAt(index)
            layers.size < MAXIMUM_LAYER_COUNT -> CellLayer(surroundings).also { it.reset(radius) }
            else -> layers.removeAt(layers.size - 1).also { it.reset(radius) }
        }
        layers.add(0, layer)
        return layer
    }

    /** Whether something of the [radius] is near enough to the scene's origin for ways to be found there. */
    internal fun isWithinReach(x: Float, y: Float, radius: Float) = distanceBetween(0f, 0f, x, y) <= radius * FARTHEST_PLACE_IN_RADII

    private companion object {
        const val MAXIMUM_LAYER_COUNT = 8
        const val LONGEST_LINE_IN_RADII = 1_000f
        const val LOWEST_COST_OF_A_LINE = 16
        const val COST_PER_RADIUS = 0.25f

        // Along a line, the ground is asked about twice a radius.
        const val COST_PER_RADIUS_OF_GROUND = 2f

        // Beyond it, a float can't tell the places in a cell apart.
        const val FARTHEST_PLACE_IN_RADII = 1_000_000f

        fun isFinite(x: Float, y: Float) = x.isFinite() && y.isFinite()

        fun fittingRoomOf(radius: Float) = radius - CellLayer.toleranceOf(radius)
    }
}
