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

import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.events.Event

/**
 * Resumes the registered [AudioContext]s that are not running: the ones the browser's autoplay policy created suspended, on the
 * first user gesture, and the ones iOS Safari interrupted for a call or Siri. It doesn't always resume those itself as the
 * interruption ends, but may leave them suspended, which they tell of. A context that a gesture has once started needs no other,
 * so they are resumed at once, and again as the page comes back into view and on every gesture, in case that was refused.
 */
internal object WebAudioUnlocker {
    const val STATE_SUSPENDED = "suspended"
    private const val STATE_INTERRUPTED = "interrupted"
    private const val VISIBILITY_EVENT = "visibilitychange"

    /** A touch `pointerdown` grants no user activation, only the `pointerup` / `touchend` that follows it does. */
    private val activationEvents = arrayOf("pointerdown", "pointerup", "keydown", "touchend")
    private val contexts = mutableListOf<AudioContext>()
    private val gestureListener: (Event) -> Unit = { resumeAll() }
    private val visibilityListener: (Event) -> Unit = { if (!isDocumentHidden()) resumeAll() }

    /** To be undone by [unregister] before the [context] is closed. */
    fun register(context: AudioContext) {
        if (contexts.contains(context)) return
        if (contexts.isEmpty()) {
            activationEvents.forEach { window.addEventListener(it, gestureListener, true) }
            document.addEventListener(VISIBILITY_EVENT, visibilityListener)
        }
        contexts.add(context)
        // Not while it is interrupted: the system holds the audio then, and the end of that is another change.
        context.onstatechange = { if (context.state == STATE_SUSPENDED) context.resumeIgnoringRejection() }
    }

    fun unregister(context: AudioContext) {
        if (contexts.remove(context)) {
            context.onstatechange = null
            if (contexts.isEmpty()) {
                removeListeners()
            }
        }
    }

    private fun resumeAll() = contexts.forEach { context ->
        if (context.state == STATE_SUSPENDED || context.state == STATE_INTERRUPTED) {
            context.resumeIgnoringRejection()
        }
    }

    /** The capture flag is part of a listener's identity, so it must match the one the listeners were added with. */
    private fun removeListeners() {
        activationEvents.forEach { window.removeEventListener(it, gestureListener, true) }
        document.removeEventListener(VISIBILITY_EVENT, visibilityListener)
    }
}

/**
 * Closing a context rejects a pending `resume()`, and so may an interruption, which would otherwise surface as an uncaught
 * promise rejection.
 */
internal fun AudioContext.resumeIgnoringRejection() {
    resume().catch { null }
}

private fun isDocumentHidden(): Boolean = js("document.hidden")
