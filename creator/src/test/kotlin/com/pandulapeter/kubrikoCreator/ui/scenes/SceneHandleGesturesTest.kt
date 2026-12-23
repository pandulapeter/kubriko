/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.serialization.SerializationManager
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorFrame
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorTypeLook
import com.pandulapeter.kubrikoCreator.sceneRuntime.FrameHandle
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlinx.coroutines.runBlocking
import kotlin.math.PI
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What dragging the handles of the selected Actor does to it, seen on the screen, whatever its box is like and however far
 * the Scene is zoomed.
 */
@OptIn(ExperimentalTestApi::class)
class SceneHandleGesturesTest {
    private val view = SceneView(
        object : CreatorEntryPoint {
            override fun createSerializationManager(): SerializationManager<EditableMetadata<*>, Editable<*>> = EditableMetadata.newSerializationManagerInstance()
        },
    )
    private val transforms = mutableListOf<Pair<FrameHandle, ActorFrame>>()
    private val moves = mutableListOf<ActorMove>()
    private val metrics = HandleMetrics(size = 8f, reach = 8f, rotateDistance = 24f, strokeWidth = 1f)
    private val focusRequester = FocusRequester()
    private val gestures = SceneCanvasGestures(view, focusRequester) {
        SceneCanvasGestures.Callbacks(
            selectedIds = listOf("ball"),
            canDrag = { true },
            handleMetrics = metrics,
            grid = SceneGrid(16f, isSnappingByDefault = false),
            isSnapping = false,
            onSelectionChange = {},
            onMove = { moves += it },
            onTransform = { _, handle, after -> transforms += handle to after },
            onDragged = {},
            onContextMenu = { _, _ -> },
        )
    }
    private val upright = ActorFrame(position = Offset(10f, -5f), size = Offset(60f, 40f), pivot = Offset(30f, 20f))
    private val frames = mapOf(
        "upright" to upright,
        "turned" to upright.copy(rotation = (PI / 6).toFloat()),
        "scaled around a pivot of its own" to upright.copy(pivot = Offset(15f, 30f), scaleHorizontal = 1.5f, scaleVertical = 0.75f),
        "mirrored, scaled, and turned" to upright.copy(pivot = Offset(10f, 10f), scaleHorizontal = -1.25f, scaleVertical = 1.5f, rotation = 4f),
    )

    @AfterTest
    fun tearDown() = view.dispose()

    private fun showCanvas(block: ComposeUiTest.() -> Unit) = uiTest(width = SIZE, height = SIZE) {
        view.viewportManager.setHeadlessSize(Size(SIZE.toFloat(), SIZE.toFloat()))
        runBlocking { view.load(listOf(SceneActorEntry("Ball", SceneDocument.blockBuiltState(0f, 0f, 60f, 60f), "ball")), mapOf("Ball" to ActorTypeLook(ActorShape.RECTANGLE, color = 0xFF3366CC, width = 60f, height = 60f))) }
        showing { Box(Modifier.size(SIZE.dp).testTag(CANVAS).focusRequester(focusRequester).focusable().then(gestures.modifier)) }
        block()
    }

    private fun ComposeUiTest.drag(from: Offset, to: Offset) {
        onNodeWithTag(CANVAS).performMouseInput {
            moveTo(from)
            press()
            moveTo(to)
            release()
        }
        waitForIdle()
    }

    /**
     * Drags [handle] of an Actor with [frame] to where [to] says, from where it is on the screen, returning the frame that
     * was reported.
     */
    private fun ComposeUiTest.dragHandle(frame: ActorFrame, handle: FrameHandle, case: String, to: (Offset) -> Offset): ActorFrame {
        frame.applyTo(view.actorOf("ball")!!.body as BoxBody)
        transforms.clear()
        val from = screenPointOf(frame, handle, metrics, gestures::toScreen)
        drag(from, to(from))
        assertEquals(listOf(handle), transforms.map { it.first }, case)
        return transforms.single().second
    }

    private fun forEachFrameAndZoom(check: (frame: ActorFrame, case: String) -> Unit) = listOf(0.75f, 1f, 4f).forEach { zoom ->
        view.viewportManager.setScaleFactor(zoom)
        frames.forEach { (name, frame) -> check(frame, "$name at $zoom") }
    }

    private fun assertNear(expected: Offset, actual: Offset, case: String) = assertEquals(0f, (expected - actual).getDistance(), absoluteTolerance = 1f, case)

    @Test
    fun aDraggedSideOrCornerFollowsThePointerWhileTheOppositeOneStays() = showCanvas {
        forEachFrameAndZoom { frame, name ->
            val middle = gestures.toScreen(frame.toScene(Offset(frame.size.x / 2, frame.size.y / 2)))
            (FrameHandle.entries - FrameHandle.ROTATE).forEach { handle ->
                val case = "$name, $handle"
                val opposite = FrameHandle.entries.first { it != FrameHandle.ROTATE && it.fractionX == 1f - handle.fractionX && it.fractionY == 1f - handle.fractionY }
                fun outwards(from: Offset) = from + (from - middle) / (from - middle).getDistance() * DRAG_DISTANCE
                val after = dragHandle(frame, handle, case, ::outwards)
                assertNear(outwards(gestures.toScreen(frame.pointOf(handle))), gestures.toScreen(after.pointOf(handle)), case)
                assertNear(gestures.toScreen(frame.pointOf(opposite)), gestures.toScreen(after.pointOf(opposite)), "$case: the opposite one")
                assertEquals(ActorFrame.degreesOf(frame.rotation), ActorFrame.degreesOf(after.rotation), absoluteTolerance = 0.01f, case)
            }
        }
    }

    @Test
    fun theRotatingHandleTurnsTheBoxAroundItsPivotAsFarAsThePointerGoesAroundIt() = showCanvas {
        forEachFrameAndZoom { frame, case ->
            val pivot = gestures.toScreen(frame.position)
            val after = dragHandle(frame, FrameHandle.ROTATE, case) { from -> pivot + Offset(-(from - pivot).y, (from - pivot).x) }
            assertEquals(frame.copy(rotation = after.rotation), after, case)
            val turn = ActorFrame.degreesOf(after.rotation - frame.rotation)
            assertEquals(90f, turn, absoluteTolerance = 0.5f, case)
        }
    }

    @Test
    fun aSelectedActorTooSmallOnTheScreenForItsHandlesIsStillMovedAndResizedFromOutsideIt() = showCanvas {
        view.viewportManager.setScaleFactor(0.2f)
        val middle = Offset(SIZE / 2f, SIZE / 2f)
        drag(middle, middle + Offset(DRAG_DISTANCE, 0f))
        assertEquals(emptyList(), transforms)
        val move = moves.single()
        assertEquals("ball", move.actorId)
        assertEquals(200f, move.x, absoluteTolerance = 0.11f)
        assertEquals(0f, move.y, absoluteTolerance = 0.11f)
        moves.clear()
        ActorFrame(position = Offset.Zero, size = Offset(60f, 60f), pivot = Offset(30f, 30f)).applyTo(view.actorOf("ball")!!.body as BoxBody)
        drag(middle + Offset(9f, 0f), middle + Offset(9f + DRAG_DISTANCE, 0f))
        assertEquals(emptyList(), moves)
        assertEquals(FrameHandle.RIGHT, transforms.single().first)
    }

    private companion object {
        const val CANVAS = "canvas"
        const val SIZE = 1_000
        const val DRAG_DISTANCE = 40f
    }
}
