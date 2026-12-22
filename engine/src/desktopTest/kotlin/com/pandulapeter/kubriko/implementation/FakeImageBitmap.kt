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

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces

/** A bitmap of one color without any graphics behind it, which counts how often its pixels are read ([ImageBitmap.meanArgb][com.pandulapeter.kubriko.helpers.extensions.meanArgb] reads row by row). */
internal class FakeImageBitmap(
    override val width: Int = 8,
    override val height: Int = 8,
    private val argb: Int = -1,
) : ImageBitmap {
    var readCount = 0
        private set
    override val colorSpace: ColorSpace = ColorSpaces.Srgb
    override val config = ImageBitmapConfig.Argb8888
    override val hasAlpha = true

    override fun readPixels(
        buffer: IntArray,
        startX: Int,
        startY: Int,
        width: Int,
        height: Int,
        bufferOffset: Int,
        stride: Int,
    ) {
        readCount++
        for (row in 0 until height) buffer.fill(argb, bufferOffset + row * stride, bufferOffset + row * stride + width)
    }

    override fun prepareToDraw() = Unit
}
