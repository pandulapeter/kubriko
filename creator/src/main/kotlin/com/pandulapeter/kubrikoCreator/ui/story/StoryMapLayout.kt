/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.pandulapeter.kubrikoCreator.context.BeatWays

/**
 * Where everything on the map of a storyline goes, in dp from its top left corner.
 *
 * @param beats Where each beat is, in their order.
 * @param end Where the end of the story is, or null when no beat ends it.
 */
internal data class StoryMapLayout(
    val beats: List<Rect>,
    val end: Rect?,
    val ways: List<StoryMapWay>,
    val size: Size,
)

/**
 * The line from the beat [from] to the beat [to], or to the end of the story when that is null: it goes through [points],
 * arriving at the last one. One from a beat to itself starts and ends at the beat's right side.
 */
internal data class StoryMapWay(
    val from: Int,
    val to: Int?,
    val points: List<Offset>,
)

/**
 * Lays out the [beats] of a storyline from the top down: each is below those that lead to it, the end is below them all, a
 * way back goes up, and a beat never reached is below the one before it, as if that led there.
 */
internal fun storyMapLayoutOf(beats: List<BeatWays>): StoryMapLayout {
    if (beats.isEmpty()) return StoryMapLayout(emptyList(), end = null, ways = emptyList(), size = Size.Zero)
    val end = beats.size.takeIf { beats.any { it.canEndStory } }
    val layers = layersOf(beats)
    if (end != null) layers += layers.max() + 1
    val spots = layers.indices.mapTo(ArrayList()) { index -> MapSpot(layer = layers[index], size = if (index == end) END_SIZE else BEAT_SIZE) }
    val lines = beats.flatMapIndexed { from, beat -> (beat.nextBeats + listOfNotNull(end?.takeIf { beat.canEndStory })).map { from to it } }
        .filter { (from, to) -> from != to }
        .map { (from, to) -> lineBetween(from, to, spots) }
    val rows = spots.groupBy { it.layer }.toSortedMap().values.map { it.toMutableList() }
    putInOrder(rows)
    placeAcross(rows)
    val left = spots.minOf { it.x - it.size.width / 2 } - MARGIN
    spots.forEach { it.x -= left }
    val loops = beats.indices.filter { it in beats[it].nextBeats }
    val right = spots.maxOf { it.x + it.size.width / 2 }
    return StoryMapLayout(
        beats = beats.indices.map { spots[it].bounds },
        end = end?.let { spots[it].bounds },
        ways = lines.map { it.wayTo(end) } + loops.map { loopAt(it, spots[it].bounds) },
        size = Size(right + MARGIN, rows.size * (BEAT_SIZE.height + LAYER_GAP) - LAYER_GAP + 2 * MARGIN),
    )
}

/**
 * A place in one of the rows of the map: a beat's, the end's, or that of a line passing the row on its way further.
 *
 * @param x Where its middle is.
 */
private class MapSpot(
    val layer: Int,
    val size: Size,
) {
    var x = 0f
    val stepsAbove = ArrayList<MapStep>()
    val stepsBelow = ArrayList<MapStep>()
    val top = MARGIN + layer * (BEAT_SIZE.height + LAYER_GAP)
    val bounds: Rect get() = Rect(Offset(x - size.width / 2, top), size)

    /**
     * Where [step] starts at the bottom of this, those going down spread along it in the order of what they lead to.
     */
    fun startOf(step: MapStep) = Offset(x + shiftOf(step, stepsBelow.sortedBy { it.lower.x }), top + size.height)

    /**
     * Where [step] ends at the top of this, as [startOf] does.
     */
    fun endOf(step: MapStep) = Offset(x + shiftOf(step, stepsAbove.sortedBy { it.upper.x }), top)

    private fun shiftOf(step: MapStep, steps: List<MapStep>) = (steps.indexOf(step) - (steps.size - 1) / 2f) * minOf(LINE_GAP, size.width / (steps.size + 1))
}

/**
 * The part of a line between two rows below each other. Two lines between the same beats, one there and one back, have one each.
 */
private class MapStep(
    val upper: MapSpot,
    val lower: MapSpot,
)

/**
 * The line from the beat at [from] to what is at [to], through [steps] from its upper end to its lower one.
 */
private class MapLine(
    val from: Int,
    val to: Int,
    val steps: List<MapStep>,
    val isBack: Boolean,
) {
    fun wayTo(end: Int?): StoryMapWay {
        val points = steps.flatMap { listOf(it.upper.startOf(it), it.lower.endOf(it)) }
        return StoryMapWay(from = from, to = to.takeIf { it != end }, points = if (isBack) points.reversed() else points)
    }
}

/**
 * The line between the spots at [from] and [to], adding one to [spots] in every row it passes.
 */
