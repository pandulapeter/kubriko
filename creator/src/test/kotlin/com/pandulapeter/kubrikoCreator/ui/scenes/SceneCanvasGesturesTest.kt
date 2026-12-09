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

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.serialization.SerializationManager
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorTypeLook
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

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

    private fun callbacks(onMove: (List<ActorMove>) -> Unit, isSnapping: Boolean = false) = SceneCanvasGestures.Callbacks(
        selectedIds = listOf("ball"),
        canDrag = { true },
        handleMetrics = HandleMetrics(size = 8f, reach = 8f, rotateDistance = 24f, strokeWidth = 1f),
        grid = SceneGrid(16f, isSnappingByDefault = false),
        isSnapping = isSnapping,
        onSelectionChange = {},
        onMove = onMove,
        onTransform = { _, _, _ -> },
        onDragged = {},
    )
}
