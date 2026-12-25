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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StoryMapLayoutTest {

    /**
     * The beats of a storyline, each going on with those of its indexes in [nextBeats].
     */
    private fun story(vararg nextBeats: List<Int>, ends: Set<Int> = emptySet(), unreached: Set<Int> = emptySet()) = nextBeats.mapIndexed { index, next ->
        BeatWays("Beat$index", eventIndex = index, nextBeats = next, canEndStory = index in ends, isReached = index !in unreached)
    }

    private fun StoryMapLayout.way(from: Int, to: Int?) = ways.single { it.from == from && it.to == to }.points

    private fun StoryMapLayout.assertNothingOverlaps() {
        val everything = beats + listOfNotNull(end)
        everything.forEachIndexed { index, bounds ->
            everything.drop(index + 1).forEach { assertFalse(bounds.overlaps(it), "$bounds is over $it") }
            assertTrue(bounds.left >= 0f && bounds.top >= 0f && bounds.right <= size.width && bounds.bottom <= size.height, "$bounds is outside $size")
        }
    }

    @Test
    fun beatsAfterEachOtherAreInOneColumnWithTheEndBelowThem() {
        val layout = storyMapLayoutOf(story(listOf(1), emptyList(), ends = setOf(1)))
        assertEquals(listOf(Rect(32f, 32f, 200f, 72f), Rect(32f, 108f, 200f, 148f)), layout.beats)
        assertEquals(Rect(56f, 184f, 176f, 212f), layout.end)
        assertEquals(
            listOf(StoryMapWay(from = 0, to = 1, points = listOf(Offset(116f, 72f), Offset(116f, 108f))), StoryMapWay(from = 1, to = null, points = listOf(Offset(116f, 148f), Offset(116f, 184f)))),
            layout.ways,
        )
        assertEquals(Size(232f, 256f), layout.size)
    }

    @Test
    fun aStorylineWithoutBeatsHasAnEmptyMapAndOneThatNeverEndsHasNoEnd() {
        assertEquals(StoryMapLayout(emptyList(), end = null, ways = emptyList(), size = Size.Zero), storyMapLayoutOf(emptyList()))
        assertNull(storyMapLayoutOf(story(emptyList())).end)
    }

    @Test
    fun branchesAreBesideEachOtherAndMeetAgainBelow() {
        val layout = storyMapLayoutOf(story(listOf(1, 2), listOf(3), listOf(3), emptyList(), ends = setOf(3)))
        val (opening, left, right, closing) = layout.beats
        assertEquals(left.top, right.top)
        assertTrue(left.right < right.left)
        assertTrue(opening.bottom < left.top && left.bottom < closing.top)
        assertEquals(opening.center.x, closing.center.x, absoluteTolerance = 1f)
        assertTrue(layout.way(0, 1).first().x < layout.way(0, 2).first().x, "The lines leave the beat in the order of where they go.")
        layout.assertNothingOverlaps()
    }

    @Test
    fun aLineToABeatFurtherDownPassesTheOnesBetween() {
        val layout = storyMapLayoutOf(story(listOf(1, 3), listOf(2), listOf(3), emptyList()))
        val passing = layout.way(0, 3)
        assertEquals(6, passing.size)
        layout.beats.subList(1, 3).forEach { between ->
            assertTrue(passing.none { it.x in between.left..between.right && it.y in between.top..between.bottom }, "$passing goes through $between")
        }
        assertEquals(layout.beats[3].top, passing.last().y)
        layout.assertNothingOverlaps()
    }

    @Test
    fun aWayBackGoesUpBesideTheWayThere() {
        val layout = storyMapLayoutOf(story(listOf(1), listOf(0, 2), emptyList()))
        val there = layout.way(0, 1)
        val back = layout.way(1, 0)
        assertEquals(layout.beats[1].top, back.first().y)
        assertEquals(layout.beats[0].bottom, back.last().y)
        assertTrue(there.first().x != back.last().x && there.last().x != back.first().x)
        assertTrue(layout.beats[1].top < layout.beats[2].top)
    }

    @Test
    fun aBeatGoingOnWithItselfLoopsAtItsSide() {
        val layout = storyMapLayoutOf(story(listOf(0, 1), emptyList()))
        val loop = layout.way(0, 0)
        assertTrue(loop.all { it.x == layout.beats[0].right })
        assertTrue(loop.first().y < loop.last().y)
    }

    @Test
    fun aBeatNeverReachedIsBelowTheOneBeforeIt() {
        val layout = storyMapLayoutOf(story(listOf(2), listOf(2), emptyList(), ends = setOf(2), unreached = setOf(1)))
        val (first, unreached, last) = layout.beats
        assertTrue(first.bottom < unreached.top && unreached.bottom < last.top)
        assertTrue(layout.ways.none { it.to == 1 }, "No line leads to it.")
        layout.assertNothingOverlaps()
    }

    @Test
    fun everyBeatHasAPlaceHoweverTheStoryGoesOn() {
        layoutsOfEveryKind().forEach { layout ->
            layout.assertNothingOverlaps()
            layout.ways.forEach { way ->
                if (way.to == null) assertEquals(layout.end?.top, way.points.last().y)
                assertTrue(way.points.all { it.x in 0f..layout.size.width && it.y in 0f..layout.size.height })
            }
        }
    }

    private fun layoutsOfEveryKind() = listOf(
        story(listOf(2), listOf(1), listOf(0), unreached = setOf(1)),
        story(listOf(2), emptyList(), listOf(1), ends = setOf(1)),
        story(emptyList(), listOf(0), listOf(1, 0), ends = setOf(0), unreached = setOf(1, 2)),
        story(listOf(1, 2, 3, 4), listOf(5), listOf(5), listOf(0), listOf(1, 5), emptyList(), ends = setOf(1, 3, 5)),
    ).map(::storyMapLayoutOf)

    @Test
    fun aStoryOfThousandsOfBeatsIsLaidOut() {
        val count = 3_000
        val layout = storyMapLayoutOf(List(count) { index -> BeatWays("Beat$index", index, listOfNotNull((index + 1).takeIf { it < count }), canEndStory = index == count - 1, isReached = true) })
        assertEquals(count, layout.beats.map { it.top }.distinct().size)
    }
}
