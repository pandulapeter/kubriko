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

import com.studiohartman.jamepad.Configuration
import com.studiohartman.jamepad.ControllerIndex
import com.studiohartman.jamepad.ControllerManager

/** Stands in for SDL, with no gamepad connected. Tells [onCalled] of what it is asked, on the thread that asks. */
internal class FakeControllerManager(private val onCalled: (Call) -> Unit) : ControllerManager(Configuration().apply { loadNativeLibrary = false }) {

    enum class Call { INIT, UPDATE, GET_CONTROLLER, QUIT }

    // Its constructor asks SDL for the gamepad, and without one it is disconnected.
    private val disconnectedController = Class.forName("sun.misc.Unsafe").run {
        val unsafe = getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
        getMethod("allocateInstance", Class::class.java).invoke(unsafe, ControllerIndex::class.java) as ControllerIndex
    }

    override fun initSDLGamepad() = onCalled(Call.INIT)

    override fun quitSDLGamepad() = onCalled(Call.QUIT)

    override fun update(): Boolean {
        onCalled(Call.UPDATE)
        return false
    }

    override fun getControllerIndex(index: Int): ControllerIndex {
        onCalled(Call.GET_CONTROLLER)
        return disconnectedController
    }
}
