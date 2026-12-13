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

import android.graphics.Picture
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.ceil
import kotlin.math.floor

/**
 * A framework picture, which a hardware canvas replays from its own display list. One only records from its own
 * origin, so the content is shifted there while recording and back while drawing.
 */
internal actual class PlatformDrawingRecording {
    private var picture: Picture? = null
    private var left = 0f
    private var top = 0f

    actual fun begin(left: Float, top: Float, right: Float, bottom: Float): Canvas {
        // A picture is immutable once it has been drawn into a display list, so every recording gets its own.
        val recording = Picture()
        picture = recording
        this.left = floor(left)
        this.top = floor(top)
        val canvas = recording.beginRecording(ceil(right - this.left).toInt().coerceAtLeast(1), ceil(bottom - this.top).toInt().coerceAtLeast(1))
        canvas.translate(-this.left, -this.top)
        return Canvas(canvas)
    }

    actual fun end() {
        picture?.endRecording()
    }

    actual fun draw(canvas: Canvas) {
        val picture = picture ?: return
        val nativeCanvas = canvas.nativeCanvas
        nativeCanvas.save()
        nativeCanvas.translate(left, top)
        nativeCanvas.drawPicture(picture)
        nativeCanvas.restore()
    }

    actual fun release() {
        picture = null
    }
}
