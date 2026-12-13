/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameTesting

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.gamepadInput.GamepadButton
import com.pandulapeter.kubriko.gamepadInput.GamepadInputManager
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.pointerInput.PointerButton
import com.pandulapeter.kubriko.pointerInput.PointerInputManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GameTestInputTest {

    @Test
    fun aHeldKeyActsForAsLongAsItIsHeld() = gameTest(KeyboardInputManager.newInstance()) {
        val walker = Walker().also { add(it) }

        hold(Key.DirectionRight, milliseconds = 160)
        advanceFrames(3)

        assertEquals(160f, walker.x)
    }

    @Test
    fun aPressedKeyActsUntilItIsReleased() = gameTest(KeyboardInputManager.newInstance()) {
        val walker = Walker().also { add(it) }

        press(Key.DirectionRight)
        advanceFrames(2)
        release(Key.DirectionRight)
        advanceFrames(2)

        assertEquals(32f, walker.x)
    }

    @Test
    fun aPointerIsPressedWhereTheSceneOffsetIsOnTheScreen() = gameTest(PointerInputManager.newInstance()) {
        val recorder = InputRecorder().also { add(it) }
        manager<ViewportManager>().setCameraPosition(SceneOffset(100f.sceneUnit, 50f.sceneUnit))
        manager<ViewportManager>().setScaleFactor(2f)

        pressPointer(SceneOffset(110f.sceneUnit, 40f.sceneUnit))
        movePointer(SceneOffset(120f.sceneUnit, 50f.sceneUnit))
        releasePointer()

        assertEquals(listOf("pressed 0 at 980.0, 520.0", "moved 0 to 1000.0, 540.0", "released 0 at 1000.0, 540.0"), recorder.events)
    }

    @Test
    fun pointersAreToldApartByTheirIds() = gameTest(PointerInputManager.newInstance()) {
        val recorder = InputRecorder().also { add(it) }

        pressPointer(SceneOffset.Zero, PointerId(1L))
        pressPointer(SceneOffset.Zero, PointerId(2L))
        releasePointer(PointerId(1L))
        advanceFrames()

        assertEquals(setOf(PointerId(2L)), manager<PointerInputManager>().pressedPointerPositions.value.keys)
        assertEquals(listOf("pressed 1 at 960.0, 540.0", "pressed 2 at 960.0, 540.0", "released 1 at 960.0, 540.0"), recorder.events)
    }

    @Test
    fun aRightClickIsReportedWithItsButton() = gameTest(PointerInputManager.newInstance()) {
        val recorder = InputRecorder().also { add(it) }

        pressPointer(SceneOffset.Zero)
        pressPointer(SceneOffset.Zero, PointerButton.Secondary)
        releasePointer(PointerButton.Secondary)
        assertEquals(setOf(PointerId(0L)), manager<PointerInputManager>().pressedPointerPositions.value.keys)
        releasePointer()

        assertEquals(
            listOf("pressed 0 at 960.0, 540.0", "pressed 0 Secondary at 960.0, 540.0", "released 0 Secondary at 960.0, 540.0", "released 0 at 960.0, 540.0"),
            recorder.events,
        )
    }

    @Test
    fun aGamepadButtonReachesTheGameOnTheNextFrame() = gameTest(GamepadInputManager.newInstance()) {
        val recorder = InputRecorder().also { add(it) }

        press(GamepadButton.SOUTH)
        assertTrue(recorder.events.isEmpty())
        advanceFrames()
        release(GamepadButton.SOUTH)
        advanceFrames()

        assertEquals(listOf("pressed SOUTH on 0", "released SOUTH on 0"), recorder.events)
    }

    @Test
    fun aGamepadsStickIsReadThroughTheDeadZone() = gameTest(GamepadInputManager.newInstance()) {
        gamepad(gamepadIndex = 1).leftStickX = 1f
        advanceFrames()

        assertEquals(1f, manager<GamepadInputManager>().gamepads[1].leftStickX, 0.0001f)
    }

    @Test
    fun inputWithoutItsManagerFailsNamingIt() = gameTest {
        val failure = assertFailsWith<IllegalStateException> { press(Key.A) }

        assertTrue("KeyboardInputManager" in failure.message.orEmpty(), failure.message)
    }
}
