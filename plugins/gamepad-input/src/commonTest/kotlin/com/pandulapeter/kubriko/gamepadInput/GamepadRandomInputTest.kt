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
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GamepadRandomInputTest {

    private val buttons = listOf(GamepadButton.SOUTH, GamepadButton.DPAD_LEFT, GamepadButton.LEFT_TRIGGER)

    /** Fails when a button is reported pressed or released twice in a row. */
    private inner class Player(private val message: String) : GamepadInputAware {
        val heldButtons = mutableSetOf<GamepadButton>()
        val pressedButtons = mutableSetOf<GamepadButton>()

        override fun onGamepadButtonPressed(gamepad: GamepadState, button: GamepadButton) {
            assertTrue(heldButtons.add(button), "$message: $button pressed while held")
            pressedButtons += button
        }

        override fun onGamepadButtonReleased(gamepad: GamepadState, button: GamepadButton) =
            assertTrue(heldButtons.remove(button), "$message: $button released while not held")
    }

    @Test
    fun everyButtonThatGoesDownIsReportedOnTheNextTick() = repeat(200) { seed ->
        val random = Random(seed)
        val message = "Seed $seed"
        val player = Player(message)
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
            tickSource.tick(16)
            val heldButtons = mutableSetOf<GamepadButton>()
            repeat(50) {
                val tappedButtons = mutableSetOf<GamepadButton>()
                repeat(random.nextInt(6)) {
                    val button = buttons.random(random)
                    if (random.nextBoolean()) {
                        if (heldButtons.add(button)) tappedButtons += button
                        gamepad.press(button)
                    } else {
                        heldButtons -= button
                        gamepad.release(button)
                    }
                }
                player.pressedButtons.clear()
                tickSource.tick(random.nextInt(1, 200))
                assertEquals<Set<GamepadButton>>(tappedButtons, player.pressedButtons, message)
                assertEquals<Set<GamepadButton>>(heldButtons + tappedButtons, player.heldButtons, message)
            }
        } finally {
            kubriko.dispose()
        }
    }
}
