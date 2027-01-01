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

import androidx.compose.runtime.Composable
import com.pandulapeter.kubriko.gamepadInput.GamepadButton
import com.pandulapeter.kubriko.gamepadInput.GamepadInputManager.Companion.MAX_GAMEPAD_COUNT
import com.pandulapeter.kubriko.gamepadInput.implementation.GamepadSlotAssignment.Companion.NO_INSTANCE
import com.pandulapeter.kubriko.gamepadInput.implementation.JamepadRuntime.Companion.DEVICE_INDEX_COUNT
import com.studiohartman.jamepad.ControllerAxis
import com.studiohartman.jamepad.ControllerButton
import com.studiohartman.jamepad.ControllerIndex
import com.studiohartman.jamepad.ControllerManager
import com.studiohartman.jamepad.ControllerUnpluggedException

/** Reads the gamepads on the thread of the [runtime], whichever one asks. */
internal class JamepadEventHandler(private val runtime: JamepadRuntime) : GamepadEventHandler {

    @Volatile
    private var controllerManager: ControllerManager? = null

    @Volatile
    private var gamepads: Array<RawGamepadState>? = null
    private val slotAssignment = GamepadSlotAssignment(MAX_GAMEPAD_COUNT)
    private val connectedIds = IntArray(DEVICE_INDEX_COUNT)
    private val deviceIndexOfConnectedId = IntArray(DEVICE_INDEX_COUNT)
    private val deviceIndexOfSlot = IntArray(MAX_GAMEPAD_COUNT)
    private val readInstanceIds = IntArray(MAX_GAMEPAD_COUNT) { NO_INSTANCE }
    private val pollTask = runtime.newTask(::pollOnRuntimeThread)

    override val isPollFinishedAtOnce = false

    @Composable
    override fun isValid() = true

    override fun startListening(gamepads: Array<RawGamepadState>) = runtime.runOnThread {
        this.gamepads = gamepads
        controllerManager = runtime.acquire()
    }

    override fun stopListening() = runtime.runOnThread {
        if (controllerManager != null) {
            controllerManager = null
            runtime.release()
        }
        gamepads = null
        slotAssignment.clear()
        readInstanceIds.fill(NO_INSTANCE)
    }

    /**
     * Doesn't wait for the poll without a gamepad, and only for a moment with one: the values are then from the previous poll,
     * and a button found pressed later stays a tap until a tick reports it.
     */
    override fun poll() {
        if (controllerManager == null) return
        pollTask.request()
        if (gamepads?.any { it.isConnected } == true) pollTask.await(LONGEST_WAIT_IN_NANOSECONDS)
        pollTask.throwFailure()
    }

    /** Waits for the poll that may be running. Later ones read nothing until the focus is back. */
    override fun onFocusLost() {
        if (controllerManager != null) runtime.runOnThread {}
    }

    private fun pollOnRuntimeThread() {
        val controllerManager = controllerManager ?: return
        val gamepads = gamepads ?: return
        controllerManager.update()
        // Reconciled on every poll: only the first handler to call update() after a hot-plug sees it return true.
        var connectedCount = 0
        for (deviceIndex in 0 until DEVICE_INDEX_COUNT) {
            val controller = controllerManager.getControllerIndex(deviceIndex)
            if (!controller.isConnected) continue
            val instanceId = try {
                controller.deviceInstanceID
            } catch (_: ControllerUnpluggedException) {
                continue
            }
            if (instanceId < 0) continue
            connectedIds[connectedCount] = instanceId
            deviceIndexOfConnectedId[connectedCount] = deviceIndex
            connectedCount++
        }
        slotAssignment.reconcile(connectedIds, connectedCount)
        for (index in 0 until connectedCount) {
            val slot = slotAssignment.slotOf(connectedIds[index])
            if (slot != GamepadSlotAssignment.NO_SLOT) {
                deviceIndexOfSlot[slot] = deviceIndexOfConnectedId[index]
            }
        }
        for (slot in gamepads.indices) {
            val gamepad = gamepads[slot]
            val instanceId = slotAssignment.instanceIds[slot]
            if (instanceId == NO_INSTANCE) {
                if (gamepad.isConnected) {
                    gamepad.reset()
                }
                readInstanceIds[slot] = NO_INSTANCE
                continue
            }
            val controller = controllerManager.getControllerIndex(deviceIndexOfSlot[slot])
            try {
                if (readInstanceIds[slot] != instanceId) {
                    gamepad.reset()
                    gamepad.name = controller.name
                    gamepad.isConnected = true
                    readInstanceIds[slot] = instanceId
                }
                gamepad.read(controller)
            } catch (_: ControllerUnpluggedException) {
                gamepad.reset()
                readInstanceIds[slot] = NO_INSTANCE
            }
        }
    }

    private fun RawGamepadState.read(controller: ControllerIndex) {
        if (!isListening()) return
        leftStickX = controller.getAxisState(ControllerAxis.LEFTX)
        leftStickY = controller.getAxisState(ControllerAxis.LEFTY)
        rightStickX = controller.getAxisState(ControllerAxis.RIGHTX)
        rightStickY = controller.getAxisState(ControllerAxis.RIGHTY)
        leftTrigger = controller.getAxisState(ControllerAxis.TRIGGERLEFT)
        rightTrigger = controller.getAxisState(ControllerAxis.TRIGGERRIGHT)
        val buttons = GamepadButton.entries
        for (index in buttons.indices) {
            CONTROLLER_BUTTONS[index]?.let { setButton(buttons[index], controller.isButtonPressed(it)) }
        }
        isOutdated = false
    }

    private companion object {
        /** A poll takes some hundredths of this, unless the machine is busy. */
        const val LONGEST_WAIT_IN_NANOSECONDS = 1_000_000L

        /**
         * The Jamepad counterpart of every [GamepadButton], indexed by ordinal. The triggers are null because they are
         * derived from their axes instead.
         */
        val CONTROLLER_BUTTONS = arrayOf(
            ControllerButton.A,
            ControllerButton.B,
            ControllerButton.X,
            ControllerButton.Y,
            ControllerButton.LEFTBUMPER,
            ControllerButton.RIGHTBUMPER,
            null,
            null,
            ControllerButton.LEFTSTICK,
            ControllerButton.RIGHTSTICK,
            ControllerButton.DPAD_UP,
            ControllerButton.DPAD_DOWN,
            ControllerButton.DPAD_LEFT,
            ControllerButton.DPAD_RIGHT,
            ControllerButton.START,
            ControllerButton.BACK,
            ControllerButton.GUIDE,
        )
    }
}
