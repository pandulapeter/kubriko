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
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.graphics.skiaShader
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.VertexMode

/** MODULATE multiplies the vertex colors with the opaque white paint, i.e. uses them as-is. */
private val trianglePaint = Paint().apply { color = -1 }

/** The source-replace variant; the vertex colors still pass through unchanged. */
private val replaceTrianglePaint = Paint().apply { color = -1; blendMode = BlendMode.SRC }

/**
 * A handful of slots keyed by texture identity and sampling, so textured batches drawn in a stable A, B order don't
 * evict each other and rebuild the image wrapper and shader on every draw. The fixed size keeps native resources
 * bounded.
 */
private const val TEXTURE_PAINT_CACHE_SIZE = 4
private val texturePaintSources = arrayOfNulls<ImageBitmap>(TEXTURE_PAINT_CACHE_SIZE)
private val texturePaintSamplings = IntArray(TEXTURE_PAINT_CACHE_SIZE)
private val texturePaints = arrayOfNulls<Paint>(TEXTURE_PAINT_CACHE_SIZE)
private var nextTexturePaintSlot = 0

private fun texturePaintFor(texture: ImageBitmap, replace: Boolean, tileMode: TileMode, filterQuality: FilterQuality): Paint {
    val sampling = samplingKey(tileMode, filterQuality)
    for (i in texturePaintSources.indices) {
        if (texturePaintSources[i] === texture && texturePaintSamplings[i] == sampling) {
            return texturePaints[i]!!.apply { blendMode = if (replace) BlendMode.SRC else BlendMode.SRC_OVER }
        }
    }
    val image = Image.makeFromBitmap(texture.asSkiaBitmap())
    val skiaTileMode = tileMode.toSkiaTileMode()
    val paint = Paint().apply {
        color = -1
        shader = image.makeShader(skiaTileMode, skiaTileMode, filterQuality.toSamplingMode())
    }
    texturePaintSources[nextTexturePaintSlot] = texture
    texturePaintSamplings[nextTexturePaintSlot] = sampling
    texturePaints[nextTexturePaintSlot] = paint
    nextTexturePaintSlot = (nextTexturePaintSlot + 1) % TEXTURE_PAINT_CACHE_SIZE
    return paint.apply { blendMode = if (replace) BlendMode.SRC else BlendMode.SRC_OVER }
}

/**
 * One paint for every caller-supplied shader, repointed only when the shader changes. A shader needs no native
 * object of the engine's own built around it, unlike a texture, so there is nothing a keyed cache could keep. The
 * first batch drawn without a shader lets go of it again ([releaseShaderPaint]), so a shader a game has stopped using
 * (and whatever images it holds) does not stay reachable through here; that costs a native setter call per switch
 * between the two kinds of batch, and no allocation. [shaderPaintSource] tracks the Compose wrapper, which is what
 * the caller keeps, because reading the paint's shader back wraps it in a new object.
 */
private val shaderPaint = Paint().apply { color = -1 }
private var shaderPaintSource: Shader? = null

private fun shaderPaintFor(shader: Shader, replace: Boolean): Paint {
    if (shaderPaintSource !== shader) {
        shaderPaint.shader = shader.skiaShader
        shaderPaintSource = shader
    }
    return shaderPaint.apply { blendMode = if (replace) BlendMode.SRC else BlendMode.SRC_OVER }
}

private fun releaseShaderPaint() {
    if (shaderPaintSource != null) {
        shaderPaint.shader = null
        shaderPaintSource = null
    }
}

private fun TileMode.toSkiaTileMode() = when (this) {
    TileMode.Clamp -> FilterTileMode.CLAMP
    TileMode.Mirror -> FilterTileMode.MIRROR
    TileMode.Decal -> FilterTileMode.DECAL
    else -> FilterTileMode.REPEAT
}

/**
 * Mipmapped sampling, from [FilterQuality.Medium] up, is what lets a texture average itself away as the camera pulls
 * back instead of aliasing into a shimmer.
 */
private fun FilterQuality.toSamplingMode() = when (this) {
    FilterQuality.None -> FilterMipmap(FilterMode.NEAREST, MipmapMode.NONE)
    FilterQuality.Low -> FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE)
    else -> FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)
}

/**
 * Draws the mesh without going through Skiko's public API, returning false when the platform has no such path (or it
 * is not available yet), in which case the caller draws through public Skiko. Only the web has one
 * (`WasmTriangleBridge`).
 */
internal expect fun drawTrianglesThroughFastPath(
    canvas: org.jetbrains.skia.Canvas,
    paint: Paint,
    positions: FloatArray,
    colors: IntArray,
    indices: ShortArray,
    vertexCount: Int,
    indexCount: Int,
    texCoords: FloatArray?,
): Boolean

internal actual fun drawTriangles(
    canvas: Canvas,
    positions: FloatArray,
    colors: IntArray,
    indices: ShortArray,
    vertexCount: Int,
    indexCount: Int,
    texCoords: FloatArray?,
    texture: ImageBitmap?,
    replace: Boolean,
    isAntiAlias: Boolean,
    tileMode: TileMode,
    filterQuality: FilterQuality,
    shader: Shader?,
) {
    if (shader == null) releaseShaderPaint()
    val paint = when {
        shader != null -> shaderPaintFor(shader, replace)
        texture != null -> texturePaintFor(texture, replace, tileMode, filterQuality)
        replace -> replaceTrianglePaint
        else -> trianglePaint
    }
    paint.isAntiAlias = isAntiAlias
    if (drawTrianglesThroughFastPath(canvas.skiaCanvas, paint, positions, colors, indices, vertexCount, indexCount, texCoords)) return

    // Otherwise the public Skiko path: on the targets without a fast path, and on the web while its module loads or
    // the expected exports/signature are unavailable.
    TriangleMeshBuffers.prepare(positions, colors, indices, vertexCount, indexCount, texCoords)
    canvas.skiaCanvas.drawVertices(
        VertexMode.TRIANGLES,
        TriangleMeshBuffers.positions,
        TriangleMeshBuffers.colors,
        TriangleMeshBuffers.texCoords,
        TriangleMeshBuffers.indices,
        BlendMode.MODULATE,
        paint,
    )
}
