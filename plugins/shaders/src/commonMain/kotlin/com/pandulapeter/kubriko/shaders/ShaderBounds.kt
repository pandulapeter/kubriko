/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.shaders

import androidx.compose.ui.geometry.Size
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The part of its layer a generative [Shader] paints, in the layer's pixels (see [Shader.State.drawBounds]). Mutable, so
 * that moving it on every frame allocates nothing. Starts out empty.
 */
class ShaderBounds {

    /** The left edge. */
    var left = 0f
        private set

    /** The top edge. */
    var top = 0f
        private set

    /** The right edge. */
    var right = 0f
        private set

    /** The bottom edge. */
    var bottom = 0f
        private set

    /** Whether there is nothing to paint, in which case the shader is not drawn at all. */
    val isEmpty get() = right <= left || bottom <= top

    /** Moves every edge. They may reach past the layer, which cuts them, and lie between pixels, which rounds them outward. */
    fun set(left: Float, top: Float, right: Float, bottom: Float) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    /** Leaves nothing to paint. */
    fun setEmpty() = set(0f, 0f, 0f, 0f)
}

// The rectangle to draw for these bounds in a layer of a given size, edge by edge so that nothing is allocated for it.

internal fun ShaderBounds?.isEmptyIn(layerSize: Size) = this != null &&
    (isEmpty || rightIn(layerSize) <= leftIn(layerSize) || bottomIn(layerSize) <= topIn(layerSize))

internal fun ShaderBounds?.leftIn(layerSize: Size) = if (this == null) 0f else floor(left).coerceIn(0f, layerSize.width)

internal fun ShaderBounds?.topIn(layerSize: Size) = if (this == null) 0f else floor(top).coerceIn(0f, layerSize.height)

internal fun ShaderBounds?.rightIn(layerSize: Size) = if (this == null) layerSize.width else ceil(right).coerceIn(0f, layerSize.width)

internal fun ShaderBounds?.bottomIn(layerSize: Size) = if (this == null) layerSize.height else ceil(bottom).coerceIn(0f, layerSize.height)
