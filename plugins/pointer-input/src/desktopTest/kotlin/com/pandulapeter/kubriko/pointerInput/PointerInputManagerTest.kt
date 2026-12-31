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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.collections.immutable.PersistentMap
import javax.swing.SwingUtilities
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The device's own pointer events only reach the manager through the Compose pointer input of a composed viewport, which
 * library test classpaths cannot host (no Skia runtime), so these tests press, move, and release pointers through the
 * manager's own calls.
 */
class PointerInputManagerTest {

    private val pointerInputManager = PointerInputManager.newInstance()
    private val manualKubriko = newManualKubriko(ActorManager.newInstance(shouldComposeLayers = false), pointerInputManager)

    @AfterTest
    fun tearDown() = manualKubriko.dispose()

    @Test
    fun noPointerIsPressedOrHoveringBeforeAnyInput() {
        manualKubriko.tick()

        assertTrue(pointerInputManager.pressedPointerPositions.value.isEmpty())
        assertNull(pointerInputManager.hoveringPointerPosition.value)
    }

    @Test
    fun movingThePointerFailsWithoutAWindow() {
        assertFalse(pointerInputManager.tryToMoveHoveringPointer(Offset(10f, 10f)))
    }

    @Test
    fun aPointerPressedMovedAndReleasedByTheGameIsReportedAsTheDevicesAre() {
        val actor = recordingActor()
        pointerInputManager.pressPointer(POINTER, Offset(10f, 20f))
        manualKubriko.tick()
        pointerInputManager.movePointer(POINTER, Offset(30f, 40f))
        manualKubriko.tick()
        assertEquals(mapOf(POINTER to Offset(30f, 40f)), pointerInputManager.pressedPointerPositions.value)
        pointerInputManager.releasePointer(POINTER)
        manualKubriko.tick()

        assertTrue(pointerInputManager.pressedPointerPositions.value.isEmpty())
        assertEquals(
            listOf("pressed $POINTER at ${Offset(10f, 20f)}", "moved $POINTER to ${Offset(30f, 40f)}", "released $POINTER at ${Offset(30f, 40f)}"),
            actor.events,
        )
        assertEquals(listOf(mapOf(POINTER to Offset(10f, 20f)), mapOf(POINTER to Offset(30f, 40f))), actor.activePointers)
    }

    @Test
    fun aPointerReleasedBeforeItsMoveIsFlushedIsReleasedWhereItMovedTo() {
        val actor = recordingActor()
        pointerInputManager.pressPointer(POINTER, Offset(10f, 20f))
        pointerInputManager.movePointer(POINTER, Offset(30f, 40f))
        pointerInputManager.releasePointer(POINTER)
        manualKubriko.tick(count = 2)

        assertEquals("released $POINTER at ${Offset(30f, 40f)}", actor.events.last())
        assertTrue(pointerInputManager.pressedPointerPositions.value.isEmpty())
    }

    @Test
    fun losingFocusReleasesAPointerWhereItMovedToSinceTheLastTick() {
        val actor = recordingActor()
        pointerInputManager.pressPointer(POINTER, Offset(10f, 20f))
        manualKubriko.tick()
        pointerInputManager.movePointer(POINTER, Offset(30f, 40f))
        manualKubriko.setFocused(false)
        awaitCondition { pointerInputManager.pressedPointerPositions.value.isEmpty() }
        SwingUtilities.invokeAndWait {}

        assertEquals("released $POINTER at ${Offset(30f, 40f)}", actor.events.last())
    }

    @Test
    fun aPointerTappedBetweenTwoTicksIsReportedForExactlyOneTick() {
        val actor = recordingActor()
        pointerInputManager.pressPointer(POINTER, Offset(10f, 20f))
        pointerInputManager.releasePointer(POINTER)
        manualKubriko.tick(count = 3)

        assertEquals(listOf(mapOf(POINTER to Offset(10f, 20f))), actor.activePointers)
    }

    @Test
    fun aPointerMovedWithoutBeingPressedHovers() {
        val actor = recordingActor()
        pointerInputManager.movePointer(POINTER, Offset(5f, 6f))
        manualKubriko.tick()

        assertEquals(Offset(5f, 6f), pointerInputManager.hoveringPointerPosition.value)
        assertTrue(pointerInputManager.pressedPointerPositions.value.isEmpty())
        assertEquals(listOf("moved $POINTER to ${Offset(5f, 6f)}"), actor.events)
    }

