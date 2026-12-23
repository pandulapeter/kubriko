/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput.implementation

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/**
 * The keys of one window that no view of it used, for every [KeyboardEventHandler] listening to that window. They share one
 * listener because the system stops at the first one that uses an event.
 */
internal class WindowKeyEvents private constructor(private val decorView: View) : View.OnUnhandledKeyEventListener {
    private val keyEvents = EventFanOut<KeyEvent>()

    /** Has to be called on the main thread. */
    fun add(onKeyEvent: (KeyEvent) -> Boolean) = keyEvents.add(onKeyEvent)

    /** Can be called on any thread. */
    fun remove(onKeyEvent: (KeyEvent) -> Boolean) {
        if (mainHandler.looper.isCurrentThread) removeOnMainThread(onKeyEvent) else mainHandler.post { removeOnMainThread(onKeyEvent) }
    }

    override fun onUnhandledKeyEvent(v: View, event: KeyEvent) = keyEvents.dispatch(event)

    private fun removeOnMainThread(onKeyEvent: (KeyEvent) -> Boolean) {
        keyEvents.remove(onKeyEvent)
        // Posted, since the view fails if its last listeners are removed while it is going through them.
        if (keyEvents.isEmpty) mainHandler.post(::detachIfUnused)
    }

    private fun detachIfUnused() {
        if (keyEvents.isEmpty) {
            decorView.removeOnUnhandledKeyEventListener(this)
            instances.remove(decorView)
        }
    }

    companion object {
        private val mainHandler = Handler(Looper.getMainLooper())

        /** Only touched on the main thread. The values are weak as they refer to their keys: the view itself keeps its listener. */
        private val instances = WeakHashMap<View, WeakReference<WindowKeyEvents>>()

        /** Has to be called on the main thread. */
        fun of(decorView: View) = instances[decorView]?.get() ?: WindowKeyEvents(decorView).also {
            instances[decorView] = WeakReference(it)
            decorView.addOnUnhandledKeyEventListener(it)
        }
    }
}
