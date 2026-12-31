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
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

class JamepadEventHandlerTest {

    /** Stands in for SDL, with no gamepad connected. */
    private class FakeControllerManager : ControllerManager(Configuration().apply { loadNativeLibrary = false }) {
        val callingThreads: MutableSet<Thread> = ConcurrentHashMap.newKeySet()
        val calls = mutableListOf<String>()

        // Its constructor asks SDL for the gamepad, and without one it is disconnected.
        private val disconnectedController = Class.forName("sun.misc.Unsafe").run {
            val unsafe = getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
            getMethod("allocateInstance", Class::class.java).invoke(unsafe, ControllerIndex::class.java) as ControllerIndex
        }

        private fun onCalled(call: String) {
            callingThreads += Thread.currentThread()
            calls += call
        }

        override fun initSDLGamepad() = onCalled("init")

        override fun quitSDLGamepad() = onCalled("quit")

        override fun update(): Boolean {
            onCalled("update")
            return false
        }

        override fun getControllerIndex(index: Int): ControllerIndex {
            callingThreads += Thread.currentThread()
            return disconnectedController
        }
    }

    /** SDL only hears of new gamepads on the thread that initialized it, while the game ticks on any and is polled on others. */
    @Test
    fun theGamepadsAreReadOnTheThreadThatInitializedThem() {
        val controllerManager = FakeControllerManager()
        val runtime = JamepadRuntime { controllerManager }
        val handlers = List(2) { JamepadEventHandler(runtime) }

        handlers.forEach { it.startListening(Array(4) { RawGamepadState() }) }
        handlers.forEach { handler ->
            handler.poll()
            thread { handler.poll() }.join()
        }
        handlers[0].stopListening()
        handlers[0].poll()
        thread { handlers[1].stopListening() }.join()

        assertEquals(listOf("init", "update", "update", "update", "update", "quit"), controllerManager.calls)
        assertEquals(1, controllerManager.callingThreads.size, "Used on ${controllerManager.callingThreads}.")
    }
}
