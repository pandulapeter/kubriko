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

import com.pandulapeter.kubriko.manager.MetadataManager

internal expect fun getDefaultFocusDebounce(): Long

internal expect fun getPlatform(): MetadataManager.Platform

/**
 * A hash code that [any] keeps for as long as it lives, whatever its own `hashCode` tells. The web has none to offer, so there it is its
 * `hashCode`: nothing changes that while other code runs, as the web has one thread.
 */
internal expect fun identityHashOf(any: Any): Int

/**
 * Suspends until the platform has had a chance to do other work on this thread: a `yield()` where the dispatcher has
 * threads of its own, and a new task of the browser's event loop on the web.
 */
internal expect suspend fun yieldToPlatform()
