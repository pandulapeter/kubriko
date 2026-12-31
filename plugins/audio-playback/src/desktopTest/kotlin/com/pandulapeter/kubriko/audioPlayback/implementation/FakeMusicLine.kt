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

import javax.sound.sampled.SourceDataLine

/** [write] gets the number of bytes to play, and returns how many of them the line takes. */
internal class FakeMusicLine(
    private val write: (byteCount: Int) -> Int,
) {
    @Volatile
    var isClosed = false
        private set

    val line: SourceDataLine = fakeLine { name, arguments ->
        when (name) {
            "write" -> return@fakeLine write(arguments[2] as Int)
            "close" -> isClosed = true
        }
        null
    }
}
