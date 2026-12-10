/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime

import androidx.compose.ui.geometry.Offset
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.Scale
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ActorFrameTest {
    private val body = BoxBody(
        initialPosition = SceneOffset(100f.sceneUnit, 50f.sceneUnit),
        initialSize = SceneSize(40f.sceneUnit, 20f.sceneUnit),
        initialPivot = SceneOffset(10f.sceneUnit, 5f.sceneUnit),
        initialScale = Scale(2f, 1.5f),
        initialRotation = (PI / 6).toFloat().rad,
    )
    private val frame = ActorFrame.of(body)

    @Test
    fun theCornersAreWhereKubrikoPutsTheBox() {
        val box = body.axisAlignedBoundingBox
        val corners = listOf(FrameHandle.TOP_LEFT, FrameHandle.TOP_RIGHT, FrameHandle.BOTTOM_RIGHT, FrameHandle.BOTTOM_LEFT).map(frame::pointOf)
        assertNear(box.min.x.raw, corners.minOf { it.x })
        assertNear(box.min.y.raw, corners.minOf { it.y })
        assertNear(box.max.x.raw, corners.maxOf { it.x })
        assertNear(box.max.y.raw, corners.maxOf { it.y })
        assertNear(Offset(100f, 50f), frame.toScene(Offset(10f, 5f)))
    }

    @Test
    fun aPointOfTheSceneGoesBackToWhereItIsInTheBox() {
        val inBox = Offset(33f, 7f)
        assertNear(inBox, frame.toBox(frame.toScene(inBox)))
    }

    @Test
    fun theBoxContainsItsOwnPointsAndNotTheEmptyCornersOfItsBounds() {
        val box = body.axisAlignedBoundingBox
        assertTrue(frame.contains(frame.toScene(Offset(20f, 10f))))
        assertTrue(frame.contains(frame.toScene(Offset(39.9f, 19.9f))))
        assertFalse(frame.contains(frame.toScene(Offset(41f, 10f))))
        assertFalse(frame.contains(frame.toScene(Offset(20f, -1f))))
        assertFalse(frame.contains(Offset(box.min.x.raw + 0.5f, box.min.y.raw + 0.5f)))
        assertFalse(frame.contains(Offset(box.max.x.raw - 0.5f, box.max.y.raw - 0.5f)))
        assertTrue(frame.copy(scaleHorizontal = -2f).contains(frame.copy(scaleHorizontal = -2f).toScene(Offset(20f, 10f))))
        assertFalse(frame.copy(scaleVertical = 0f).contains(frame.position))
    }

    @Test
    fun resizingKeepsTheOppositeEdgeWhereItIsAndThePivotInProportion() {
        val left = frame.pointOf(FrameHandle.LEFT)
        val resized = frame.resized(FrameHandle.RIGHT, frame.toScene(Offset(60f, 3f)))
        assertNear(Offset(60f, 20f), resized.size)
        assertNear(Offset(15f, 5f), resized.pivot)
        assertNear(left, resized.pointOf(FrameHandle.LEFT))
        assertNear(frame.pointOf(FrameHandle.TOP_LEFT), resized.pointOf(FrameHandle.TOP_LEFT))
    }

    @Test
    fun aCornerDraggedPastItsOppositeOneLeavesTheSmallestBoxThere() {
        val bottomRight = frame.pointOf(FrameHandle.BOTTOM_RIGHT)
        val resized = frame.resized(FrameHandle.TOP_LEFT, frame.toScene(Offset(80f, 80f)))
        assertNear(Offset(ActorFrame.MINIMUM_SIZE, ActorFrame.MINIMUM_SIZE), resized.size)
        assertNear(bottomRight, resized.pointOf(FrameHandle.BOTTOM_RIGHT))
    }

    @Test
    fun aCornerCanKeepItsProportions() {
        val resized = frame.resized(FrameHandle.BOTTOM_RIGHT, frame.toScene(Offset(80f, 25f)), keepsProportions = true)
        assertNear(Offset(80f, 40f), resized.size)
    }

    @Test
    fun snappingRoundsOnlyTheEdgesTheHandleMoves() {
        val resized = frame.resized(FrameHandle.BOTTOM, frame.toScene(Offset(3f, 27f)), snap = { (it / 8f).toInt() * 8f })
        assertNear(Offset(40f, 40f / 1.5f), resized.size)
    }

    @Test
    fun aRotatedBoxsSidesSnapToTheLengthTheSceneShowsThem() {
        val grid = { value: Float -> Math.round(value / 16f) * 16f }
        val resized = frame.resized(FrameHandle.BOTTOM_RIGHT, frame.toScene(Offset(27f, 27f)), snap = grid)
        assertNear(Offset(24f, 32f), resized.size)
        val mirrored = frame.copy(scaleHorizontal = -2f)
        assertNear(24f, mirrored.resized(FrameHandle.RIGHT, mirrored.toScene(Offset(27f, 3f)), snap = grid).size.x)
    }

    @Test
    fun aBoxTurnedByQuarterTurnsLandsItsDraggedCornerOnTheGrid() {
        val grid = { value: Float -> Math.round(value / 16f) * 16f }
        listOf(PI / 2, PI, 3 * PI / 2, 2 * PI).forEach { rotation ->
            val turned = ActorFrame(position = Offset(5f, 5f), size = Offset(10f, 30f), pivot = Offset(5f, 15f), scaleHorizontal = 1.5f, rotation = rotation.toFloat())
            val pointer = turned.toScene(Offset(13f, 37f))
            val snapped = turned.resized(FrameHandle.BOTTOM_RIGHT, pointer, snap = grid)
            assertNear(Offset(grid(pointer.x), grid(pointer.y)), snapped.pointOf(FrameHandle.BOTTOM_RIGHT))
        }
    }

    @Test
    fun anUnrotatedBoxsDraggedCornerLandsOnTheGridAndKeepsItsProportionsWithShift() {
        val unrotated = ActorFrame(position = Offset(5f, 5f), size = Offset(10f, 30f), pivot = Offset(5f, 15f))
        val grid = { value: Float -> Math.round(value / 16f) * 16f }
        val snapped = unrotated.resized(FrameHandle.BOTTOM_RIGHT, Offset(29f, 35f), snap = grid)
        assertNear(Offset(32f, 32f), snapped.pointOf(FrameHandle.BOTTOM_RIGHT))
        val proportional = unrotated.resized(FrameHandle.BOTTOM_RIGHT, Offset(14f, 33f), keepsProportions = true, snap = grid)
        assertNear(1f / 3f, proportional.size.x / proportional.size.y)
    }

    @Test
    fun aRotatedBoxKeepingItsProportionsSnapsOnlyItsLeadingSide() {
        val tall = frame.copy(size = Offset(10f, 30f), pivot = Offset(5f, 15f))
        val resized = tall.resized(FrameHandle.BOTTOM_RIGHT, tall.toScene(Offset(13f, 39f)), keepsProportions = true, snap = { Math.round(it / 16f) * 16f })
        assertNear(Offset(16f, 48f), resized.size)
    }

    @Test
    fun rotatingTurnsAroundThePivotAndCanGoInSteps() {
        val pivot = frame.position
        val rotated = frame.rotated(pivot + Offset(10f, 0f), pivot + Offset(0f, 10f))
        assertNear((PI / 6 + PI / 2).toFloat(), rotated.rotation)
        assertEquals(frame.position, rotated.position)
        val stepped = frame.rotated(pivot + Offset(10f, 0f), pivot + Offset(10f, 1f), stepInDegrees = 15f)
        assertEquals(30f, ActorFrame.degreesOf(stepped.rotation))
    }

    @Test
    fun appliedToABodyItGivesItEveryValue() {
        val other = BoxBody()
        frame.resized(FrameHandle.TOP, frame.toScene(Offset(0f, -10f))).applyTo(other)
        val read = ActorFrame.of(other)
        assertNear(Offset(40f, 30f), read.size)
        assertNear(frame.pointOf(FrameHandle.BOTTOM_LEFT), read.pointOf(FrameHandle.BOTTOM_LEFT))
    }

    @Test
    fun aBoxScaledToNothingCantBeTurnedBack() {
        assertTrue(frame.isInvertible)
        assertFalse(frame.copy(scaleHorizontal = 0f).isInvertible)
        assertFalse(frame.copy(size = Offset(0f, 3f)).isInvertible)
    }

    @Test
    fun aTurnedBoxMeetsARectangleOnlyWhereTheBoxItselfIs() {
        val diamond = ActorFrame(position = Offset.Zero, size = Offset(20f, 20f), pivot = Offset(10f, 10f), rotation = (PI / 4).toFloat())
        assertTrue(diamond.intersects(6f, 6f, 30f, 30f))
        assertFalse(diamond.intersects(11f, 11f, 30f, 30f), "The rectangle is in the empty corner of the box's bounds.")
        assertTrue(diamond.intersects(-1f, -1f, 1f, 1f), "The rectangle is inside the box.")
        assertTrue(diamond.intersects(-50f, -50f, 50f, 50f), "The box is inside the rectangle.")
        assertTrue(diamond.intersects(13f, -30f, 30f, 30f), "Only the box's corner reaches into the rectangle.")
        assertFalse(diamond.intersects(15f, -30f, 30f, 30f))
        assertFalse(diamond.copy(scaleVertical = 0f).intersects(-50f, -50f, 50f, 50f))
        val wide = ActorFrame(position = Offset(100f, 0f), size = Offset(10f, 10f), pivot = Offset(5f, 5f), scaleHorizontal = -4f, rotation = (PI / 2).toFloat())
        assertTrue(wide.intersects(90f, 15f, 110f, 30f), "A scaled box reaches as far as it is drawn, mirrored or not.")
        assertFalse(wide.intersects(106f, -30f, 120f, 30f))
    }

    @Test
    fun degreesAreBetweenZeroAndAFullTurn() {
        assertEquals(0f, ActorFrame.degreesOf((2 * PI).toFloat()))
        assertEquals(270f, ActorFrame.degreesOf((-PI / 2).toFloat()))
    }

    private fun assertNear(expected: Float, actual: Float) = assertEquals(expected, actual, absoluteTolerance = 0.01f)

    private fun assertNear(expected: Offset, actual: Offset) {
        assertNear(expected.x, actual.x)
        assertNear(expected.y, actual.y)
    }
}
