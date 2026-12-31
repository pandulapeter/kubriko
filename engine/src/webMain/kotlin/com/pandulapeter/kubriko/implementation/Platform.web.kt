/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.pandulapeter.kubriko.implementation

import com.pandulapeter.kubriko.manager.MetadataManager
import kotlinx.browser.window
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

internal actual fun getDefaultFocusDebounce() = 0L

internal actual fun getPlatform(): MetadataManager.Platform = MetadataManager.Platform.Web(
    userAgent = window.navigator.userAgent,
)

internal actual fun identityHashOf(any: Any) = any.hashCode()

/**
 * A message between the two ports of a channel is a task of its own, so the browser can take input and draw before it.
 * Unlike timers and animation frames, messages are neither clamped to a minimum delay nor held back in a hidden tab.
 */
internal actual suspend fun yieldToPlatform() = suspendCancellableCoroutine { continuation ->
    postTask(taskPoster) { continuation.resume(Unit) }
}

private val taskPoster by lazy { createTaskPoster() }

/** Returns the JavaScript function [postTask] calls, kept opaque: it takes a function itself, which Kotlin need not declare. */
@JsFun(
    """() => {
    const channel = new MessageChannel();
    const waiting = [];
    channel.port1.onmessage = () => {
        const resume = waiting.shift();
        if (resume) resume();
    };
    return (resume) => {
        waiting.push(resume);
        channel.port2.postMessage(0);
    };
}""",
)
private external fun createTaskPoster(): JsAny

@JsFun("(post, resume) => post(resume)")
private external fun postTask(post: JsAny, resume: () -> Unit)
