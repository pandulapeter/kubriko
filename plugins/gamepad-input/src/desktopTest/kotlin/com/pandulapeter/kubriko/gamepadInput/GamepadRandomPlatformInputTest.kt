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

import androidx.compose.runtime.Composable
import com.pandulapeter.kubriko.gamepadInput.implementation.GamepadEventHandler
import com.pandulapeter.kubriko.gamepadInput.implementation.RawGamepadState
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.SwingUtilities
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Presses buttons, plugs the gamepad in and out, moves the focus, and ticks in any order, against a model of what the game has
 * to hear, with each of the ways a gamepad is read. Everything happens on the main thread, as in a game a viewport ticks.
 */
class GamepadRandomPlatformInputTest {

    private enum class Source { EVENTS, POLLED, VIRTUAL }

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

    /** The gamepad and what is to be heard of it. Only touched on the main thread but for [pollCount]. */
    private inner class Pad(private val source: Source, private val isFocused: () -> Boolean) : GamepadEventHandler {
        val heldButtons = mutableSetOf<GamepadButton>()
        val tappedButtons = mutableSetOf<GamepadButton>()
        val pollCount = AtomicInteger()
        var isConnected = false
            private set
        private val polledButtons = mutableSetOf<GamepadButton>()
        private lateinit var gamepads: Array<RawGamepadState>
        private var virtualGamepad: VirtualGamepad? = null

        @Composable
        override fun isValid() = true

        override fun startListening(gamepads: Array<RawGamepadState>) {
            this.gamepads = gamepads
        }

        override fun stopListening() = Unit

        fun setConnected(manager: GamepadInputManager, isConnected: Boolean) {
            this.isConnected = isConnected
            when {
                source != Source.VIRTUAL -> gamepads[0].run {
                    reset()
                    this.isConnected = isConnected
                }

                isConnected -> virtualGamepad = manager.connectVirtualGamepad(0)
                else -> manager.disconnectVirtualGamepad(0)
            }
            heldButtons.clear()
            tappedButtons.clear()
            polledButtons.clear()
        }

        fun change(button: GamepadButton, isPressed: Boolean) {
            val hasGoneDown = isPressed && heldButtons.add(button)
            if (!isPressed) heldButtons.remove(button)
            if (source == Source.POLLED) return
            if (hasGoneDown && isFocused()) tappedButtons += button
            if (source == Source.VIRTUAL) {
                virtualGamepad!!.run { if (isPressed) press(button) else release(button) }
            } else {
                gamepads[0].write(button, isPressed)
            }
        }

        override fun poll() {
            if (source == Source.POLLED && isConnected) {
                if (isFocused()) tappedButtons += heldButtons - polledButtons
                polledButtons.clear()
                polledButtons += heldButtons
                buttons.forEach { gamepads[0].write(it, isPressed = it in heldButtons) }
            }
            pollCount.incrementAndGet()
        }

        override fun onFocusLost() {
            if (source == Source.EVENTS) {
                gamepads[0].releaseInputs()
                heldButtons.clear()
            }
        }

        private fun RawGamepadState.write(button: GamepadButton, isPressed: Boolean) {
            if (button == GamepadButton.LEFT_TRIGGER) {
                leftTrigger = if (isPressed) 1f else 0f
            } else {
                setButton(button, isPressed)
            }
        }
    }

    private fun onMainThread(action: () -> Unit) {
        var failure: Throwable? = null
        SwingUtilities.invokeAndWait { failure = runCatching(action).exceptionOrNull() }
        failure?.let { throw it }
    }

    @Test
    fun theGameHearsOfEveryTapWhileItIsFocusedAndOfNoOther() = repeat(90) { seed ->
        val random = Random(seed)
        val source = Source.entries[seed % Source.entries.size]
        val message = "Seed $seed, $source"
        val player = Player(message)
        val stateManager = StateManager.newInstance(focusDebounce = 0)
        val pad = Pad(source, isFocused = { stateManager.isFocused.value })
        val manager = GamepadInputManagerImpl(
            deadZone = 0f,
            triggerThreshold = 0.5f,
            isLoggingEnabled = false,
            instanceNameForLogging = null,
            initialGamepadEventHandler = pad,
        )
        newManualKubriko(
            ActorManager.newInstance(initialActors = listOf(player), shouldComposeLayers = false),
            stateManager,
            manager,
        ).use { kubriko ->
            var isFocused = true
            var isTickingSlowly = false
            repeat(60) {
                when (random.nextInt(12)) {
                    0 -> onMainThread { pad.setConnected(manager, !pad.isConnected) }

                    1, 2 -> {
                        isFocused = !isFocused
                        kubriko.setFocused(isFocused)
                        // The manager hears of it in events of the main thread that follow.
                        repeat(3) { onMainThread {} }
                        if (!isFocused) onMainThread { pad.tappedButtons.clear() }
                    }

                    in 3..7 -> if (pad.isConnected) {
                        val button = buttons.random(random)
                        onMainThread { pad.change(button, isPressed = random.nextBoolean()) }
                        if (isFocused && isTickingSlowly && random.nextBoolean()) {
                            val pollCount = pad.pollCount.get()
                            awaitCondition { pad.pollCount.get() > pollCount }
                        }
                    }

                    else -> onMainThread {
                        val delta = random.nextInt(1, 200)
                        val reportedButtons = player.heldButtons.toSet()
                        player.pressedButtons.clear()
                        kubriko.tick(delta)
                        isTickingSlowly = isFocused && pad.isConnected && delta > 40
                        val heldButtons = if (isFocused) pad.heldButtons + pad.tappedButtons else emptySet()
                        val pressedButtons = if (isFocused) heldButtons - reportedButtons + pad.tappedButtons else emptySet()
                        pad.tappedButtons.clear()
                        assertEquals<Set<GamepadButton>>(pressedButtons, player.pressedButtons, message)
                        assertEquals<Set<GamepadButton>>(heldButtons, player.heldButtons, message)
                    }
                }
            }
        }
    }
}
