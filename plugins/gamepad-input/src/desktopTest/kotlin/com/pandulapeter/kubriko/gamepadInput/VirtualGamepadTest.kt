/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gamepadInput

import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Runs without a viewport, so no platform handler is ever created: every gamepad here is a virtual one.
 */
class VirtualGamepadTest {

    @Test
    fun aVirtualGamepadIsReportedAsAController() = withGamepads { kubriko, manager, actor ->
        val gamepad = manager.connectVirtualGamepad(1)
        gamepad.press(GamepadButton.SOUTH)
        gamepad.leftStickX = 1f
        gamepad.rightTrigger = 1f
        kubriko.tick()

        val state = manager.gamepads[1]
        assertTrue(state.isConnected)
        assertEquals("Virtual gamepad", state.name)
        assertEquals(1f, state.leftStickX, TOLERANCE)
        assertTrue(manager.isButtonPressed(1, GamepadButton.SOUTH))
        assertTrue(manager.isButtonPressed(1, GamepadButton.RIGHT_TRIGGER))
        assertEquals(1, manager.connectedGamepadCount.value)
        assertEquals(listOf("connected 1", "pressed 1 SOUTH", "pressed 1 RIGHT_TRIGGER"), actor.events)
    }

    @Test
    fun releasingAButtonIsReportedOnTheNextTick() = withGamepads { kubriko, manager, actor ->
        val gamepad = manager.connectVirtualGamepad(0)
        gamepad.press(GamepadButton.NORTH)
        kubriko.tick()
        gamepad.release(GamepadButton.NORTH)
        assertFalse(gamepad.isPressed(GamepadButton.NORTH))
        assertTrue(manager.isButtonPressed(0, GamepadButton.NORTH))
        kubriko.tick()

        assertFalse(manager.isButtonPressed(0, GamepadButton.NORTH))
        assertEquals(listOf("connected 0", "pressed 0 NORTH", "released 0 NORTH"), actor.events)
    }

    @Test
    fun pressingATriggerPullsItFully() = withGamepads { kubriko, manager, actor ->
        val gamepad = manager.connectVirtualGamepad(0)
        gamepad.press(GamepadButton.LEFT_TRIGGER)
        kubriko.tick()

        assertEquals(1f, gamepad.leftTrigger)
        assertTrue(gamepad.isPressed(GamepadButton.LEFT_TRIGGER))
        assertTrue(manager.isButtonPressed(0, GamepadButton.LEFT_TRIGGER))

        gamepad.release(GamepadButton.LEFT_TRIGGER)
        kubriko.tick()

        assertFalse(gamepad.isPressed(GamepadButton.LEFT_TRIGGER))
        assertEquals(listOf("connected 0", "pressed 0 LEFT_TRIGGER", "released 0 LEFT_TRIGGER"), actor.events)
    }

    @Test
    fun aTriggerPulledByItsValueReadsAsPressed() = withGamepads { _, manager, _ ->
        val gamepad = manager.connectVirtualGamepad(0)
        gamepad.rightTrigger = 0.3f

        assertTrue(gamepad.isPressed(GamepadButton.RIGHT_TRIGGER))
    }

    @Test
    fun theDeadZoneAppliesToAVirtualStick() = withGamepads { kubriko, manager, _ ->
        manager.connectVirtualGamepad(0).leftStickY = 0.1f
        kubriko.tick()

        assertEquals(0f, manager.gamepads[0].leftStickY)
    }

    @Test
    fun disconnectingReleasesItsButtonsAndReportsItGone() = withGamepads { kubriko, manager, actor ->
        manager.connectVirtualGamepad(2).press(GamepadButton.EAST)
        kubriko.tick()
        manager.disconnectVirtualGamepad(2)
        kubriko.tick(count = 2)

        assertFalse(manager.gamepads[2].isConnected)
        assertFalse(manager.isButtonPressed(2, GamepadButton.EAST))
        assertEquals(0, manager.connectedGamepadCount.value)
        assertEquals(listOf("connected 2", "pressed 2 EAST", "released 2 EAST", "disconnected 2"), actor.events)
    }

    @Test
    fun connectingASlotTwiceReturnsTheSameGamepad() = withGamepads { kubriko, manager, actor ->
        val gamepad = manager.connectVirtualGamepad(0)
        gamepad.press(GamepadButton.WEST)

        assertSame(gamepad, manager.connectVirtualGamepad(0))
        kubriko.tick()
        assertEquals(listOf("connected 0", "pressed 0 WEST"), actor.events)
    }

    @Test
    fun slotsOutsideTheRangeAreRefusedOrIgnored() = withGamepads { _, manager, _ ->
        assertFailsWith<IllegalArgumentException> { manager.connectVirtualGamepad(-1) }
        assertFailsWith<IllegalArgumentException> { manager.connectVirtualGamepad(GamepadInputManager.MAX_GAMEPAD_COUNT) }
        manager.disconnectVirtualGamepad(-1)
        manager.disconnectVirtualGamepad(GamepadInputManager.MAX_GAMEPAD_COUNT)
    }

    private fun withGamepads(block: (ManualKubriko, GamepadInputManager, RecordingActor) -> Unit) {
        val manager = GamepadInputManager.newInstance(deadZone = 0.2f)
        val kubriko = newManualKubriko(
            ActorManager.newInstance(shouldComposeLayers = false),
            manager,
        )
        try {
            val actor = RecordingActor()
            kubriko.actorManager.add(actor)
            manager.connectVirtualGamepad(PROBE_SLOT)
            kubriko.tickUntil { actor.hasReceivedState }
            manager.disconnectVirtualGamepad(PROBE_SLOT)
            kubriko.tick()
            actor.events.clear()
            block(kubriko, manager, actor)
        } finally {
            kubriko.dispose()
        }
    }

    private class RecordingActor : GamepadInputAware {
        var hasReceivedState = false
        val events = mutableListOf<String>()

        override fun handleGamepadState(gamepad: GamepadState) {
            hasReceivedState = true
        }

        override fun onGamepadButtonPressed(gamepad: GamepadState, button: GamepadButton) {
            events.add("pressed ${gamepad.index} $button")
        }

        override fun onGamepadButtonReleased(gamepad: GamepadState, button: GamepadButton) {
            events.add("released ${gamepad.index} $button")
        }

        override fun onGamepadConnected(gamepad: GamepadState) {
            events.add("connected ${gamepad.index}")
        }

        override fun onGamepadDisconnected(gamepad: GamepadState) {
            events.add("disconnected ${gamepad.index}")
        }
    }

    private companion object {
        const val PROBE_SLOT = 3
        const val TOLERANCE = 0.0001f
    }
}
