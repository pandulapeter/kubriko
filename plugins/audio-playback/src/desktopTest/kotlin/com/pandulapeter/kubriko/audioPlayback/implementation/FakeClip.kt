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

import javax.sound.sampled.Clip
import javax.sound.sampled.LineEvent
import javax.sound.sampled.LineListener

/** [readFramePosition] is what the clip tells whenever it is asked how far it has got. */
internal class FakeClip(
    private val readFramePosition: () -> Long = { 0L },
) {
    private var listener: LineListener? = null

    @Volatile
    var startCount = 0
        private set

    @Volatile
    var isClosed = false
        private set

    @Volatile
    var wasStartedAfterClosing = false
        private set

    val clip: Clip = fakeLine { name, arguments ->
        when (name) {
            "addLineListener" -> listener = arguments[0] as LineListener
            "start" -> {
                startCount++
                wasStartedAfterClosing = isClosed
            }
            "close" -> isClosed = true
            "getLongFramePosition" -> return@fakeLine readFramePosition()
        }
        null
    }

    fun reachEnd() {
        listener?.update(LineEvent(clip, LineEvent.Type.STOP, 0L))
    }
}
