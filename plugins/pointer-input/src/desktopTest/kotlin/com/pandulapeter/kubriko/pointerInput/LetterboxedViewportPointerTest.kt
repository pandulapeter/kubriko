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
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.ViewportManager
import kotlinx.collections.immutable.PersistentMap
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A viewport in the middle of a canvas that isn't at the window's corner either: a position is relative to the viewport
 * whichever of them the events arrive at.
 */
@OptIn(ExperimentalTestApi::class)
class LetterboxedViewportPointerTest {

    @Test
    fun everyPositionIsRelativeToTheViewport() = listOf(false, true).forEach { isActiveAboveViewport ->
        val actor = RecordingActor()
        runDesktopComposeUiTest(width = WINDOW_WIDTH, height = WINDOW_HEIGHT) {
            val pointerInputManager = PointerInputManager.newInstance(isActiveAboveViewport = isActiveAboveViewport)
            val viewportManager = ViewportManager.newInstance(
                aspectRatioMode = ViewportManager.AspectRatioMode.Fixed(ratio = 1f, width = 100.sceneUnit),
            )
            val kubriko = Kubriko.newInstance(viewportManager, pointerInputManager)
            try {
                setContent {
                    Box(Modifier.padding(start = with(LocalDensity.current) { CANVAS_LEFT.toDp() })) {
                        KubrikoViewport(kubriko = kubriko)
                    }
                }
                waitForIdle()
                assertEquals(Size(VIEWPORT_SIZE, VIEWPORT_SIZE), viewportManager.size.value)
                kubriko.get<ActorManager>().add(actor)
                var probePosition = 0f
                waitUntil(timeoutMillis = 5_000) {
                    pointerInputManager.movePointer(PROBE_POINTER, Offset(probePosition++, 0f))
                    actor.positions.isNotEmpty()
                }
                waitForIdle()
                actor.positions.clear()

                onRoot().performMouseInput {
                    moveTo(VIEWPORT_TOP_LEFT + POSITION)
                    press()
                }
                waitUntil(timeoutMillis = 5_000) { "active" in actor.positions }
                assertEquals(mapOf(MOUSE to POSITION), pointerInputManager.pressedPointerPositions.value)
                onRoot().performMouseInput {
                    release()
                    scroll(1f)
                }
                waitForIdle()
            } finally {
                kubriko.dispose()
            }
        }

        assertEquals(
            listOf("moved", "pressed", "active", "released", "zoomed").associateWith { POSITION },
            actor.positions,
            "Above the viewport: $isActiveAboveViewport",
        )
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
        const val WINDOW_WIDTH = 440
        const val WINDOW_HEIGHT = 300
        const val CANVAS_LEFT = 40
        const val VIEWPORT_SIZE = 300f
        val VIEWPORT_TOP_LEFT = Offset(90f, 0f)
        val POSITION = Offset(110f, 130f)
        val MOUSE = PointerId(0L)
        val PROBE_POINTER = PointerId(99L)
    }
}
