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

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.gamepadInput.GamepadInputManager.Companion.MAX_GAMEPAD_COUNT
import com.pandulapeter.kubriko.gamepadInput.implementation.GamepadEventHandler
import com.pandulapeter.kubriko.gamepadInput.implementation.GamepadFocusNavigator
import com.pandulapeter.kubriko.gamepadInput.implementation.RawGamepadState
import com.pandulapeter.kubriko.gamepadInput.implementation.createGamepadEventHandler
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.manager.actorsOfType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.math.hypot
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

@OptIn(ExperimentalAtomicApi::class)
internal class GamepadInputManagerImpl(
    private val deadZone: Float,
    private val triggerThreshold: Float,
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
    private val initialGamepadEventHandler: GamepadEventHandler? = null,
) : GamepadInputManager(isLoggingEnabled, instanceNameForLogging) {

    private val actorManager by manager<ActorManager>()
    private val stateManager by manager<StateManager>()
    override val gamepads = List(MAX_GAMEPAD_COUNT) { GamepadState(index = it) }
    private val isListening = { isInitialized.value && stateManager.isFocused.value }
    private val rawGamepads = Array(MAX_GAMEPAD_COUNT) { RawGamepadState(triggerThreshold, isListening) }
    private val virtualGamepads = arrayOfNulls<VirtualGamepad>(MAX_GAMEPAD_COUNT)
    private var virtualGamepadCount = 0
    private val _connectedGamepadCount = MutableStateFlow(0)
    override val connectedGamepadCount = _connectedGamepadCount.asStateFlow()

    @Volatile
    private var gamepadEventHandler: GamepadEventHandler? = null
    private val gamepadInputAwareActors by autoInitializingLazy {
        actorManager.actorsOfType<GamepadInputAware>()
    }
    private var wasFocused = true

    /** Whether the handler was dropped since the last tick, which then resets what it reported. */
    private val hasLostHandler = AtomicBoolean(false)

    /**
     * Read from the composition, so that turning it on and off starts and stops the frame loop below rather
     * than leaving one running to do nothing on every frame of a game that never navigates anything.
     */
    override var isFocusNavigationEnabled by mutableStateOf(false)

    /**
     * Whether the pads asked anything of the focus when they were last polled - what wakes the frame loop below, which
     * otherwise sleeps: the state it reads only changes when onUpdate() polls, so a frame with nothing held would
     * only ask for a display frame, and a redraw of the whole window on most platforms, to learn nothing.
     */
    private val hasFocusNavigationInput = MutableStateFlow(false)

    /** Keeps the polls between ticks from overlapping the ones of the ticks. */
    private val isPolling = AtomicBoolean(false)

    @Volatile
    private var lastPollingTickMark = TimeSource.Monotonic.markNow()
    private val focusNavigator = GamepadFocusNavigator(gamepads, this)
    /** Scratch storage for applyDeadZone(), which has to return two values without allocating. */
    private var deadZonedX = 0f
    private var deadZonedY = 0f

    override fun onInitialize(kubriko: Kubriko) {
        // Not left to onUpdate(), which isn't called while unfocused if the viewport drives the ticks.
        stateManager.isFocused
            .filterNot { it }
            .onEach {
                val handler = gamepadEventHandler
                handler?.onFocusLost()
                if (handler?.isPolled == true) rawGamepads.forEach { it.isOutdated = true }
                forgetTaps()
            }
            .launchIn(scope + Dispatchers.Main)
        scope.launch(Dispatchers.Default) {
            combine(_connectedGamepadCount, stateManager.isFocused) { count, isFocused -> count > 0 && isFocused }
                .distinctUntilChanged()
                .collectLatest { if (it) pollBetweenTicks() }
        }
        if (initialGamepadEventHandler != null) {
            gamepadEventHandler = initialGamepadEventHandler.also { it.startListening(rawGamepads) }
        }
    }

    @Composable
    override fun Composable(windowInsets: WindowInsets) {
        if (gamepadEventHandler?.isValid() == false) {
            replaceHandler()
        }
        if (gamepadEventHandler == null && isInitialized.value) {
            gamepadEventHandler = createGamepadEventHandler().also { it.startListening(rawGamepads) }
        }
        GamepadFocusNavigationHost(this)
        if (isFocusNavigationEnabled) {
            FocusNavigationEffect()
        }
    }

    /**
     * Walks Compose's own focus with the gamepad, for as long as [isFocusNavigationEnabled] is on.
     *
     * Driven by the frames of the composition rather than by [onUpdate], so that the focus is moved from the thread
     * the composition runs on, whichever one the game's ticks run on. Frames are only asked for while the pads are
     * asking something of the focus, though, and for the one frame after that sees them let go: the state read here
     * only changes when [onUpdate] polls it, so the loop sleeps until a poll finds something held - and while the
     * window is unfocused, whose pads nobody polls. Which focus system it walks is read per frame rather than
     * captured here, so that a popup opening and closing moves the sticks between them (see
     * [GamepadFocusNavigationHost]).
     */
    @Composable
    private fun FocusNavigationEffect() {
        LaunchedEffect(Unit) {
            focusNavigator.restFocusNavigation()
            while (isActive) {
                if (_connectedGamepadCount.value == 0) {
                    // Nothing to navigate with, so suspend rather than wake at every frame to read four
                    // disconnected pads. onUpdate() keeps polling for controllers and publishes the count
                    // that resumes this loop; the reset makes the first frame after it a zero delta.
                    _connectedGamepadCount.first { it > 0 }
                    focusNavigator.previousFocusFrameTimeNanos = 0L
                }
                if (!stateManager.isFocused.value) {
                    // What the pads last reported is stale until the window is polled again, so it is taken as
                    // their resting state once the focus is back, the way it is when navigation is turned on.
                    stateManager.isFocused.first { it }
                    focusNavigator.restFocusNavigation()
                    continue
                }
                if (!focusNavigator.hadFocusNavigationInput && !hasFocusNavigationInput.value) {
                    hasFocusNavigationInput.first { it }
                    focusNavigator.previousFocusFrameTimeNanos = 0L
                }
                withFrameNanos(focusNavigator.onFocusNavigationFrame)
            }
        }
    }

    override fun isButtonPressed(gamepadIndex: Int, button: GamepadButton) =
        gamepadIndex >= 0 && gamepadIndex < MAX_GAMEPAD_COUNT && gamepads[gamepadIndex].isPressed(button)

    override fun connectVirtualGamepad(gamepadIndex: Int): VirtualGamepad {
        require(gamepadIndex in 0 until MAX_GAMEPAD_COUNT) { "There is no gamepad slot $gamepadIndex." }
        return virtualGamepads[gamepadIndex] ?: VirtualGamepad(gamepadIndex, triggerThreshold, isListening).also {
            virtualGamepads[gamepadIndex] = it
            virtualGamepadCount++
        }
    }

    override fun disconnectVirtualGamepad(gamepadIndex: Int) {
        if (gamepadIndex !in 0 until MAX_GAMEPAD_COUNT || virtualGamepads[gamepadIndex] == null) return
        virtualGamepads[gamepadIndex] = null
        rawGamepads[gamepadIndex].forgetTaps()
        virtualGamepadCount--
    }

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        if (hasLostHandler.exchange(false)) {
            disconnectPlatformGamepads()
        }
        val isFocused = stateManager.isFocused.value
        if (!isFocused) {
            if (wasFocused) {
                wasFocused = false
                releaseAllInputs()
            }
            hasFocusNavigationInput.value = false
            forgetTaps()
            return
        }
        wasFocused = true
        val gamepadEventHandler = gamepadEventHandler
        if (gamepadEventHandler == null && virtualGamepadCount == 0 && _connectedGamepadCount.value == 0) return
        if (gamepadEventHandler?.isPollableHere != false) {
            gamepadEventHandler?.pollUnlessPolling()
            lastPollingTickMark = TimeSource.Monotonic.markNow()
        }
        var connectedCount = 0
        for (index in 0 until MAX_GAMEPAD_COUNT) {
            val rawGamepad = virtualGamepads[index]?.state ?: rawGamepads[index]
            if (rawGamepad.isConnected) {
                connectedCount++
            }
            updateGamepad(gamepads[index], rawGamepad)
        }
        _connectedGamepadCount.value = connectedCount
        hasFocusNavigationInput.value = isFocusNavigationEnabled && connectedCount > 0 && (focusNavigator.isAnyFocusDirectionHeld() ||
                focusNavigator.isAnyGamepadPressing(GamepadButton.SOUTH) || focusNavigator.isAnyGamepadPressing(GamepadButton.EAST))
    }

    private fun updateGamepad(gamepad: GamepadState, rawGamepad: RawGamepadState) {
        val wasConnected = gamepad.isConnected
        if (!rawGamepad.isConnected) {
            if (wasConnected) {
                releaseGamepad(gamepad)
                notifyDisconnected(gamepad)
            }
            return
        }
        // A button may be held all along, which only the first poll that finishes since the focus is back can tell.
        if (rawGamepad.isOutdated) return
        gamepad.isConnected = true
        gamepad.name = rawGamepad.name
        applyDeadZone(rawGamepad.leftStickX, rawGamepad.leftStickY)
        gamepad.leftStickX = deadZonedX
        gamepad.leftStickY = deadZonedY
        applyDeadZone(rawGamepad.rightStickX, rawGamepad.rightStickY)
        gamepad.rightStickX = deadZonedX
        gamepad.rightStickY = deadZonedY
        gamepad.leftTrigger = rawGamepad.leftTrigger.coerceIn(0f, 1f)
        gamepad.rightTrigger = rawGamepad.rightTrigger.coerceIn(0f, 1f)
        val previousButtons = gamepad.pressedButtons
        val buttons = rawGamepad.takeButtons()
        val heldButtons = RawGamepadState.heldButtonsOf(buttons)
        val tappedButtons = RawGamepadState.tappedButtonsOf(buttons)
        val pressedButtons = heldButtons or tappedButtons
        // A button that went down again was let go of in between.
        val stillPressedButtons = previousButtons and tappedButtons.inv()
        if (stillPressedButtons != previousButtons) {
            gamepad.pressedButtons = stillPressedButtons
            notifyButtonChanges(gamepad, previousButtons, stillPressedButtons)
        }
        gamepad.pressedButtons = pressedButtons
        if (!wasConnected) {
            notifyConnected(gamepad)
        }
        if (pressedButtons != stillPressedButtons) {
            notifyButtonChanges(gamepad, stillPressedButtons, pressedButtons)
        }
        val actors = gamepadInputAwareActors.value
        for (index in actors.indices) {
            actors[index].handleGamepadState(gamepad)
        }
    }

    private fun forgetTaps() {
        for (index in 0 until MAX_GAMEPAD_COUNT) {
            rawGamepads[index].forgetTaps()
            virtualGamepads[index]?.state?.forgetTaps()
        }
    }

    /** Only polls while no tick does so for long, whether the ticks are rare or one of them takes long. */
    private suspend fun pollBetweenTicks() {
        while (gamepadEventHandler?.isPolled != false) {
            val timeSinceTick = lastPollingTickMark.elapsedNow()
            if (timeSinceTick < LONGEST_TIME_WITHOUT_POLL) {
                delay(LONGEST_TIME_WITHOUT_POLL - timeSinceTick)
            } else {
                gamepadEventHandler?.run { withContext(pollingDispatcher) { if (stateManager.isFocused.value) pollUnlessPolling() } }
                delay(POLLING_INTERVAL)
            }
        }
    }

    private fun GamepadEventHandler.pollUnlessPolling() {
        if (isPolling.compareAndSet(expectedValue = false, newValue = true)) {
            try {
                poll()
                if (isPollFinishedAtOnce && stateManager.isFocused.value) rawGamepads.forEach { it.isOutdated = false }
            } finally {
                isPolling.store(false)
            }
        }
    }

    /**
     * Rescales the stick position so that the edge of the dead zone maps to zero and the edge of the physical
     * range still maps to one. Radial rather than per-axis, so that a stick held diagonally isn't cut into a
     * square shape. Writes its result into [deadZonedX] and [deadZonedY].
     */
    private fun applyDeadZone(x: Float, y: Float) {
        val magnitude = hypot(x, y)
        if (magnitude <= deadZone) {
            deadZonedX = 0f
            deadZonedY = 0f
            return
        }
        val scale = ((magnitude - deadZone) / (1f - deadZone)).coerceAtMost(1f) / magnitude
        deadZonedX = x * scale
        deadZonedY = y * scale
    }

    private fun notifyButtonChanges(gamepad: GamepadState, previousButtons: Int, pressedButtons: Int) {
        val buttons = GamepadButton.entries
        val actors = gamepadInputAwareActors.value
        for (buttonIndex in buttons.indices) {
            val button = buttons[buttonIndex]
            val wasPressed = previousButtons and button.bitMask != 0
            val isPressed = pressedButtons and button.bitMask != 0
            if (wasPressed == isPressed) {
                continue
            }
            for (actorIndex in actors.indices) {
                if (isPressed) {
                    actors[actorIndex].onGamepadButtonPressed(gamepad, button)
                } else {
                    actors[actorIndex].onGamepadButtonReleased(gamepad, button)
                }
            }
        }
    }

    private fun notifyConnected(gamepad: GamepadState) {
        log(
            message = "Gamepad connected in slot ${gamepad.index}.",
            details = gamepad.name,
        )
        val actors = gamepadInputAwareActors.value
        for (index in actors.indices) {
            actors[index].onGamepadConnected(gamepad)
        }
    }

    private fun notifyDisconnected(gamepad: GamepadState) {
        log(message = "Gamepad disconnected from slot ${gamepad.index}.")
        val actors = gamepadInputAwareActors.value
        for (index in actors.indices) {
            actors[index].onGamepadDisconnected(gamepad)
        }
    }

    /**
     * Zeroes the inputs of every gamepad and reports every held button as released, while keeping the gamepads
     * connected: losing the focus doesn't unplug anything, so regaining it mustn't announce the same pads again.
     */
    private fun releaseAllInputs() {
        for (index in 0 until MAX_GAMEPAD_COUNT) {
            val gamepad = gamepads[index]
            val previousButtons = gamepad.pressedButtons
            gamepad.releaseInputs()
            if (previousButtons != 0) {
                notifyButtonChanges(gamepad, previousButtons, 0)
            }
        }
    }

    /**
     * Zeroes the state of a gamepad and reports every button that was held down as released, so that losing
     * a controller can't leave an Actor acting on an input that is no longer there.
     */
    private fun releaseGamepad(gamepad: GamepadState) {
        val previousButtons = gamepad.pressedButtons
        gamepad.reset()
        if (previousButtons != 0) {
            notifyButtonChanges(gamepad, previousButtons, 0)
        }
    }

    /**
     * Drops the platform handler, whose window is gone. The slots are left to the next tick, which may come on another
     * thread than the composition calling this.
     */
    internal fun replaceHandler() {
        stopListening()
        hasLostHandler.store(true)
    }

    private fun stopListening() {
        gamepadEventHandler?.stopListening()
        gamepadEventHandler = null
        for (index in 0 until MAX_GAMEPAD_COUNT) {
            rawGamepads[index].reset()
        }
    }

    /**
     * Resets the slots the platform fills and reports every controller that was connected as disconnected, so that the
     * connection the next handler reports is paired with it. Virtual gamepads stay connected.
     */
    private fun disconnectPlatformGamepads() {
        var connectedCount = 0
        for (index in 0 until MAX_GAMEPAD_COUNT) {
            val gamepad = gamepads[index]
            if (!gamepad.isConnected) continue
            if (virtualGamepads[index] == null) {
                releaseGamepad(gamepad)
                notifyDisconnected(gamepad)
            } else {
                connectedCount++
            }
        }
        _connectedGamepadCount.value = connectedCount
        hasFocusNavigationInput.value = false
    }

    /** Resets every slot, virtual gamepads included, and reports held buttons as released, but nothing as disconnected. */
    override fun onDispose() {
        stopListening()
        for (index in 0 until MAX_GAMEPAD_COUNT) {
            releaseGamepad(gamepads[index])
        }
        _connectedGamepadCount.value = 0
        hasFocusNavigationInput.value = false
    }

    private companion object {
        /** Polls no further apart than this see every tap: the shortest ones of a finger take longer. */
        val LONGEST_TIME_WITHOUT_POLL = 40.milliseconds
        val POLLING_INTERVAL = 16.milliseconds
    }
}
