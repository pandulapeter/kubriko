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
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.collections.immutable.PersistentMap
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Buttons pressed and released through the manager's own calls, which go through the same steps as the device's events
 * once those are turned into button sets (see `PressedPointerButtonsTest`).
 */
class PointerButtonInputTest {

    private val pointerInputManager = PointerInputManager.newInstance()
    private val manualKubriko = newManualKubriko(ActorManager.newInstance(shouldComposeLayers = false), pointerInputManager)

    @AfterTest
    fun tearDown() = manualKubriko.dispose()

    @Test
    fun aPointerPressedWithoutAButtonHoldsThePrimaryOne() {
        val actor = add(ButtonRecordingActor(pointerInputManager))
        pointerInputManager.pressPointer(POINTER, POSITION)

        assertEquals(PointerButtonSet.of(PointerButton.Primary), pointerInputManager.getPressedButtons(POINTER))
        pointerInputManager.releasePointer(POINTER)

        assertEquals(listOf("pressed Primary, holding Primary", "released Primary, holding nothing"), actor.events)
    }

    @Test
    fun aSecondaryClickIsReportedWithItsButton() {
        val actor = add(ButtonRecordingActor(pointerInputManager))
        pointerInputManager.pressPointer(POINTER, POSITION, PointerButton.Secondary)
        manualKubriko.tick()

        assertEquals(mapOf(POINTER to POSITION), pointerInputManager.pressedPointerPositions.value)
        assertEquals(PointerButtonSet.of(PointerButton.Secondary), pointerInputManager.getPressedButtons(POINTER))
        pointerInputManager.releasePointer(POINTER, PointerButton.Secondary)
        manualKubriko.tick()

        assertTrue(pointerInputManager.pressedPointerPositions.value.isEmpty())
        assertTrue(pointerInputManager.getPressedButtons(POINTER).isEmpty)
        assertEquals(listOf("pressed Secondary, holding Secondary", "released Secondary, holding nothing"), actor.events)
    }

    @Test
    fun aButtonPressedAndReleasedWhileAnotherIsHeldKeepsThePointerPressed() {
        val actor = add(ButtonRecordingActor(pointerInputManager))
        pointerInputManager.pressPointer(POINTER, POSITION)
        pointerInputManager.pressPointer(POINTER, Offset(90f, 90f), PointerButton.Secondary)
        manualKubriko.tick()

        assertEquals(PointerButtonSet.of(PointerButton.Primary) + PointerButton.Secondary, pointerInputManager.getPressedButtons(POINTER))
        pointerInputManager.releasePointer(POINTER, PointerButton.Primary)
        manualKubriko.tick()

        assertEquals(mapOf(POINTER to POSITION), pointerInputManager.pressedPointerPositions.value)
        pointerInputManager.releasePointer(POINTER, PointerButton.Secondary)

        assertEquals(
            listOf(
                "pressed Primary, holding Primary",
                "pressed Secondary, holding Primary, Secondary",
                "released Primary, holding Secondary",
                "released Secondary, holding nothing",
            ),
            actor.events,
        )
        assertTrue(actor.positions.all { it == POSITION })
        assertTrue(pointerInputManager.pressedPointerPositions.value.isEmpty())
    }

    @Test
    fun releasingAPointerReleasesEveryButtonItHolds() {
        val actor = add(ButtonRecordingActor(pointerInputManager))
        pointerInputManager.pressPointer(POINTER, POSITION, PointerButton.Back)
        pointerInputManager.pressPointer(POINTER, POSITION, PointerButton.Tertiary)
        actor.events.clear()
        pointerInputManager.releasePointer(POINTER)

        assertEquals(listOf("released Tertiary, holding Back", "released Back, holding nothing"), actor.events)
    }

    @Test
    fun pressingAHeldButtonAndReleasingOneNotHeldDoNothing() {
        val actor = add(ButtonRecordingActor(pointerInputManager))
        pointerInputManager.pressPointer(POINTER, POSITION, PointerButton.Forward)
        pointerInputManager.pressPointer(POINTER, POSITION, PointerButton.Forward)
        pointerInputManager.releasePointer(POINTER, PointerButton.Primary)
        pointerInputManager.releasePointer(PointerId(9L), PointerButton.Forward)

        assertEquals(listOf("pressed Forward, holding Forward"), actor.events)
        assertEquals(PointerButtonSet.of(PointerButton.Forward), pointerInputManager.getPressedButtons(POINTER))
    }

