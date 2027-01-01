/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.studiohartman.jamepad

/**
 * A gamepad of the tests. Comes before Jamepad's own class of this name on their class path, which is final and only holds what
 * SDL tells it.
 */
class ControllerIndex(private val index: Int) {
    var isConnected = false
        private set
    private val axes = FloatArray(ControllerAxis.entries.size)
    private val buttons = BooleanArray(ControllerButton.entries.size)
    val name: String
        get() {
            ensureConnected()
            return "Gamepad $index"
        }
    val deviceInstanceID: Int
        get() {
            ensureConnected()
            return index
        }

    fun connect() {
        isConnected = true
    }

    fun disconnect() {
        isConnected = false
    }

    fun setAxis(axis: ControllerAxis, value: Float) {
        axes[axis.ordinal] = value
    }

    fun setButton(button: ControllerButton, isPressed: Boolean) {
        buttons[button.ordinal] = isPressed
    }

    fun getAxisState(axis: ControllerAxis): Float {
        ensureConnected()
        return axes[axis.ordinal]
    }

    fun isButtonPressed(button: ControllerButton): Boolean {
        ensureConnected()
        return buttons[button.ordinal]
    }

    private fun ensureConnected() {
        if (!isConnected) throw ControllerUnpluggedException()
    }
}
