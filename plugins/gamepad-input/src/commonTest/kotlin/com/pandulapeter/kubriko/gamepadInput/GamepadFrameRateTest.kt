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

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.manager.ActorManager
import kotlin.test.Test
import kotlin.test.assertEquals

class GamepadFrameRateTest {

    private class Player : GamepadInputAware {
        val events = mutableListOf<String>()

        override fun onGamepadButtonPressed(gamepad: GamepadState, button: GamepadButton) {
            events += "pressed"
        }

        override fun onGamepadButtonReleased(gamepad: GamepadState, button: GamepadButton) {
            events += "released"
        }
    }

    /** Four taps of 80 ms on [button], 250 ms apart, in ticks [frameTime] apart. */
    private fun eventsOfTaps(frameTime: Int, button: GamepadButton = GamepadButton.SOUTH): List<String> {
        val player = Player()
        val manager = GamepadInputManager.newInstance()
        val tickSource = TickSource.manual()
        val kubriko = Kubriko.newInstance(
            ActorManager.newInstance(initialActors = listOf(player), shouldComposeLayers = false),
            manager,
            tickSource = tickSource,
        )
        try {
            tickSource.start()
            val gamepad = manager.connectVirtualGamepad(0)
            tickSource.tick(frameTime)
            for (time in 1..1_200) {
                if (time <= 1_000 && time % 250 == 10) gamepad.press(button)
                if (time <= 1_000 && time % 250 == 90) gamepad.release(button)
                if (time % frameTime == 0) tickSource.tick(frameTime)
            }
        } finally {
            kubriko.dispose()
        }
        return player.events
    }

    private val tapEvents = List(4) { listOf("pressed", "released") }.flatten()

    @Test
    fun everyTapIsReportedAtSixtyFramesASecond() = assertEquals(tapEvents, eventsOfTaps(frameTime = 16))

    @Test
    fun everyTapIsReportedAtFiveFramesASecond() = assertEquals(tapEvents, eventsOfTaps(frameTime = 200))

    @Test
    fun everyTapOfATriggerIsReportedAtFiveFramesASecond() =
        assertEquals(tapEvents, eventsOfTaps(frameTime = 200, button = GamepadButton.RIGHT_TRIGGER))
}
