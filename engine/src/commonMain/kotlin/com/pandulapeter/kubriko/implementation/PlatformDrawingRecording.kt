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

/**
 * The platform's own display list behind [com.pandulapeter.kubriko.helpers.RetainedDrawing], which guards the call
 * order: [end] follows [begin], and [draw] is only called while a finished recording is held.
 */
internal expect class PlatformDrawingRecording() {

    fun begin(left: Float, top: Float, right: Float, bottom: Float): Canvas

    fun end()

    fun draw(canvas: Canvas)

    fun release()
}
