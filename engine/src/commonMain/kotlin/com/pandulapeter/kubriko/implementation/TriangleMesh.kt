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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.TileMode
import com.pandulapeter.kubriko.helpers.TriangleBatch

/**
 * Rasterizes the first [vertexCount] unique vertices and [indexCount] indices in a single native draw call;
 * every three consecutive indices form one triangle.
 *
 * The position/color arrays may be larger than needed — implementations that cannot pass a count (Skia through
 * Skiko) trim through [TriangleMeshBuffers], while Android draws straight from the given arrays so the
 * per-frame hot path never copies or allocates. [isAntiAlias] toggles the paint's anti-aliasing (edge smoothing
 * beyond what [TriangleBatch.addLine]'s geometric fringes provide). With [replace] the triangles use
 * source-replace compositing instead of the default source-over. [texCoords] and [texture] are either both
 * present — the vertex colors are then modulated by the pattern sampled at each vertex's own coordinate, in
 * texels — or both absent, which is the plain color-only path. [tileMode] and [filterQuality] say how the texture is
 * sampled (see [TriangleBatch.textureTileMode] and [TriangleBatch.textureFilterQuality]). A [shader] takes the
 * texture's place when given (it then needs [texCoords] too, which reach it unchanged as its local coordinates), and
 * the sampling parameters do not apply to it (see [TriangleBatch.shader]).
 */
internal expect fun drawTriangles(
    canvas: Canvas,
    positions: FloatArray,
    colors: IntArray,
    indices: ShortArray,
    vertexCount: Int,
    indexCount: Int,
    texCoords: FloatArray? = null,
    texture: ImageBitmap? = null,
    replace: Boolean = false,
    isAntiAlias: Boolean = false,
    tileMode: TileMode = TileMode.Repeated,
    filterQuality: FilterQuality = FilterQuality.Medium,
    shader: Shader? = null,
)

/** Lets go of the paints kept for textures that are no longer drawn. Called on every frame. */
internal expect fun trimTexturePaints()

/** Lets go of every paint kept for a texture. */
internal expect fun clearTexturePaints()

/** How long a texture's paints outlive their last use, in generations of the [TextureCache] that keeps them. */
internal const val TEXTURE_PAINT_GENERATION_IN_MILLISECONDS = 100L

/** How many values [samplingKey] can take. */
internal const val SAMPLING_KEY_COUNT = 16

/** One integer from 0 until [SAMPLING_KEY_COUNT] per combination of [tileMode] and [filterQuality]. */
internal fun samplingKey(tileMode: TileMode, filterQuality: FilterQuality): Int {
    val tileModeIndex = when (tileMode) {
        TileMode.Clamp -> 0
        TileMode.Mirror -> 1
        TileMode.Decal -> 2
        else -> 3
    }
    val filterQualityIndex = when (filterQuality) {
        FilterQuality.None -> 0
        FilterQuality.Low -> 1
        FilterQuality.Medium -> 2
        else -> 3
    }
    return tileModeIndex * 4 + filterQualityIndex
}
