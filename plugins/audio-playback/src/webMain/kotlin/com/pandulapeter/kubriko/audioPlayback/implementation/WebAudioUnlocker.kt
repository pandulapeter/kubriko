/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.kubriko.audioPlayback.implementation

import kotlinx.browser.window
import org.w3c.dom.events.Event

/**
 * Resumes the registered [AudioContext]s that are not running on every user gesture: the ones the browser's autoplay policy
 * created suspended, and the ones iOS Safari interrupted for a call or Siri. The latter are not always resumed by the browser
 * as the interruption ends, and may be left suspended.
 */
internal object WebAudioUnlocker {
    const val STATE_SUSPENDED = "suspended"
    private const val STATE_INTERRUPTED = "interrupted"

    /** A touch `pointerdown` grants no user activation, only the `pointerup` / `touchend` that follows it does. */
    private val activationEvents = arrayOf("pointerdown", "pointerup", "keydown", "touchend")
    private val contexts = mutableListOf<AudioContext>()
    private val gestureListener: (Event) -> Unit = { onGesture() }

    /** To be undone by [unregister] before the [context] is closed. */
    fun register(context: AudioContext) {
        if (contexts.contains(context)) return
        if (contexts.isEmpty()) {
            activationEvents.forEach { window.addEventListener(it, gestureListener, true) }
        }
        contexts.add(context)
    }

    fun unregister(context: AudioContext) {
        if (contexts.remove(context) && contexts.isEmpty()) {
            removeListeners()
        }
    }

    private fun onGesture() = contexts.forEach { context ->
        if (context.state == STATE_SUSPENDED || context.state == STATE_INTERRUPTED) {
            context.resumeIgnoringRejection()
        }
    }

    /** The capture flag is part of a listener's identity, so it must match the one the listeners were added with. */
    private fun removeListeners() = activationEvents.forEach { window.removeEventListener(it, gestureListener, true) }
}

/**
 * Closing a context rejects a pending `resume()`, and so may an interruption, which would otherwise surface as an uncaught
 * promise rejection.
 */
internal fun AudioContext.resumeIgnoringRejection() {
    resume().catch { null }
}
