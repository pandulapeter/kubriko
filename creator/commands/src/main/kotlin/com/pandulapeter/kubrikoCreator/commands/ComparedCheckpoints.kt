/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.project.FileCheckpoint
import com.pandulapeter.kubrikoCreator.project.FileCheckpoints
import java.io.IOException

/**
 * The files as they are now, only to be compared: by their sizes and times if what they hold can't be kept, or null if they
 * can't even be listed. Blocks.
 */
internal fun FileCheckpoints.takeForComparing(): FileCheckpoint? = try {
    take().also { release(it) }.forComparing()
} catch (_: IOException) {
    stampsOrNull()
}

/**
 * [now] as it can be compared with [earlier], taken again if [earlier] knows only the files' sizes and times, or null if it
 * can't be, as when only [now] does. Blocks.
 */
internal fun FileCheckpoints.comparable(now: FileCheckpoint, earlier: FileCheckpoint): FileCheckpoint? = when {
    now.isOfStamps == earlier.isOfStamps -> now
    earlier.isOfStamps -> stampsOrNull()
    else -> null
}

private fun FileCheckpoints.stampsOrNull() = try {
    takeStamps()
} catch (_: IOException) {
    null
}
