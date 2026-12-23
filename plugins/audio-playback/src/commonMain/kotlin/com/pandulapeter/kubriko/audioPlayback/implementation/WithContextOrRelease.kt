/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/**
 * Runs [create] like [withContext], which drops the result when the caller is cancelled before it gets it: such a result
 * is handed to [release] instead.
 */
internal suspend fun <T : Any> withContextOrRelease(
    context: CoroutineContext,
    release: (T) -> Unit,
    create: suspend CoroutineScope.() -> T?,
): T? {
    var created: T? = null
    return try {
        withContext(context) { create().also { created = it } }
    } catch (exception: CancellationException) {
        created?.let(release)
        throw exception
    }
}
