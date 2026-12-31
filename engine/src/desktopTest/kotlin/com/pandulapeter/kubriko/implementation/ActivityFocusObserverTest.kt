/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.implementation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActivityFocusObserverTest {

    private val app = FakeApp()

    @Test
    fun theShadeTakesTheFocusAndGivesItBack() {
        app.start()
        assertTrue(app.isFocused)
        app.moveFocusTo(null)
        assertFalse(app.isFocused)
        app.moveFocusTo(FakeApp.ACTIVITY)
        assertTrue(app.isFocused)
    }

    @Test
    fun aDialogIsFoundAsItTakesTheFocus() {
        app.start()
        app.windows += "dialog"
        app.moveFocusTo("dialog")
        assertTrue(app.isFocused)
        app.moveFocusTo(null)
        assertFalse(app.isFocused)
        app.moveFocusTo("dialog")
        assertTrue(app.isFocused)
        app.windows -= "dialog"
        app.moveFocusTo(FakeApp.ACTIVITY)
        assertTrue(app.isFocused)
    }

    @Test
    fun aDialogOpenedLongAfterTheFocusWasLostIsFound() {
        app.start()
        app.moveFocusTo(null)
        repeat(10) { app.runCheck() }
        assertFalse(app.isFocused)
        app.windows += "dialog"
        app.runCheck()
        app.moveFocusTo("dialog")
        assertTrue(app.isFocused)
    }

    @Test
    fun aDialogThatGotTheFocusUnheardIsFound() {
        app.start()
        app.moveFocusTo(null)
        app.windows += "dialog"
        app.moveFocusTo("dialog")
        assertFalse(app.isFocused)
        app.runCheck()
        assertTrue(app.isFocused)
    }

    @Test
    fun nothingIsCheckedWhileFocusedOrPaused() {
        app.start()
        assertNull(app.checkDelay)
        app.moveFocusTo(null)
        assertNotNull(app.checkDelay)
        app.moveFocusTo(FakeApp.ACTIVITY)
        assertNull(app.checkDelay)
        app.moveFocusTo(null)
        app.setResumed(false)
        assertNull(app.checkDelay)
        app.setResumed(true)
        assertNotNull(app.checkDelay)
    }

    @Test
    fun everyWindowIsListenedToOnceAndNoneAfterStopping() {
        app.start()
        app.windows += "dialog"
        app.moveFocusTo("dialog")
        app.moveFocusTo(null)
        app.runCheck()
        assertEquals(listOf(FakeApp.ACTIVITY, "dialog"), app.listenedWindows)
        app.stop()
        assertEquals(emptyList(), app.listenedWindows)
        assertNull(app.checkDelay)
    }

    /** Behaves as the system does: a window hears only of its own focus, and nobody of a new window. */
    private class FakeApp {
        var isFocused = false
            private set
        var checkDelay: Long? = null
            private set
        val listenedWindows = mutableListOf<String>()
        var windows = listOf(ACTIVITY)
        private var focusedWindow: String? = ACTIVITY
        private var isResumed = true
        private val observer = Observer()

        fun start() = observer.start()

        fun stop() = observer.stop()

        fun setResumed(isResumed: Boolean) {
            this.isResumed = isResumed
            observer.onEvent()
        }

        /** The window that has the focus loses it before the other one gets it. */
        fun moveFocusTo(window: String?) {
            val previousWindow = focusedWindow
            focusedWindow = null
            if (previousWindow in listenedWindows) observer.onEvent()
            focusedWindow = window
            if (window in listenedWindows) observer.onEvent()
        }

        fun runCheck() {
            assertNotNull(checkDelay)
            checkDelay = null
            observer.onEvent()
        }

        private inner class Observer : ActivityFocusObserver<String>({ isFocused = it }) {
            override val isResumed get() = this@FakeApp.isResumed
            override val isInMultiWindowMode = false

            fun onEvent() = update()

            override fun getWindows() = windows

            override fun hasFocus(window: String) = window == focusedWindow

            override fun listenTo(window: String) {
                listenedWindows += window
            }

            override fun stopListeningTo(window: String) {
                listenedWindows -= window
            }

            override fun scheduleCheck(delayInMilliseconds: Long) {
                checkDelay = delayInMilliseconds
            }

            override fun cancelCheck() {
                checkDelay = null
            }
        }

        companion object {
            const val ACTIVITY = "activity"
        }
    }
}
