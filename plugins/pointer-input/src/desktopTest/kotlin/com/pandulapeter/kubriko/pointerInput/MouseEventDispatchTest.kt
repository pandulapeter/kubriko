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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The mouse of an offscreen scene, whose events reach the manager through its own handlers, as a device's do; the other
 * tests press and move pointers through the manager's calls.
 */
@OptIn(ExperimentalTestApi::class)
class MouseEventDispatchTest {

    @Test
    fun everyHoveringMoveIsReportedOnceWithoutAPress() = listOf(false, true).forEach { isActiveAboveViewport ->
        val events = recordMouseInput(isActiveAboveViewport) {
            HOVERED_POSITIONS.forEach { moveTo(it) }
        }

        assertEquals(listOf("entered") + HOVERED_POSITIONS.map { "moved to $it" }, events, "Above the viewport: $isActiveAboveViewport")
    }

    @Test
    fun aClickBetweenHoveringMovesIsOnePressAndOneReleaseOfThePrimaryButton() {
        val events = recordMouseInput(isActiveAboveViewport = true) {
            moveTo(HOVERED_POSITIONS[0])
            press(MouseButton.Primary)
            moveTo(HOVERED_POSITIONS[1])
            release(MouseButton.Primary)
            moveTo(HOVERED_POSITIONS[2])
        }

        assertEquals(
            listOf(
                "entered",
                "moved to ${HOVERED_POSITIONS[0]}",
                "pressed Primary, holding PointerButtonSet(Primary)",
                "moved to ${HOVERED_POSITIONS[1]}",
                "released Primary, holding PointerButtonSet()",
                "moved to ${HOVERED_POSITIONS[2]}",
            ),
            events,
        )
    }

    @Test
    fun aClickIsReportedInASceneWithNothingToDraw() {
        val events = recordMouseInput(isActiveAboveViewport = false, hasSomethingToDraw = false) {
            moveTo(HOVERED_POSITIONS[0])
            press(MouseButton.Primary)
            release(MouseButton.Primary)
        }

        assertEquals(
            listOf(
                "entered",
                "moved to ${HOVERED_POSITIONS[0]}",
                "pressed Primary, holding PointerButtonSet(Primary)",
                "released Primary, holding PointerButtonSet()",
            ),
            events,
        )
    }

    @Test
    fun aHoveringMoveAfterTheContentIsLaidOutAgainIsReportedOnce() {
        val layoutSize = mutableIntStateOf(1)
        val events = recordScriptedMouseInput(
            isActiveAboveViewport = true,
            otherContent = { Box(Modifier.size(layoutSize.intValue.dp)) },
        ) {
            HOVERED_POSITIONS.take(3).forEach { position ->
                onRoot().performMouseInput { moveTo(position) }
                waitForIdle()
                layoutSize.intValue++
                waitForIdle()
            }
        }

        assertEquals(listOf("entered") + HOVERED_POSITIONS.take(3).map { "moved to $it" }, events)
    }

    @Test
    fun aPointerReleasedByAHandlerOfItsSecondButtonStaysReleased() {
        val events = recordMouseInput(isActiveAboveViewport = true, buttonThatReleasesThePointer = PointerButton.Secondary) {
            moveTo(HOVERED_POSITIONS[0])
            press(MouseButton.Primary)
            press(MouseButton.Secondary)
            advanceEventTime(200)
        }

        assertTrue("still held" !in events, "Events: $events")
        assertTrue(events.last().startsWith("released"), "Events: $events")
    }

    private fun recordMouseInput(
        isActiveAboveViewport: Boolean,
        buttonThatReleasesThePointer: PointerButton? = null,
        hasSomethingToDraw: Boolean = true,
        input: MouseInjectionScope.() -> Unit,
    ) = recordScriptedMouseInput(isActiveAboveViewport, buttonThatReleasesThePointer, hasSomethingToDraw) { onRoot().performMouseInput(input) }

    private fun recordScriptedMouseInput(
        isActiveAboveViewport: Boolean,
        buttonThatReleasesThePointer: PointerButton? = null,
        hasSomethingToDraw: Boolean = true,
        otherContent: @Composable () -> Unit = {},
        script: ComposeUiTest.() -> Unit,
    ): List<String> {
        val actor = RecordingActor(buttonThatReleasesThePointer)
        runDesktopComposeUiTest(width = 400, height = 300) {
            val pointerInputManager = PointerInputManager.newInstance(isActiveAboveViewport = isActiveAboveViewport)
            val kubriko = Kubriko.newInstance(pointerInputManager)
            try {
                setContent {
                    KubrikoViewport(modifier = Modifier.fillMaxSize(), kubriko = kubriko)
                    otherContent()
                }
                waitForIdle()
                kubriko.get(ActorManager::class).add(if (hasSomethingToDraw) listOf(Scenery(), actor) else listOf(actor))
                var probePosition = 0f
                waitUntil(timeoutMillis = 5_000) {
                    pointerInputManager.movePointer(PROBE_POINTER, Offset(probePosition++, 0f))
                    actor.events.isNotEmpty()
                }
                waitForIdle()
                actor.events.clear()
                script()
                waitForIdle()
                if (pointerInputManager.pressedPointerPositions.value.isNotEmpty()) actor.events.add("still held")
            } finally {
                kubriko.dispose()
            }
        }
        return actor.events
    }

    /** Gives the viewport a layer. */
    private class Scenery : Visible {
        override val body = BoxBody(initialSize = SceneSize(10f.sceneUnit, 10f.sceneUnit))

        override fun DrawScope.draw() = Unit
    }

    private class RecordingActor(private val buttonThatReleasesThePointer: PointerButton?) : PointerInputAware {
        private lateinit var pointerInputManager: PointerInputManager
        val events = mutableListOf<String>()

        override fun onAdded(kubriko: Kubriko) {
            pointerInputManager = kubriko.get()
        }

        override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
            events.add("pressed $button, holding $pressedButtons")
            if (button == buttonThatReleasesThePointer) pointerInputManager.releasePointer(pointerId)
        }

        override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
            events.add("released $button, holding $pressedButtons")
        }

        override fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) {
            events.add("moved to $screenOffset")
        }

        override fun onPointerEnteringTheViewport() {
            events.add("entered")
        }

        override fun onPointerLeavingTheViewport() {
            events.add("left")
        }
    }

    private companion object {
        val PROBE_POINTER = PointerId(99L)
        val HOVERED_POSITIONS = List(12) { Offset(160f + it * 5f, 150f) }
    }
}
