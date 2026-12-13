/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.helpers

import androidx.compose.ui.graphics.Canvas
import com.pandulapeter.kubriko.implementation.PlatformDrawingRecording

/**
 * Drawing recorded once and replayed with one call per frame, for content that stays the same across many frames:
 * a static part of a scene built from [TriangleBatch] geometry, in the case this exists for.
 *
 * A batch flushed straight to the frame's canvas is filled, copied, and handed to the platform again every frame.
 * Flushed into [beginRecording]'s canvas instead, the platform keeps the mesh, and [draw] replays it without any
 * per-vertex work on the calling side. Whatever is recorded is fixed, the paints, shaders, and textures it was drawn
 * with included: a shader's uniforms are the ones it had while recording. The canvas [draw] is given may carry any
 * transform or clip, so panning a recording costs nothing.
 *
 * Recording allocates, so it belongs to the frames on which the content changes rather than to every frame. An
 * instance holds platform memory until [clear] is called or it is garbage collected, and is not thread-safe.
 */
class RetainedDrawing {
    private val recording = PlatformDrawingRecording()
    private var isRecording = false

    /** Whether a finished recording is held, which is when [draw] draws anything. */
    var isRecorded = false
        private set

    /**
     * Starts a new recording, replacing the one held once [endRecording] is called, and returns the canvas to draw
     * it into. The bounds are those of everything that will be drawn, in that canvas's own coordinates, which are
     * also the coordinates [draw] replays it in; drawing outside them may be clipped. The canvas is only valid until
     * [endRecording].
     */
    fun beginRecording(left: Float, top: Float, right: Float, bottom: Float): Canvas {
        check(!isRecording) { "A recording is already in progress." }
        isRecording = true
        return recording.begin(left, top, right, bottom)
    }

    /** Finishes the recording [beginRecording] started and keeps it for [draw]. */
    fun endRecording() {
        check(isRecording) { "No recording is in progress." }
        isRecording = false
        recording.end()
        isRecorded = true
    }

    /** Replays the held recording onto [canvas], under whatever transform and clip it carries. Draws nothing without one. */
    fun draw(canvas: Canvas) {
        if (isRecorded) recording.draw(canvas)
    }

    /** Lets go of the held recording and the platform memory behind it. The instance can record again afterwards. */
    fun clear() {
        check(!isRecording) { "A recording is in progress." }
        isRecorded = false
        recording.release()
    }
}