    @Test
    fun aHoveringPointerMovedToWhereItAlreadyIsReportsNoChange() {
        val actor = recordingActor()
        pointerInputManager.movePointer(POINTER, Offset(5f, 6f))
        pointerInputManager.movePointer(POINTER, Offset(5f, 6f))
        pointerInputManager.movePointer(POINTER, Offset(7f, 6f))
        pointerInputManager.movePointer(POINTER, Offset(7f, 6f))
        manualKubriko.tick()

        assertEquals(listOf("moved $POINTER to ${Offset(5f, 6f)}", "moved $POINTER to ${Offset(7f, 6f)}"), actor.events)
        assertEquals(Offset(7f, 6f), pointerInputManager.hoveringPointerPosition.value)
    }

    @Test
    fun aPressedPointerMovedToWhereItAlreadyIsIsStillReported() {
        val actor = recordingActor()
        pointerInputManager.pressPointer(POINTER, Offset(5f, 6f))
        pointerInputManager.movePointer(POINTER, Offset(5f, 6f))
        manualKubriko.tick()

        assertEquals(listOf("pressed $POINTER at ${Offset(5f, 6f)}", "moved $POINTER to ${Offset(5f, 6f)}"), actor.events)
    }

    @Test
    fun pressingAPressedPointerAndReleasingOneNeverPressedDoNothing() {
        val actor = recordingActor()
        pointerInputManager.pressPointer(POINTER, Offset(10f, 20f))
        pointerInputManager.pressPointer(POINTER, Offset(50f, 60f))
        pointerInputManager.releasePointer(PointerId(9L))
        manualKubriko.tick()

        assertEquals(listOf("pressed $POINTER at ${Offset(10f, 20f)}"), actor.events)
        assertEquals(mapOf(POINTER to Offset(10f, 20f)), pointerInputManager.pressedPointerPositions.value)
    }

    @Test
    fun aPointerAboveTheViewportIsPressedWithinTheViewport() {
        val manager = PointerInputManager.newInstance(isActiveAboveViewport = true) as PointerInputManagerImpl
        newManualKubriko(manager).use { kubriko ->
            manager.viewportOffset.value = Offset(0f, 120f)
            manager.rootOffset.value = Offset(5f, 0f)

            manager.pressPointer(POINTER, Offset(100f, 100f))
            kubriko.tick()
            assertEquals(mapOf(POINTER to Offset(100f, 100f)), manager.pressedPointerPositions.value)
            manager.movePointer(POINTER, Offset(110f, 90f))
            kubriko.tick()
            assertEquals(mapOf(POINTER to Offset(110f, 90f)), manager.pressedPointerPositions.value)
            manager.releasePointer(POINTER)
            manager.movePointer(POINTER, Offset(20f, 30f))
            kubriko.tick()

            assertEquals(Offset(20f, 30f), manager.hoveringPointerPosition.value)
        }
    }

    private fun recordingActor(): RecordingActor {
        val actor = RecordingActor()
        manualKubriko.actorManager.add(actor)
        manualKubriko.tickUntil {
            pointerInputManager.pressPointer(PROBE_POINTER, Offset.Zero)
            pointerInputManager.releasePointer(PROBE_POINTER)
            actor.events.isNotEmpty()
        }
        manualKubriko.tick(count = 2)
        actor.events.clear()
        actor.activePointers.clear()
        return actor
    }

    private class RecordingActor : PointerInputAware {
        val events = mutableListOf<String>()
        val activePointers = mutableListOf<Map<PointerId, Offset>>()

        override fun handleActivePointers(pointers: PersistentMap<PointerId, Offset>) {
            activePointers.add(pointers.toMap())
        }

        override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
            if (pressedButtons.isOnly(button)) {
                events.add("pressed $pointerId at $screenOffset")
            }
        }

        override fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) {
            events.add("moved $pointerId to $screenOffset")
        }

        override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
            if (pressedButtons.isEmpty) {
                events.add("released $pointerId at $screenOffset")
            }
        }
    }

    private companion object {
        val POINTER = PointerId(1L)
        val PROBE_POINTER = PointerId(99L)
    }
}