    @Test
    fun aButtonTappedBetweenTwoTicksIsHeldForExactlyOneTick() {
        val actor = add(ButtonRecordingActor(pointerInputManager))
        actor.readButtonsOf = POINTER
        pointerInputManager.pressPointer(POINTER, POSITION, PointerButton.Secondary)
        pointerInputManager.releasePointer(POINTER)
        manualKubriko.tick(count = 3)

        assertEquals(listOf(PointerButtonSet.of(PointerButton.Secondary)), actor.buttonsWhileActive)
        assertTrue(pointerInputManager.getPressedButtons(POINTER).isEmpty)
    }

    @Test
    fun aPointerReleasedByACallbackWhileItsButtonsChangeStaysReleased() {
        val actor = add(ButtonRecordingActor(pointerInputManager))
        actor.onSecondaryPressed = { pointerInputManager.releasePointer(POINTER) }
        pointerInputManager.pressPointer(POINTER, POSITION)
        pointerInputManager.pressPointer(POINTER, POSITION, PointerButton.Secondary)
        manualKubriko.tick()

        assertTrue(pointerInputManager.pressedPointerPositions.value.isEmpty())
        assertTrue(pointerInputManager.getPressedButtons(POINTER).isEmpty)
        assertEquals(
            listOf(
                "pressed Primary, holding Primary",
                "pressed Secondary, holding Primary, Secondary",
                "released Primary, holding Secondary",
                "released Secondary, holding nothing",
            ),
            actor.events,
        )
    }

    @Test
    fun theDeprecatedCallbacksHearOnlyAPointersFirstPressAndLastRelease() {
        val actor = add(LegacyRecordingActor())
        pointerInputManager.pressPointer(POINTER, POSITION, PointerButton.Secondary)
        pointerInputManager.pressPointer(POINTER, POSITION, PointerButton.Primary)
        pointerInputManager.releasePointer(POINTER, PointerButton.Secondary)
        pointerInputManager.releasePointer(POINTER, PointerButton.Primary)

        assertEquals(listOf("pressed", "released"), actor.events)
    }

    private fun <T : RecordingActor> add(actor: T): T {
        manualKubriko.actorManager.add(actor)
        manualKubriko.tickUntil {
            pointerInputManager.pressPointer(PROBE_POINTER, Offset.Zero)
            pointerInputManager.releasePointer(PROBE_POINTER)
            actor.events.isNotEmpty()
        }
        manualKubriko.tick(count = 2)
        actor.events.clear()
        actor.positions.clear()
        return actor
    }

    private abstract class RecordingActor : PointerInputAware {
        val events = mutableListOf<String>()
        val positions = mutableListOf<Offset>()
    }

    private class ButtonRecordingActor(private val pointerInputManager: PointerInputManager) : RecordingActor() {
        var readButtonsOf: PointerId? = null
        val buttonsWhileActive = mutableListOf<PointerButtonSet>()
        var onSecondaryPressed: () -> Unit = {}
        override fun handleActivePointers(pointers: PersistentMap<PointerId, Offset>) {
            readButtonsOf?.let { buttonsWhileActive.add(pointerInputManager.getPressedButtons(it)) }
        }

        override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
            events.add("pressed $button, holding ${pressedButtons.describe()}")
            positions.add(screenOffset)
            if (button == PointerButton.Secondary) onSecondaryPressed()
        }

        override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
            events.add("released $button, holding ${pressedButtons.describe()}")
            positions.add(screenOffset)
        }

        private fun PointerButtonSet.describe() = if (isEmpty) "nothing" else toString().removePrefix("PointerButtonSet(").removeSuffix(")")
    }

    @Suppress("OVERRIDE_DEPRECATION")
    private class LegacyRecordingActor : RecordingActor() {

        override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset) {
            events.add("pressed")
        }

        override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset) {
            events.add("released")
        }
    }

    private companion object {
        val POINTER = PointerId(1L)
        val POSITION = Offset(10f, 20f)
        val PROBE_POINTER = PointerId(99L)
    }
}
