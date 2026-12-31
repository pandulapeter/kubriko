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
import com.pandulapeter.kubriko.implementation.drawTriangles

/**
 * Hands the accumulated triangles to the native call, with texture coordinates only when something samples them:
 * a batch without [TriangleBatch.shader] or [TriangleBatch.texture], or without a single textured vertex, takes the
 * plain color-only path. @see TriangleBatch.draw
 */
internal fun TriangleBatch.drawAccumulated(canvas: Canvas, replace: Boolean, isAntiAlias: Boolean) {
    // Given no indices, the native call would draw every three vertices as a triangle.
    if (vertexCount == 0 || indexCount == 0) return
    val shader = shader
    val texture = texture
    val hasTexCoords = (shader != null || texture != null) && texCoordsWritten > 0
    if (hasTexCoords) padTexCoordsTo(vertexCount)
    drawTriangles(
        canvas = canvas,
        positions = positions,
        colors = colors,
        indices = indices,
        vertexCount = vertexCount,
        indexCount = indexCount,
        texCoords = if (hasTexCoords) texCoords else null,
        texture = if (hasTexCoords && shader == null) texture else null,
        replace = replace,
        isAntiAlias = isAntiAlias,
        tileMode = textureTileMode,
        filterQuality = textureFilterQuality,
        shader = if (hasTexCoords) shader else null,
    )
}
