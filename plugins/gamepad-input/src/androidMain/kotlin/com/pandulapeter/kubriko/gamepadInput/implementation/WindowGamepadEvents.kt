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

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/**
 * The motion and key events of one window that no view of it used, for every [GamepadEventHandler] listening to that window.
 * They share one pair of listeners because a view has a single motion listener, and the system stops at the first key listener
 * that uses an event.
 */
internal class WindowGamepadEvents private constructor(
    private val decorView: View,
) : View.OnGenericMotionListener,
    View.OnUnhandledKeyEventListener {
    private val motionEvents = EventFanOut<MotionEvent>()
    private val keyEvents = EventFanOut<KeyEvent>()

    /** Has to be called on the main thread. */
    fun add(onMotionEvent: (MotionEvent) -> Boolean, onKeyEvent: (KeyEvent) -> Boolean) {
        motionEvents.add(onMotionEvent)
        keyEvents.add(onKeyEvent)
    }

    /** Can be called on any thread. */
    fun remove(onMotionEvent: (MotionEvent) -> Boolean, onKeyEvent: (KeyEvent) -> Boolean) {
        if (mainHandler.looper.isCurrentThread) {
            removeOnMainThread(onMotionEvent, onKeyEvent)
        } else {
            mainHandler.post { removeOnMainThread(onMotionEvent, onKeyEvent) }
        }
    }

    override fun onGenericMotion(v: View, event: MotionEvent) = motionEvents.dispatch(event)

    override fun onUnhandledKeyEvent(v: View, event: KeyEvent) = keyEvents.dispatch(event)

    private fun removeOnMainThread(onMotionEvent: (MotionEvent) -> Boolean, onKeyEvent: (KeyEvent) -> Boolean) {
        motionEvents.remove(onMotionEvent)
        keyEvents.remove(onKeyEvent)
        // Posted, since the view fails if its last key listeners are removed while it is going through them.
        if (keyEvents.isEmpty) mainHandler.post(::detachIfUnused)
    }

    private fun detachIfUnused() {
        if (keyEvents.isEmpty) {
            decorView.setOnGenericMotionListener(null)
            decorView.removeOnUnhandledKeyEventListener(this)
            instances.remove(decorView)
        }
    }

    companion object {
        private val mainHandler = Handler(Looper.getMainLooper())

        /** Only touched on the main thread. The values are weak as they refer to their keys: the view itself keeps its listeners. */
        private val instances = WeakHashMap<View, WeakReference<WindowGamepadEvents>>()

        /** Has to be called on the main thread. */
        fun of(decorView: View) = instances[decorView]?.get() ?: WindowGamepadEvents(decorView).also {
            instances[decorView] = WeakReference(it)
            decorView.setOnGenericMotionListener(it)
            decorView.addOnUnhandledKeyEventListener(it)
        }
    }
}
