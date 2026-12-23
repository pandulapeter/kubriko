/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive

/**
 * Runs [build] while [ready] gets a device ready, returning what both returned once they are done, or null as soon as
 * either returned null, cancelling the other. The build starts first, so a device found missing at once still stops a build
 * that began rather than one that never ran.
 */
internal suspend fun <B : Any, T : Any> builtAlongside(build: suspend () -> B?, ready: suspend () -> T?): Pair<B, T>? = coroutineScope {
    val building = async(start = CoroutineStart.UNDISPATCHED) { build() }
    val device = async { ready().also { if (it == null) building.cancel() } }
    val built = try {
        building.await()
    } catch (exception: CancellationException) {
        ensureActive()
        null
    }
    if (built == null) null.also { device.cancel() } else device.await()?.let { built to it }
}
