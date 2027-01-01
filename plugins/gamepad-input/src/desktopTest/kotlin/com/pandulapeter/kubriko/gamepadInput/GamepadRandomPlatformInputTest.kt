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
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.SwingUtilities
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Presses buttons, plugs the gamepad in and out, moves the focus, and ticks in any order, against a model of what the game has
 * to hear, with each of the ways a gamepad is read, a poll that a tick doesn't wait for included. It ticks on the main thread, as a viewport does, or on another one.
 */
class GamepadRandomPlatformInputTest {

    private enum class Source { EVENTS, POLLED, POLLED_ON_THE_MAIN_THREAD, VIRTUAL }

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

    /** The gamepad and what is to be heard of it. Only touched while holding its monitor but for [pollCount]. */
    private inner class Pad(val source: Source, private val isFocused: () -> Boolean) : GamepadEventHandler {
        val isOnlyPolled = source == Source.POLLED || source == Source.POLLED_ON_THE_MAIN_THREAD
        val heldButtons = mutableSetOf<GamepadButton>()
        val tappedButtons = mutableSetOf<GamepadButton>()
        val pollCount = AtomicInteger()
        var isConnected = false
            private set
        val polledButtons = mutableSetOf<GamepadButton>()

        /** Whether the buttons were polled since the focus is back. */
        var isUpToDate = true
            private set
        private var isPollSlow = false
        private var isPollRunning = false
        private lateinit var gamepads: Array<RawGamepadState>
        private var virtualGamepad: VirtualGamepad? = null

        @Volatile
        var isPolledOnAnotherThread = false
            private set

        override val isPolled get() = source != Source.EVENTS
        override val isPollFinishedAtOnce get() = source != Source.POLLED
        override val pollingDispatcher get() = if (source == Source.POLLED_ON_THE_MAIN_THREAD) Dispatchers.Main else Dispatchers.Default
        override val isPollableHere get() = source != Source.POLLED_ON_THE_MAIN_THREAD || SwingUtilities.isEventDispatchThread()

        @Composable
        override fun isValid() = true

        override fun startListening(gamepads: Array<RawGamepadState>) {
            this.gamepads = gamepads
        }

        override fun stopListening() = Unit

        @Synchronized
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
            isUpToDate = true
        }

        @Synchronized
        fun change(button: GamepadButton, isPressed: Boolean) {
            val hasGoneDown = isPressed && heldButtons.add(button)
            if (!isPressed) heldButtons.remove(button)
            if (isOnlyPolled) return
            if (hasGoneDown && isFocused()) tappedButtons += button
            if (source == Source.VIRTUAL) {
                virtualGamepad!!.run { if (isPressed) press(button) else release(button) }
            } else {
                gamepads[0].write(button, isPressed)
            }
        }

        @Synchronized
        override fun poll() {
            if (!isPollableHere) isPolledOnAnotherThread = true
            if (isPollSlow) isPollRunning = true else read()
            pollCount.incrementAndGet()
        }

        /** The ticks go on while the polls from here on still run, until [finishPoll], as with the desktop's own thread. */
        @Synchronized
        fun startSlowPolls() {
            isPollSlow = source == Source.POLLED
        }

        @Synchronized
        fun finishPoll() {
            isPollSlow = false
            if (isPollRunning) read()
            isPollRunning = false
        }

        private fun read() {
            if (!isOnlyPolled || !isConnected || !isFocused()) return
            tappedButtons += heldButtons - polledButtons
            polledButtons.clear()
            polledButtons += heldButtons
            buttons.forEach { gamepads[0].write(it, isPressed = it in heldButtons) }
            if (!isPollFinishedAtOnce) gamepads[0].isOutdated = false
            isUpToDate = true
        }

        @Synchronized
        override fun onFocusLost() {
            isPollRunning = false
            isUpToDate = !isOnlyPolled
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
    fun theGameHearsOfEveryTapWhileItIsFocusedAndOfNoOther() = repeat(120) { seed ->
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
            var isPolledBetweenTicks = false
            val isTickingOnMainThread = random.nextBoolean()
            repeat(60) {
                when (random.nextInt(14)) {
                    0 -> onMainThread { pad.setConnected(manager, !pad.isConnected) }

                    1, 2 -> {
                        isFocused = !isFocused
                        kubriko.setFocused(isFocused)
                        // The manager hears of it in events of the main thread that follow.
                        repeat(3) { onMainThread {} }
                        if (!isFocused) {
                            synchronized(pad) { pad.tappedButtons.clear() }
                        }
                    }

                    in 3..7 -> if (pad.isConnected) {
                        val button = buttons.random(random)
                        onMainThread { pad.change(button, isPressed = random.nextBoolean()) }
                        if (isFocused && isPolledBetweenTicks && random.nextInt(4) == 0) {
                            val pollCount = pad.pollCount.get()
                            awaitCondition { pad.pollCount.get() > pollCount }
                        }
                    }

                    8 -> pad.startSlowPolls()

                    9 -> pad.finishPoll()

                    else -> {
                        val tick = {
                            synchronized(pad) {
                                val reportedButtons = player.heldButtons.toSet()
                                player.pressedButtons.clear()
                                kubriko.tick(random.nextInt(1, 200))
                                // A poll that was about to begin on another thread stands in for the one of the tick.
                                val padButtons = if (pad.isOnlyPolled) pad.polledButtons else pad.heldButtons
                                val heldButtons = when {
                                    !isFocused -> emptySet()
                                    pad.isUpToDate -> padButtons + pad.tappedButtons
                                    else -> reportedButtons
                                }
                                val pressedButtons = if (isFocused) heldButtons - reportedButtons + pad.tappedButtons else emptySet()
                                pad.tappedButtons.clear()
                                assertEquals<Set<GamepadButton>>(pressedButtons, player.pressedButtons, message)
                                assertEquals<Set<GamepadButton>>(heldButtons, player.heldButtons, message)
                            }
                        }
                        if (isTickingOnMainThread) onMainThread(tick) else tick()
                        isPolledBetweenTicks = isFocused && pad.isConnected && pad.isPolled
                    }
                }
            }
            assertFalse(pad.isPolledOnAnotherThread, message)
        }
    }
}
