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
import kotlin.js.toJsReference

internal actual fun getDefaultFocusDebounce() = 0L

internal actual fun getPlatform(): MetadataManager.Platform = MetadataManager.Platform.Web(
    userAgent = window.navigator.userAgent,
)

/** Kotlin/Wasm keeps its own identity hash code to itself, but the browser can tell any two objects apart. */
internal actual fun identityHashOf(any: Any) = identityHashOf(identityHasher, any.toJsReference())

private val identityHasher by lazy { createIdentityHasher() }

/** Returns the JavaScript function that numbers the objects it is asked about, without keeping them from being collected. */
@JsFun(
    """() => {
    const hashes = new WeakMap();
    let latest = 0;
    return (object) => {
        let hash = hashes.get(object);
        if (hash === undefined) {
            hash = latest = (latest + 1) | 0;
            hashes.set(object, hash);
        }
        return hash;
    };
}""",
)
private external fun createIdentityHasher(): JsAny

@JsFun("(hasher, object) => hasher(object)")
private external fun identityHashOf(hasher: JsAny, any: JsAny): Int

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
