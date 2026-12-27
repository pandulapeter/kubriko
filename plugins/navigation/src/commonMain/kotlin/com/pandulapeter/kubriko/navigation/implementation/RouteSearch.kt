/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation.implementation

import com.pandulapeter.kubriko.navigation.NavigationPath
import kotlin.math.min

/**
 * One search at a time for the shortest way over the cells of a [CellLayer], an A* that can be taken a few cells at a time.
 * It looks at a window of cells around both ends, so however far the end is, a search costs no more than the whole window.
 *
 * It ends at the cell the end can be walked straight to from. Where nobody fits at the end, or no way leads there, that is the
 * cell nearest to it of those that can be reached, but for ones hardly nearer that take a much longer way. Where the end is outside the window, it is the cell that the shortest way there is
 * likely to go through on one of the window's sides that face it, or on another if none of those can be reached.
 */
internal class RouteSearch(
    private val surroundings: Surroundings,
    private val area: WalkingArea,
) {
    private lateinit var layer: CellLayer
    private val queue = CellQueue()

    // By the cell's place in the window. A cell's cost and the step it was reached by count only once its state is of this search.
    private var costs = FloatArray(0)
    private var arrivals = ByteArray(0)
    private var states = IntArray(0)
    private var openState = 0
    private val closedState get() = openState + 1

    private var windowX = 0
    private var windowY = 0
    private var fromX = 0f
    private var fromY = 0f

    /**
     * Where the search starts, which is right beside where the walker is if that is a little short of room.
     */
    private var startX = 0f
    private var startY = 0f
    private var startRoom = 0f
    private var startCell = 0
    private var endX = 0f
    private var endY = 0f
    private var isEndInWindow = false

    /**
     * Whether every step has to lead into the area or stay in it. One that starts farther outside, or doesn't get to the end like
     * that, may walk anywhere until it gets in, but not out again.
     */
    private var isConfined = true
    private var isStartInArea = true

    /**
     * Whether one that starts inside of something has to get out without going deeper or through anything else. Where that leaves no
     * way, as inside of walls that overlap, it takes the shortest one through whatever there is.
     */
    private var isLeavingClean = true

    /**
     * The column and the row on the window's border that face the end, or [NONE] where it is between the two of them.
     */
    private var facingColumn = NONE
    private var facingRow = NONE
    private var isEndFree = false

    /**
     * How far from the end the nearest cell one fits in is, if nobody fits at the end itself, or infinity if none was found.
     */
    private var nearestFreeDistance = 0f

    /**
     * The next square around the end to look for that cell in, or [NONE] once there is no need to.
     */
    private var ring = NONE

    /**
     * The cell to end at if the end can't be reached, and its [detourLength], which no other had less of so far.
     */
    private var bestCell = 0
    private var bestDetourLength = 0f

    /**
     * The first cell reached on the window's border that one fits in, or [NONE], whichever side it is on.
     */
    private var borderCell = NONE
    private var hasTouchedBorder = false
    private var isEndReached = false
    private var isEndAsNearAsPossible = false

    /**
     * Whether the cells ran out at the window's border, so that a search from the end of the way may find one that gets nearer.
     */
    private var isEndOfSight = false

    /**
     * What [load] read of a cell.
     */
    private var cellX = 0f
    private var cellY = 0f
    private var cellRoom = 0f
    private var isCellInArea = true

    fun begin(layer: CellLayer, fromX: Float, fromY: Float, toX: Float, toY: Float) {
        this.layer = layer
        if (states.isEmpty()) {
            costs = FloatArray(WINDOW_SIZE * WINDOW_SIZE)
            arrivals = ByteArray(WINDOW_SIZE * WINDOW_SIZE)
            states = IntArray(WINDOW_SIZE * WINDOW_SIZE)
        }
        this.fromX = fromX
        this.fromY = fromY
        startX = fromX
        startY = fromY
        endX = toX
        endY = toY
        isStartInArea = isAboutInArea(fromX, fromY)
        startRoom = surroundings.roomAt(fromX, fromY, farthestRoom = layer.radius)
        if (surroundings.findFittingPlaceBeside(fromX, fromY, startRoom, layer.radius, CellLayer.toleranceOf(layer.radius), groundStep) &&
            (!isStartInArea || isAboutInArea(surroundings.placeX, surroundings.placeY))
        ) {
            startX = surroundings.placeX
            startY = surroundings.placeY
            startRoom = surroundings.placeRoom
        }
        isEndFree = surroundings.roomAt(toX, toY, farthestRoom = layer.radius) >= layer.fittingRoom
        isLeavingClean = true
        start(isConfined = isStartNearArea)
    }

    private val isStartNearArea get() = area.distanceOutside(startX, startY) <= layer.radius

    private fun start(isConfined: Boolean) {
        this.isConfined = isConfined
        openState += 2
        queue.clear()
        val fromCellX = layer.cellOf(if (isConfined) area.nearestX(startX) else startX)
        val fromCellY = layer.cellOf(if (isConfined) area.nearestY(startY) else startY)
        val toCellX = layer.cellOf(endX)
        val toCellY = layer.cellOf(endY)
        windowX = windowStart(fromCellX, toCellX)
        windowY = windowStart(fromCellY, toCellY)
        facingColumn = facingSide(toCellX, windowX)
        facingRow = facingSide(toCellY, windowY)
        isEndInWindow = facingColumn == NONE && facingRow == NONE
        startCell = (fromCellY - windowY) * WINDOW_SIZE + fromCellX - windowX
        nearestFreeDistance = Float.POSITIVE_INFINITY
        ring = if (isEndFree || !isEndInWindow) NONE else 0
        bestCell = startCell
        bestDetourLength = if (isStartInArea && startRoom >= layer.fittingRoom) distanceBetween(startX, startY, endX, endY) else Float.POSITIVE_INFINITY
        borderCell = NONE
        hasTouchedBorder = false
        isEndReached = false
        isEndAsNearAsPossible = false
        isEndOfSight = false
        costs[startCell] = 0f
        arrivals[startCell] = NO_ARRIVAL
        states[startCell] = openState
        queue.add(startCell, 0f)
    }

    private fun windowStart(from: Int, to: Int): Int = when {
        to.toLong() - from in -FARTHEST_IN_WINDOW..FARTHEST_IN_WINDOW -> from + (to - from) / 2 - WINDOW_SIZE / 2
        to > from -> from - WINDOW_MARGIN
        else -> from + WINDOW_MARGIN + 1 - WINDOW_SIZE
    }

    private fun facingSide(end: Int, windowStart: Int) = when {
        end < windowStart -> 0
        end >= windowStart + WINDOW_SIZE -> WINDOW_SIZE - 1
        else -> NONE
    }

    /**
     * Looks through the cells of the next square around the end, each larger than the one before, until no cell farther out can be
     * nearer than the one found, and returns how many it looked at.
     */
    private fun lookAroundEnd(): Int {
        val toCellX = layer.cellOf(endX)
        val toCellY = layer.cellOf(endY)
        var count = 0
        for (x in -ring..ring) {
            // The first and last columns of the square whole, and only the ends of those between.
            val step = if (x == -ring || x == ring) 1 else ring * 2
            for (y in -ring..ring step step) {
                loadCell(toCellX + x, toCellY + y)
                if (cellRoom >= layer.fittingRoom && isCellInArea) nearestFreeDistance = min(nearestFreeDistance, distanceBetween(cellX, cellY, endX, endY))
                count++
            }
        }
        ring = if (ring == MAXIMUM_RING_COUNT || (ring - 1) * layer.cellSize > nearestFreeDistance) NONE else ring + 1
        return count
    }

    private fun load(cell: Int) {
        if (cell == startCell) {
            cellX = startX
            cellY = startY
            cellRoom = startRoom
            isCellInArea = isStartInArea
        } else {
            loadCell(windowX + cell % WINDOW_SIZE, windowY + cell / WINDOW_SIZE)
        }
    }

    private fun loadCell(column: Int, row: Int) {
        val index = layer.indexOf(column, row)
        cellX = layer.xs[index]
        cellY = layer.ys[index]
        cellRoom = layer.rooms[index]
        val distanceOutside = area.distanceOutside(cellX, cellY)
        isCellInArea = distanceOutside <= layer.cellSize
        if (distanceOutside == 0f || (!isCellInArea && !isConfined)) return
        // The cells along the edge stand on it, so that a passage between it and something is found by its real width. The layer
        // knows nothing of it, being shared with walkers of other areas.
        cellX = area.nearestX(cellX)
        cellY = area.nearestY(cellY)
        cellRoom = if (!isCellInArea) Float.NEGATIVE_INFINITY else surroundings.roomAt(cellX, cellY, farthestRoom = layer.radius)
    }

    /**
     * Looks at up to [maximumCellCount] cells more, and returns how many of them it didn't need because the search is over, or
     * -1 if it isn't yet.
     */
    fun advance(maximumCellCount: Int): Int {
        var left = maximumCellCount
        while (ring != NONE) {
            if (left <= 0) return NOT_OVER
            left -= lookAroundEnd()
        }
        while (queue.size > 0) {
            if (left <= 0) return NOT_OVER
            val cell = queue.removeFirst()
            if (states[cell] == closedState) continue
            states[cell] = closedState
            left--
            load(cell)
            val x = cellX
            val y = cellY
            val room = cellRoom
            val isInArea = isCellInArea
            if (isOver(cell, x, y, room, isInArea)) return left
            if (canLeadToBest(cell)) visitNeighbors(cell, x, y, room, isInArea)
        }
        if (isConfined && !isStartInArea) {
            start(isConfined = false)
            return advance(left)
        }
        if (isLeavingClean && startRoom < layer.fittingRoom && bestDetourLength.isInfinite()) {
            isLeavingClean = false
            start(isConfined = isStartNearArea)
            return advance(left)
        }
        isEndAsNearAsPossible = isEndInWindow || !hasTouchedBorder
        isEndOfSight = isEndAsNearAsPossible && hasTouchedBorder
        if (!isEndInWindow && borderCell != NONE) bestCell = borderCell
        return left
    }

    private fun isOver(cell: Int, x: Float, y: Float, room: Float, isInArea: Boolean): Boolean {
        val isFree = room >= layer.fittingRoom
        val distance = distanceBetween(x, y, endX, endY)
        val detourLength = detourLength(distance, costs[cell])
        if (isFree && isInArea && detourLength < bestDetourLength) {
            bestDetourLength = detourLength
            bestCell = cell
        }
        if (isEndFree && distance <= layer.cellSize * END_REACH_IN_CELLS && isStepClear(x, y, room, endX, endY, bRoom = layer.fittingRoom, canBend = false)) {
            bestCell = cell
            isEndReached = true
            isEndAsNearAsPossible = true
            return true
        }
        if (bestCell == cell && isFree && distance <= nearestFreeDistance + layer.cellSize / 2 && nearestFreeDistance.isFinite()) {
            isEndAsNearAsPossible = true
            return true
        }
        val column = cell % WINDOW_SIZE
        val row = cell / WINDOW_SIZE
        if (column == 0 || row == 0 || column == WINDOW_SIZE - 1 || row == WINDOW_SIZE - 1) {
            hasTouchedBorder = true
            if (!isEndInWindow && isFree) {
                if (borderCell == NONE) borderCell = cell
                if (column == facingColumn || row == facingRow) {
                    bestCell = cell
                    return true
                }
            }
        }
        return false
    }

    /**
     * How good ending [distance] from the end is after a way as long as [cost], less being better.
     */
    private fun detourLength(distance: Float, cost: Float) = distance + cost * WAY_SHARE

    /**
     * Whether the way through [cell] may still lead to the end, or to a better cell than the best one so far where nobody fits there.
     */
    private fun canLeadToBest(cell: Int): Boolean {
        if (isEndFree || !isEndInWindow) return true
        val nearestDistance = if (nearestFreeDistance.isFinite()) nearestFreeDistance else (MAXIMUM_RING_COUNT - 1) * layer.cellSize
        return detourLength(nearestDistance, costs[cell]) < bestDetourLength
    }

    private val groundStep get() = layer.cellSize / 2

    private fun visitNeighbors(cell: Int, x: Float, y: Float, room: Float, isInArea: Boolean) {
        val column = cell % WINDOW_SIZE
        val row = cell / WINDOW_SIZE
        for (direction in 0 until DIRECTION_COUNT) {
            val neighborColumn = column + STEP_X[direction]
            val neighborRow = row + STEP_Y[direction]
            if (neighborColumn !in 0 until WINDOW_SIZE || neighborRow !in 0 until WINDOW_SIZE) continue
            val neighbor = neighborRow * WINDOW_SIZE + neighborColumn
            val state = states[neighbor]
            if (state == closedState) continue
            load(neighbor)
            if (isInArea && !isCellInArea) continue
            // One that doesn't fit where it is may still walk to where there is more room, so it gets out from what it is in.
            if (cellRoom < layer.fittingRoom && if (isLeavingClean) cellRoom <= room else room >= layer.fittingRoom) continue
            val isGettingOut = !isLeavingClean && cellRoom < layer.fittingRoom
            val cost = costs[cell] + distanceBetween(x, y, cellX, cellY) * if (isGettingOut) COST_OF_GETTING_OUT else 1f
            if (state == openState && cost >= costs[neighbor]) continue
            if (!isStepClear(x, y, room, cellX, cellY, cellRoom)) continue
            costs[neighbor] = cost
            arrivals[neighbor] = direction.toByte()
            states[neighbor] = openState
            queue.add(neighbor, cost + octileLength(endX - cellX, endY - cellY) * END_PREFERENCE)
        }
    }

    private fun isStepClear(ax: Float, ay: Float, aRoom: Float, bx: Float, by: Float, bRoom: Float, canBend: Boolean = true): Boolean {
        val fittingRoom = layer.fittingRoom
        val tolerance = CellLayer.toleranceOf(layer.radius)
        if (aRoom >= fittingRoom && bRoom >= fittingRoom) {
            // Nothing on the way can be nearer than this leaves it.
            if (aRoom + bRoom >= 2 * fittingRoom + distanceBetween(ax, ay, bx, by)) return true
            return isBentLineClear(ax, ay, bx, by, bendCount = if (canBend) MAXIMUM_BEND_DEPTH else 0)
        }
        if (!isLeavingClean) return true
        if (aRoom > 2 * tolerance) return surroundings.isClear(ax, ay, bx, by, min(aRoom, fittingRoom) - tolerance, groundStep)
        if (!surroundings.leadsIntoNothingElse(ax, ay, bx, by, margin = tolerance / 10)) return false
        for (sample in 1 until ESCAPE_SAMPLE_COUNT) {
            val share = sample.toFloat() / ESCAPE_SAMPLE_COUNT
            if (surroundings.roomAt(ax + (bx - ax) * share, ay + (by - ay) * share, farthestRoom = layer.radius) < aRoom - tolerance) return false
        }
        return true
    }

    /**
     * Whether one can walk from one place to the other, bending where a straight line comes too near to something: around a corner
     * that both are close to, and through a gap in something thinner than a cell, which has no cell of its own.
     *
     * @param bendCount How many times the line may be parted in two, each part bending again.
     */
    private fun isBentLineClear(ax: Float, ay: Float, bx: Float, by: Float, bendCount: Int): Boolean {
        if (surroundings.isClear(ax, ay, bx, by, layer.fittingRoom, groundStep)) return true
        if (bendCount == 0 || !findBend(ax, ay, bx, by)) return false
        val x = surroundings.placeX
        val y = surroundings.placeY
        return isBentLineClear(ax, ay, x, y, bendCount - 1) && isBentLineClear(x, y, bx, by, bendCount - 1)
    }

    /**
     * Finds the place, left in [surroundings], to go through halfway between two, and returns whether there is one.
     */
    private fun findBend(ax: Float, ay: Float, bx: Float, by: Float): Boolean {
        surroundings.findPlace((ax + bx) / 2, (ay + by) / 2, layer.radius, reach = layer.cellSize / 2, farthestRoom = layer.radius)
        if (surroundings.placeRoom < layer.fittingRoom) return false
        return isAboutInArea(surroundings.placeX, surroundings.placeY) || !(isConfined || (isAboutInArea(ax, ay) && isAboutInArea(bx, by)))
    }

    private fun isAboutInArea(x: Float, y: Float) = area.distanceOutside(x, y) <= CellLayer.toleranceOf(layer.radius)

    /**
     * Adds the places [isBentLineClear] bent the line from one place to the other at, the last one first.
     */
    private fun addBends(path: NavigationPath, ax: Float, ay: Float, bx: Float, by: Float, bendCount: Int) {
        if (bendCount == 0 || surroundings.isClear(ax, ay, bx, by, layer.fittingRoom, groundStep) || !findBend(ax, ay, bx, by)) return
        val x = surroundings.placeX
        val y = surroundings.placeY
        addBends(path, x, y, bx, by, bendCount - 1)
        path.add(x, y)
        addBends(path, ax, ay, x, y, bendCount - 1)
    }

    /**
     * Writes the way found into [path], from cell to cell.
     */
    fun trace(path: NavigationPath) {
        path.clear()
        path.reachesDestination = isEndReached
        path.isComplete = isEndAsNearAsPossible
        path.mayLeadOn = isEndOfSight
        load(bestCell)
        if (isEndReached) path.add(endX, endY) else addNearestToEnd(path)
        var cell = bestCell
        while (true) {
            load(cell)
            val x = cellX
            val y = cellY
            val room = cellRoom
            path.add(x, y)
            val arrival = arrivals[cell]
            if (arrival == NO_ARRIVAL) break
            cell -= STEP_Y[arrival.toInt()] * WINDOW_SIZE + STEP_X[arrival.toInt()]
            load(cell)
            if (room >= layer.fittingRoom && cellRoom >= layer.fittingRoom) addBends(path, cellX, cellY, x, y, bendCount = MAXIMUM_BEND_DEPTH)
        }
        if (startX != fromX || startY != fromY) path.add(fromX, fromY)
        path.reverse()
    }

    /**
     * Adds the nearest place to the end that can be walked straight to from the loaded cell, if it is any nearer than that,
     * going ever smaller steps towards it.
     */
    private fun addNearestToEnd(path: NavigationPath) {
        if (!isEndAsNearAsPossible || cellRoom < layer.fittingRoom) return
        val tolerance = CellLayer.toleranceOf(layer.radius)
        // As near as it goes without touching, so that it isn't held up before the end by what it touches there.
        val room = min(cellRoom, layer.radius) - tolerance / 10
        var x = cellX
        var y = cellY
        var distance = distanceBetween(x, y, endX, endY)
        var step = layer.cellSize
        while (step > tolerance / 4) {
            var nearestX = x
            var nearestY = y
            var nearest = distance
            for (direction in 0 until DIRECTION_COUNT) {
                val nextX = x + STEP_X[direction] * step
                val nextY = y + STEP_Y[direction] * step
                val nextDistance = distanceBetween(nextX, nextY, endX, endY)
                if (nextDistance < nearest && area.isInside(nextX, nextY) && surroundings.isClear(cellX, cellY, nextX, nextY, room, groundStep)) {
                    nearestX = nextX
                    nearestY = nextY
                    nearest = nextDistance
                }
            }
            if (nearest < distance) {
                x = nearestX
                y = nearestY
                distance = nearest
            } else {
                step /= 2
            }
        }
        if (distanceBetween(x, y, cellX, cellY) > tolerance) path.add(x, y)
    }

    companion object {
        const val NOT_OVER = -1
        private const val NONE = -1

        private const val WINDOW_SIZE = 192
        private const val WINDOW_MARGIN = 24
        private const val FARTHEST_IN_WINDOW = WINDOW_SIZE - 2 * WINDOW_MARGIN
        private const val MAXIMUM_RING_COUNT = 24
        private const val END_REACH_IN_CELLS = 1.5f
        private const val ESCAPE_SAMPLE_COUNT = 4

        /**
         * How much more a step inside of something counts than one outside, so that the shortest way out is taken.
         */
        private const val COST_OF_GETTING_OUT = 20f

        /**
         * Each time a line is parted, what it cuts off a round corner is a quarter, which is little enough after these.
         */
        private const val MAXIMUM_BEND_DEPTH = 3

        /**
         * How much more the way left counts than the way behind. A way may be longer than the shortest by as much, which pulling it
         * taut mostly makes up for, and a search looks at a fraction of the cells.
         */
        private const val END_PREFERENCE = 1.1f

        /**
         * How much of the way there counts against a place nearer to an end that can't be reached, so that nobody walks around a lake to
         * stand a step nearer to its middle.
         */
        private const val WAY_SHARE = 0.1f
        private const val NO_ARRIVAL: Byte = -1
        private const val DIRECTION_COUNT = 8
        private val STEP_X = intArrayOf(1, 0, -1, 0, 1, -1, -1, 1)
        private val STEP_Y = intArrayOf(0, 1, 0, -1, 1, 1, -1, -1)
    }
}