private fun lineBetween(from: Int, to: Int, spots: MutableList<MapSpot>): MapLine {
    val isBack = spots[to].layer < spots[from].layer
    val upper = spots[if (isBack) to else from]
    val lower = spots[if (isBack) from else to]
    val passed = (upper.layer + 1 until lower.layer).map { MapSpot(it, PASSING_SIZE) }
    val steps = (listOf(upper) + passed + lower).zipWithNext(::MapStep)
    steps.forEach { step ->
        step.upper.stepsBelow += step
        step.lower.stepsAbove += step
    }
    spots += passed
    return MapLine(from, to, steps, isBack)
}

/**
 * The row of each of [beats]: one below the lowest of those leading to it, ways back not counted.
 */
private fun layersOf(beats: List<BeatWays>): MutableList<Int> {
    val next = beats.mapIndexed { index, beat -> if (index < beats.lastIndex && !beats[index + 1].isReached) (beat.nextBeats + (index + 1)).distinct() else beat.nextBeats }
    val forward = List(beats.size) { ArrayList<Int>() }
    val fromLastToFirst = ArrayList<Int>()
    val isOpen = BooleanArray(beats.size) { true }
    val isOnTheWay = BooleanArray(beats.size)
    // A walk without recursion, since a story may be longer than the stack is deep.
    val path = ArrayDeque(listOf(0 to next[0].iterator()))
    isOpen[0] = false
    isOnTheWay[0] = true
    while (path.isNotEmpty()) {
        val (index, rest) = path.last()
        if (!rest.hasNext()) {
            path.removeLast()
            isOnTheWay[index] = false
            fromLastToFirst += index
            continue
        }
        val target = rest.next()
        if (isOnTheWay[target]) continue
        forward[index] += target
        if (isOpen[target]) {
            isOpen[target] = false
            isOnTheWay[target] = true
            path.addLast(target to next[target].iterator())
        }
    }
    val layers = MutableList(beats.size) { 0 }
    fromLastToFirst.asReversed().forEach { index -> forward[index].forEach { layers[it] = maxOf(layers[it], layers[index] + 1) } }
    return layers
}

/**
 * Sorts each of [rows] by what its spots are connected to in the rows beside it, a few times down and up, so that few
 * lines cross.
 */
private fun putInOrder(rows: List<MutableList<MapSpot>>) {
    rows.forEach(::number)
    repeat(ORDERING_ROUNDS) {
        rows.forEach { row -> row.sortByNeighbors { spot -> spot.stepsAbove.map { it.upper } } }
        rows.asReversed().forEach { row -> row.sortByNeighbors { spot -> spot.stepsBelow.map { it.lower } } }
    }
}

private fun number(row: List<MapSpot>) = row.forEachIndexed { index, spot -> spot.x = index.toFloat() }

private fun MutableList<MapSpot>.sortByNeighbors(neighborsOf: (MapSpot) -> List<MapSpot>) {
    val places = associateWith { spot -> neighborsOf(spot).ifEmpty { listOf(spot) }.map { it.x }.average() }
    sortBy { places.getValue(it) }
    number(this)
}

/**
 * Moves the spots of [rows] towards the middle of what they are connected to, keeping their order and their distance.
 */
private fun placeAcross(rows: List<List<MapSpot>>) {
    rows.forEach { row -> row.forEach { it.x = 0f } }
    repeat(PLACING_ROUNDS) {
        rows.forEach { row -> row.moveTowards { spot -> spot.stepsAbove.map { it.upper } } }
        rows.asReversed().forEach { row -> row.moveTowards { spot -> spot.stepsBelow.map { it.lower } } }
    }
}

private fun List<MapSpot>.moveTowards(neighborsOf: (MapSpot) -> List<MapSpot>) {
    val wanted = map { spot -> neighborsOf(spot).ifEmpty { listOf(spot) }.map { it.x }.average().toFloat() }
    val pushedRight = wanted.toFloatArray()
    val pushedLeft = wanted.toFloatArray()
    for (index in 1..lastIndex) pushedRight[index] = maxOf(wanted[index], pushedRight[index - 1] + distanceBetween(this[index - 1], this[index]))
    for (index in lastIndex - 1 downTo 0) pushedLeft[index] = minOf(wanted[index], pushedLeft[index + 1] - distanceBetween(this[index], this[index + 1]))
    forEachIndexed { index, spot -> spot.x = (pushedRight[index] + pushedLeft[index]) / 2 }
}

private fun distanceBetween(left: MapSpot, right: MapSpot) = (left.size.width + right.size.width) / 2 + SPOT_GAP

private fun loopAt(index: Int, beat: Rect) = StoryMapWay(
    from = index,
    to = index,
    points = listOf(Offset(beat.right, beat.center.y - beat.height / 4), Offset(beat.right, beat.center.y + beat.height / 4)),
)

private val BEAT_SIZE = Size(168f, 40f)
private val END_SIZE = Size(120f, 28f)
private val PASSING_SIZE = Size(8f, BEAT_SIZE.height)
private const val LAYER_GAP = 36f
private const val SPOT_GAP = 32f
private const val LINE_GAP = 20f
private const val MARGIN = 32f
private const val ORDERING_ROUNDS = 4
private const val PLACING_ROUNDS = 8
