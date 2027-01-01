/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.manager.ViewportManager.AspectRatioMode
import kotlinx.collections.immutable.PersistentMap
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Viewports that are neither at the corner of the window nor at the one of the canvas that hears of the pointers above them: a
 * position is relative to the viewport either way. The window's density is 1.
 */
@OptIn(ExperimentalTestApi::class)
class LetterboxedViewportPointerTest {

    @Test
    fun everyPositionIsRelativeToALetterboxedViewport() = listOf(false, true).forEach { isActiveAboveViewport ->
        assertPositionsAreRelativeToTheViewport(isActiveAboveViewport, shouldComposeLayers = true, LETTERBOX, viewportLeft = 90f)
    }

    @Test
    fun everyPositionIsRelativeToAViewportWithoutLayers() {
        assertPositionsAreRelativeToTheViewport(isActiveAboveViewport = true, shouldComposeLayers = false, LETTERBOX, viewportLeft = 90f)
        assertPositionsAreRelativeToTheViewport(isActiveAboveViewport = true, shouldComposeLayers = false, AspectRatioMode.Dynamic, viewportLeft = 40f)
    }

    private fun assertPositionsAreRelativeToTheViewport(
        isActiveAboveViewport: Boolean,
        shouldComposeLayers: Boolean,
        aspectRatioMode: AspectRatioMode,
        viewportLeft: Float,
    ) = withViewports(
        isActiveAboveViewport = isActiveAboveViewport,
        shouldComposeLayers = shouldComposeLayers,
        aspectRatioMode = aspectRatioMode,
        content = { kubriko -> Box(Modifier.padding(start = 40.dp)) { KubrikoViewport(kubriko = kubriko) } },
    ) { kubriko, actor ->
        val pointerInputManager = kubriko.get<PointerInputManager>()
        onRoot().performMouseInput {
            moveTo(Offset(viewportLeft, 0f) + POSITION)
            press()
        }
        waitUntil(timeoutMillis = 5_000) { "active" in actor.positions }
        assertEquals(mapOf(MOUSE to POSITION), pointerInputManager.pressedPointerPositions.value)
        onRoot().performMouseInput {
            release()
            scroll(1f)
        }
        waitForIdle()
        assertEquals(POSITION, pointerInputManager.hoveringPointerPosition.value)

        val message = "Above the viewport: $isActiveAboveViewport, $aspectRatioMode"
        assertEquals(listOf("moved", "pressed", "active", "released", "zoomed").associateWith { POSITION }, actor.positions, message)

        pointerInputManager.pressPointer(OTHER_POINTER, INJECTED_POSITION)
        assertEquals(INJECTED_POSITION, actor.positions["pressed"], message)
        assertEquals(INJECTED_POSITION, pointerInputManager.pressedPointerPositions.value[OTHER_POINTER], message)
        pointerInputManager.releasePointer(OTHER_POINTER)
    }

    @Test
    fun aStillMouseIsReportedWhenTheViewportMovesUnderIt() = withViewports(
        aspectRatioMode = LETTERBOX,
        content = { KubrikoViewport(kubriko = it) },
    ) { kubriko, actor ->
        onRoot().performMouseInput { moveTo(Offset(200f, 130f)) }
        waitForIdle()
        assertEquals(Offset(130f, 130f), actor.positions["moved"])

        kubriko.get<ViewportManager>().setAspectRatioMode(AspectRatioMode.Fixed(ratio = 1f, width = 100.sceneUnit, alignment = Alignment.CenterStart))
        waitForIdle()

        assertEquals(Offset(200f, 130f), actor.positions["moved"])
        assertEquals(Offset(200f, 130f), kubriko.get<PointerInputManager>().hoveringPointerPosition.value)
    }

    @Test
    fun aPositionStaysFiniteWhileTheViewportIsScaledToNothing() = withViewports(
        content = { KubrikoViewport(modifier = Modifier.scale(0f), kubriko = it) },
    ) { _, actor ->
        onRoot().performMouseInput { moveTo(POSITION) }
        waitForIdle()

        assertEquals(POSITION, actor.positions["moved"])
    }

    @Test
    fun eachOfSeveralViewportsOfAnInstanceHasItsOwnPositions() {
        val hasSecondViewport = mutableStateOf(true)
        withViewports(
            content = { kubriko ->
                Row {
                    Box(Modifier.width(200.dp).fillMaxHeight()) { KubrikoViewport(modifier = Modifier.padding(start = 30.dp), kubriko = kubriko) }
                    if (hasSecondViewport.value) {
                        Box(Modifier.width(200.dp).fillMaxHeight()) { KubrikoViewport(modifier = Modifier.padding(start = 10.dp), kubriko = kubriko) }
                    }
                }
            },
        ) { _, actor ->
            fun assertClickedAt(expected: Offset, positionInWindow: Offset) {
                onRoot().performMouseInput { click(positionInWindow) }
                waitForIdle()
                assertEquals(expected, actor.positions["pressed"])
            }

            assertClickedAt(Offset(70f, 50f), Offset(100f, 50f))
            assertClickedAt(Offset(90f, 50f), Offset(300f, 50f))
            assertClickedAt(Offset(80f, 50f), Offset(110f, 50f))
            hasSecondViewport.value = false
            waitForIdle()
            assertClickedAt(Offset(70f, 50f), Offset(100f, 50f))
        }
    }

    private fun withViewports(
        isActiveAboveViewport: Boolean = true,
        shouldComposeLayers: Boolean = true,
        aspectRatioMode: AspectRatioMode = AspectRatioMode.Dynamic,
        content: @Composable (Kubriko) -> Unit,
        test: ComposeUiTest.(Kubriko, RecordingActor) -> Unit,
    ) = runDesktopComposeUiTest(width = 440, height = 300) {
        val actor = RecordingActor()
        val pointerInputManager = PointerInputManager.newInstance(isActiveAboveViewport = isActiveAboveViewport)
        val kubriko = Kubriko.newInstance(
            ActorManager.newInstance(shouldComposeLayers = shouldComposeLayers),
            ViewportManager.newInstance(aspectRatioMode = aspectRatioMode),
            pointerInputManager,
        )
        try {
            setContent { content(kubriko) }
            waitForIdle()
            kubriko.get<ActorManager>().add(actor)
            var probePosition = 0f
            waitUntil(timeoutMillis = 5_000) {
                pointerInputManager.movePointer(OTHER_POINTER, Offset(probePosition++, 0f))
                actor.positions.isNotEmpty()
            }
            waitForIdle()
            actor.positions.clear()
            test(kubriko, actor)
        } finally {
            kubriko.dispose()
        }
    }

    /** The latest position of every kind of callback. */
    private class RecordingActor : PointerInputAware {
        val positions = mutableMapOf<String, Offset>()

        override fun handleActivePointers(pointers: PersistentMap<PointerId, Offset>) {
            pointers[MOUSE]?.let { positions["active"] = it }
        }

        override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
            positions["pressed"] = screenOffset
        }

        override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
            positions["released"] = screenOffset
        }

        override fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) {
            positions["moved"] = screenOffset
        }

        override fun onPointerZoom(position: Offset, factor: Float) {
            positions["zoomed"] = position
        }
    }

    private companion object {
        val LETTERBOX = AspectRatioMode.Fixed(ratio = 1f, width = 100.sceneUnit)
        val POSITION = Offset(110f, 130f)
        val INJECTED_POSITION = Offset(20f, 30f)
        val MOUSE = PointerId(0L)
        val OTHER_POINTER = PointerId(99L)
    }
}
