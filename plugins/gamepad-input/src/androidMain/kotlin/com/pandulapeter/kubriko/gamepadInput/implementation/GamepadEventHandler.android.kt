/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gamepadInput.implementation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.pandulapeter.kubriko.gamepadInput.GamepadButton
import com.pandulapeter.kubriko.gamepadInput.GamepadInputManager.Companion.MAX_GAMEPAD_COUNT
import kotlin.math.max

@Composable
internal actual fun createGamepadEventHandler(): GamepadEventHandler = object : GamepadEventHandler, InputManager.InputDeviceListener {

    private var currentActivity = LocalContext.current.findActivity()
    private var windowGamepadEvents: WindowGamepadEvents? = null
    private var gamepads: Array<RawGamepadState>? = null
    private val deviceIds = IntArray(MAX_GAMEPAD_COUNT) { NO_DEVICE }
    private val sources = Array(MAX_GAMEPAD_COUNT) { GamepadSources() }

    private val onMotionEvent: (MotionEvent) -> Boolean = { event ->
        val slot = if (event.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)) slotOf(event.deviceId) else NO_SLOT
        val gamepad = if (slot == NO_SLOT) null else gamepads?.get(slot)
        when (event.action) {
            MotionEvent.ACTION_MOVE -> gamepad?.let { sources[slot].applyAxes(event, it) }

            // Sent when the window loses the focus with an axis held, carrying the values it was held at.
            MotionEvent.ACTION_CANCEL -> gamepad?.let { sources[slot].releaseAxes(it) }
        }
        slot != NO_SLOT && event.action == MotionEvent.ACTION_MOVE
    }

    private val onKeyEvent: (KeyEvent) -> Boolean = { event ->
        val button = event.keyCode.toGamepadButton()
        val slot = if (button == null) NO_SLOT else slotOf(event.deviceId)
        val gamepad = if (slot == NO_SLOT) null else gamepads?.get(slot)
        if (button != null && gamepad != null) {
            sources[slot].applyKey(button, isPressed = event.action == KeyEvent.ACTION_DOWN, gamepad)
        }
        // The keyboard-input plugin turns the directional pad's key codes into arrow keys, and only hears them if they are left
        // unused here. It leaves a gamepad's unused for the same reason, so whichever of the two is called first, both hear them.
        button != null && gamepad != null && button !in GamepadSources.DPAD_BUTTONS
    }

    @Composable
    override fun isValid() = currentActivity === LocalContext.current.findActivity()

    override fun startListening(gamepads: Array<RawGamepadState>) {
        this.gamepads = gamepads
        currentActivity?.let { activity ->
            windowGamepadEvents = activity.window?.decorView?.let { WindowGamepadEvents.of(it) }?.also { it.add(onMotionEvent, onKeyEvent) }
            activity.inputManager?.registerInputDeviceListener(this, null)
        }
        refreshDevices()
    }

    override fun stopListening() {
        windowGamepadEvents?.remove(onMotionEvent, onKeyEvent)
        windowGamepadEvents = null
        currentActivity?.inputManager?.unregisterInputDeviceListener(this)
        currentActivity = null
        gamepads = null
    }

    override val isPolled = false

    override fun poll() = Unit

    override fun onFocusLost() {
        for (slot in deviceIds.indices) {
            sources[slot].reset()
            gamepads?.get(slot)?.releaseInputs()
        }
    }

    override fun onInputDeviceAdded(deviceId: Int) = refreshDevices()

    override fun onInputDeviceChanged(deviceId: Int) = refreshDevices()

    override fun onInputDeviceRemoved(deviceId: Int) = refreshDevices()

    /**
     * Reconciles the slots with the gamepads the system currently knows about. Slots are sticky: a gamepad keeps
     * the slot it was given until it is unplugged, so player one doesn't change controller when player two leaves.
     */
    private fun refreshDevices() {
        val connectedIds = InputDevice.getDeviceIds()
        for (slot in deviceIds.indices) {
            val deviceId = deviceIds[slot]
            if (deviceId != NO_DEVICE && !connectedIds.contains(deviceId)) {
                releaseSlot(slot)
            }
        }
        connectedIds.forEach { deviceId ->
            val device = InputDevice.getDevice(deviceId)
            if (device != null && device.isGamepad && slotOf(deviceId) == NO_SLOT) {
                claimSlot(deviceId, device.name)
            }
        }
    }

    private fun claimSlot(deviceId: Int, name: String?) {
        val slot = deviceIds.indexOfFirst { it == NO_DEVICE }
        if (slot == NO_SLOT) {
            return
        }
        deviceIds[slot] = deviceId
        sources[slot].reset()
        gamepads?.get(slot)?.let { gamepad ->
            gamepad.reset()
            gamepad.isConnected = true
            gamepad.name = name
        }
    }

    private fun releaseSlot(slot: Int) {
        deviceIds[slot] = NO_DEVICE
        sources[slot].reset()
        gamepads?.get(slot)?.reset()
    }

    /** An event without a device behind it, such as one of the on-screen keyboard's, has the ID empty slots are marked with. */
    private fun slotOf(deviceId: Int) = if (deviceId == NO_DEVICE) NO_SLOT else deviceIds.indexOfFirst { it == deviceId }
}

