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
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.serialization.SerializationManager
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorTypeLook
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SceneCanvasGesturesTest {
    private val view = SceneView(
        object : CreatorEntryPoint {
            override fun createSerializationManager(): SerializationManager<EditableMetadata<*>, Editable<*>> = EditableMetadata.newSerializationManagerInstance()
        },
    )

    @AfterTest
    fun tearDown() = view.dispose()

    @Test
    fun aHeldArrowKeysMoveGoesWhereItStartedEvenIfTheCanvasShowsAnotherSceneByThen() {
        val ball = SceneActorEntry("Ball", SceneDocument.blockBuiltState(10f, 20f, 30f, 30f), "ball")
        runBlocking { view.load(listOf(ball), mapOf("Ball" to ActorTypeLook(ActorShape.RECTANGLE, color = 0xFF3366CC, width = 30f, height = 30f))) }
        val first = mutableListOf<List<ActorMove>>()
        val second = mutableListOf<List<ActorMove>>()
        var callbacks = callbacks(onMove = { first += it })
        val gestures = SceneCanvasGestures(view, FocusRequester()) { callbacks }
        assertEquals(true, gestures.nudge(1f, 0f))
        assertEquals(true, gestures.nudge(1f, 0f))
        callbacks = callbacks(onMove = { second += it })
        gestures.commitNudge()
        assertEquals(listOf(listOf(ActorMove("ball", 12f, 20f))), first)
        assertEquals(emptyList(), second)
    }

    @Test
    fun whatAHeldArrowKeyMovesIsDrawnAgainOnceTheSceneIsLoadedAgain() {
        val ball = SceneActorEntry("Ball", SceneDocument.blockBuiltState(10f, 20f, 30f, 30f), "ball")
        runBlocking { view.load(listOf(ball), mapOf("Ball" to ActorTypeLook(ActorShape.RECTANGLE, color = 0xFF3366CC, width = 30f, height = 30f))) }
        var drags = 0
        val gestures = SceneCanvasGestures(view, FocusRequester()) { callbacks(onMove = {}, onDragged = { drags++ }) }
        gestures.onLoaded()
        assertEquals(0, drags, "nothing is moved")
        gestures.nudge(5f, 0f)
        gestures.onLoaded()
        assertEquals(2, drags)
    }

    @Test
    fun aHeldArrowKeyReadsWhereTheActorsAreOnceUntilTheSceneIsLoadedAgain() {
        val look = mapOf("Ball" to ActorTypeLook(ActorShape.RECTANGLE, color = 0xFF3366CC, width = 30f, height = 30f))
        fun balls(x: Float) = (1..3).map { SceneActorEntry("Ball", SceneDocument.blockBuiltState(x, 20f * it, 30f, 30f), "ball$it") }
        runBlocking { view.load(balls(10f), look) }
        var reads = 0
        val moves = mutableListOf<List<ActorMove>>()
        val callbacks = callbacks(onMove = { moves += it }, selectedIds = listOf("ball1", "ball2", "ball3"))
        val gestures = SceneCanvasGestures(view, FocusRequester(), savedPositionOf = { state -> SceneDocument.positionOf(state).also { reads++ } }) { callbacks }
        repeat(30) { gestures.nudge(1f, 0f) }
        assertEquals(3, reads)
        runBlocking { view.load(balls(100f), look) }
        gestures.onLoaded()
        assertEquals(6, reads)
        assertEquals(130f, view.actorOf("ball1")!!.body.position.x.raw)
        repeat(30) { gestures.nudge(1f, 0f) }
        assertEquals(6, reads)
        gestures.commitNudge()
        assertEquals(listOf((1..3).map { ActorMove("ball$it", 160f, 20f * it) }), moves)
    }

    @Test
    fun theArrowKeysStepAlongTheGridWhileSnappingIsOn() {
        val ball = SceneActorEntry("Ball", SceneDocument.blockBuiltState(10f, 20f, 30f, 30f), "ball")
        runBlocking { view.load(listOf(ball), mapOf("Ball" to ActorTypeLook(ActorShape.RECTANGLE, color = 0xFF3366CC, width = 30f, height = 30f))) }
        val moves = mutableListOf<List<ActorMove>>()
        val gestures = SceneCanvasGestures(view, FocusRequester()) { callbacks(onMove = { moves += it }, isSnapping = true) }
        gestures.nudge(16f, 0f)
        gestures.nudge(16f, 0f)
        gestures.commitNudge()
        gestures.nudge(0f, -16f)
        gestures.commitNudge()
        assertEquals(listOf(listOf(ActorMove("ball", 32f, 20f)), listOf(ActorMove("ball", 10f, 16f))), moves)
        assertEquals(48f, SceneGrid(16f, isSnappingByDefault = true).stepped(32f, 16f), "from a line, a whole step")
        assertEquals(-16f, SceneGrid(16f, isSnappingByDefault = true).stepped(-3f, -16f))
    }

    @Test
    fun zoomingKeepsTheScenePointUnderThePointerWhereItIs() {
        view.viewportManager.setHeadlessSize(Size(800f, 600f))
        val gestures = SceneCanvasGestures(view, FocusRequester()) { callbacks(onMove = {}) }
        val pointer = Offset(650f, 120f)
        val before = view.toScene(pointer)
        gestures.zoomAt(pointer, 2f)
        val after = view.toScene(pointer)
        assertEquals(2f, view.viewportManager.rawScaleFactor.value.horizontal, 0.001f)
        assertEquals(before.x.raw, after.x.raw, 0.01f)
        assertEquals(before.y.raw, after.y.raw, 0.01f)
    }

    @Test
    fun aSecondaryClickReportsTheMenuWithTheActorUnderIt() = uiTest(width = 400, height = 300) {
        val menus = showCanvasWithABallInItsMiddle()
        onNodeWithTag(CANVAS).performMouseInput { rightClick(Offset(205f, 155f)) }
        onNodeWithTag(CANVAS).performMouseInput { rightClick(Offset(40f, 50f)) }
        onNodeWithTag(CANVAS).performMouseInput {
            moveTo(Offset(40f, 50f))
            press(MouseButton.Tertiary)
            release(MouseButton.Tertiary)
        }
        waitForIdle()
        assertEquals(listOf(Offset(205f, 155f) to "ball", Offset(40f, 50f) to null), menus)
    }

    @Test
    fun aSecondaryDragPansWithoutAMenu() = uiTest(width = 400, height = 300) {
        val menus = showCanvasWithABallInItsMiddle()
        onNodeWithTag(CANVAS).performMouseInput {
            moveTo(Offset(205f, 155f))
            press(MouseButton.Secondary)
            repeat(10) { moveBy(Offset(-6f, 0f)) }
            release(MouseButton.Secondary)
        }
        waitForIdle()
        assertEquals(60f, view.viewportManager.cameraPosition.value.x.raw, 0.01f)
        assertEquals(emptyList(), menus)
    }

    @Test
    fun aPinchZoomsAroundThePointer() = uiTest(width = 400, height = 300) {
        showCanvasWithABallInItsMiddle()
        val pointer = Offset(320f, 60f)
        onNodeWithTag(CANVAS).performMouseInput { moveTo(pointer) }
        waitForIdle()
        val before = view.toScene(pointer)
        gestures.onPinch(0.5)
        val after = view.toScene(pointer)
        assertEquals(1.5f, view.viewportManager.rawScaleFactor.value.horizontal, 0.001f)
        assertEquals(before.x.raw, after.x.raw, 0.01f)
        assertEquals(before.y.raw, after.y.raw, 0.01f)
    }

    @Test
    fun aPinchWhileThePointerIsElsewhereChangesNothing() = uiTest(width = 500, height = 300) {
        showCanvasWithABallInItsMiddle()
        gestures.onPinch(0.5)
        onRoot().performMouseInput {
            moveTo(Offset(320f, 60f))
            moveTo(Offset(460f, 60f))
        }
        waitForIdle()
        gestures.onPinch(0.5)
        assertEquals(1f, view.viewportManager.rawScaleFactor.value.horizontal)
        onRoot().performMouseInput { moveTo(Offset(320f, 60f)) }
        waitForIdle()
        gestures.onPinch(0.5)
        assertEquals(1.5f, view.viewportManager.rawScaleFactor.value.horizontal, 0.001f)
    }

    private lateinit var gestures: SceneCanvasGestures

    /**
     * A canvas of 400 by 300 pixels with a Ball in its middle; what it reports for right-clicks.
     */
    private fun ComposeUiTest.showCanvasWithABallInItsMiddle(): List<Pair<Offset, String?>> {
        val menus = mutableListOf<Pair<Offset, String?>>()
        view.viewportManager.setHeadlessSize(Size(400f, 300f))
        runBlocking { view.load(listOf(SceneActorEntry("Ball", SceneDocument.blockBuiltState(0f, 0f, 60f, 60f), "ball")), mapOf("Ball" to ActorTypeLook(ActorShape.RECTANGLE, color = 0xFF3366CC, width = 60f, height = 60f))) }
        val focusRequester = FocusRequester()
        gestures = SceneCanvasGestures(view, focusRequester) { callbacks(onMove = {}, onContextMenu = { position, actorId -> menus += position to actorId }) }
        showing { Box(Modifier.size(400.dp, 300.dp).testTag(CANVAS).focusRequester(focusRequester).focusable().then(gestures.modifier)) }
        return menus
    }

    private fun callbacks(
        onMove: (List<ActorMove>) -> Unit,
        isSnapping: Boolean = false,
        selectedIds: List<String> = listOf("ball"),
        onDragged: () -> Unit = {},
        onContextMenu: (Offset, String?) -> Unit = { _, _ -> },
    ) = SceneCanvasGestures.Callbacks(
        selectedIds = selectedIds,
        canDrag = { true },
        handleMetrics = HandleMetrics(size = 8f, reach = 8f, rotateDistance = 24f, strokeWidth = 1f),
        grid = SceneGrid(16f, isSnappingByDefault = false),
        isSnapping = isSnapping,
        onSelectionChange = {},
        onMove = onMove,
        onTransform = { _, _, _ -> },
        onDragged = onDragged,
        onContextMenu = onContextMenu,
    )

    private companion object {
        const val CANVAS = "canvas"
    }
}
