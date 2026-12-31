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
import com.studiohartman.jamepad.ControllerManager

/**
 * Jamepad wraps a single SDL instance for the whole process, while a Kubriko application may well run several
 * [com.pandulapeter.kubriko.Kubriko] instances at once. Reference counting keeps the last one standing from
 * shutting SDL down under the others.
 *
 * SDL is only ever touched on one [thread]: on macOS it hears of gamepads plugged in and out in the run loop of the thread that
 * initialized it, and on Windows only that thread can close the window it listens with. That also keeps one instance from
 * reading a handle that another one closes.
 *
 * A failure to load the native library leaves the plugin inert rather than taking the game down with it: a
 * desktop build that can't reach a gamepad is still perfectly playable with a keyboard.
 */
internal class JamepadRuntime(private val newControllerManager: () -> ControllerManager) {

    private val thread = DedicatedThread("Kubriko gamepad input")
    private var controllerManager: ControllerManager? = null
    private var referenceCount = 0
    private var isUnavailable = false

    /**
     * Returns once [action] has run on the [thread]. Everything of the [ControllerManager], [acquire], and [release] are only to
     * be called there or in a [newTask].
     */
    fun runOnThread(action: Runnable) = thread.runAndWait(action)

    fun newTask(action: Runnable) = thread.Task(action)

    fun acquire(): ControllerManager? {
        if (controllerManager == null && !isUnavailable) {
            controllerManager = try {
                newControllerManager().apply { initSDLGamepad() }
            } catch (_: Throwable) {
                isUnavailable = true
                null
            }
        }
        return controllerManager?.also { referenceCount++ }
    }

    fun release() {
        referenceCount--
        if (referenceCount <= 0) {
            referenceCount = 0
            controllerManager?.quitSDLGamepad()
            controllerManager = null
        }
    }

    companion object {
        /**
         * How many SDL device indices are scanned for gamepads. SDL counts every joystick (flight sticks, wheels, 3D mice)
         * in its device indices, so scanning only `MAX_GAMEPAD_COUNT` of them would let such a device hide a pad.
         */
        const val DEVICE_INDEX_COUNT = 16

        /**
         * The mapping database handed to Jamepad, which insists on loading one and prints a stack trace when it can't -
         * its own default path naming a file it does not ship. The bundled one is deliberately empty, leaving SDL's
         * compiled-in database and its native drivers in charge; the name is Kubriko's own rather than the
         * `gamecontrollerdb.txt` Jamepad looks for by default, so a game that ships that file keeps its own copy.
         */
        private const val MAPPINGS_PATH = "/kubriko-gamepad-mappings.txt"

        val shared = JamepadRuntime {
            ControllerManager(Configuration().apply { maxNumControllers = DEVICE_INDEX_COUNT }, MAPPINGS_PATH)
        }
    }
}