private fun GamepadSources.applyAxes(event: MotionEvent, gamepad: RawGamepadState) = applyAxes(
    gamepad = gamepad,
    leftStickX = event.getAxisValue(MotionEvent.AXIS_X),
    leftStickY = event.getAxisValue(MotionEvent.AXIS_Y),
    rightStickX = event.getAxisValue(MotionEvent.AXIS_Z),
    rightStickY = event.getAxisValue(MotionEvent.AXIS_RZ),
    // Triggers arrive either on the dedicated axes or on the pedal axes of a driving controller. Axes the
    // device doesn't have read as zero, so taking the larger of the two always yields the real value.
    leftTrigger = max(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE)),
    rightTrigger = max(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS)),
    hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X),
    hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y),
)

private const val NO_DEVICE = -1
private const val NO_SLOT = -1

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val Activity.inputManager get() = getSystemService(Context.INPUT_SERVICE) as? InputManager

private val InputDevice.isGamepad
    get() = sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK

private fun Int.toGamepadButton() = when (this) {
    KeyEvent.KEYCODE_BUTTON_A -> GamepadButton.SOUTH
    KeyEvent.KEYCODE_BUTTON_B -> GamepadButton.EAST
    KeyEvent.KEYCODE_BUTTON_X -> GamepadButton.WEST
    KeyEvent.KEYCODE_BUTTON_Y -> GamepadButton.NORTH
    KeyEvent.KEYCODE_BUTTON_L1 -> GamepadButton.LEFT_SHOULDER
    KeyEvent.KEYCODE_BUTTON_R1 -> GamepadButton.RIGHT_SHOULDER
    KeyEvent.KEYCODE_BUTTON_L2 -> GamepadButton.LEFT_TRIGGER
    KeyEvent.KEYCODE_BUTTON_R2 -> GamepadButton.RIGHT_TRIGGER
    KeyEvent.KEYCODE_BUTTON_THUMBL -> GamepadButton.LEFT_STICK
    KeyEvent.KEYCODE_BUTTON_THUMBR -> GamepadButton.RIGHT_STICK
    KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> GamepadButton.START
    KeyEvent.KEYCODE_BUTTON_SELECT -> GamepadButton.SELECT
    KeyEvent.KEYCODE_BUTTON_MODE -> GamepadButton.GUIDE
    KeyEvent.KEYCODE_DPAD_UP -> GamepadButton.DPAD_UP
    KeyEvent.KEYCODE_DPAD_DOWN -> GamepadButton.DPAD_DOWN
    KeyEvent.KEYCODE_DPAD_LEFT -> GamepadButton.DPAD_LEFT
    KeyEvent.KEYCODE_DPAD_RIGHT -> GamepadButton.DPAD_RIGHT
    else -> null
}
