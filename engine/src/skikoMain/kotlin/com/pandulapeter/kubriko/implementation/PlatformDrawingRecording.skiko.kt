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

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.skiaCanvas
import org.jetbrains.skia.Picture
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect

/**
 * A Skia picture. It keeps a reference to every mesh drawn into it, so replaying one skips the copies a direct draw
 * makes on its way into Skia, and on the web the crossing into it as well.
 */
internal actual class PlatformDrawingRecording {
    private val recorder = PictureRecorder()
    private var picture: Picture? = null

    actual fun begin(left: Float, top: Float, right: Float, bottom: Float): Canvas =
        recorder.beginRecording(Rect.makeLTRB(left, top, right, bottom)).asComposeCanvas()

    actual fun end() {
        // Whatever the frame already replayed the old picture into holds its own reference to the contents.
        picture?.close()
        picture = recorder.finishRecordingAsPicture()
    }

    actual fun draw(canvas: Canvas) {
        picture?.let { canvas.skiaCanvas.drawPicture(it) }
    }

    actual fun release() {
        picture?.close()
        picture = null
    }
}
