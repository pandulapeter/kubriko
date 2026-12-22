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
 * The paints of each texture, by [samplingKey]: building one wraps the texture in a native image and shader, which is
 * far too expensive to repeat on every draw.
 */
private val texturePaints = TextureCache<Array<Paint?>>(TEXTURE_PAINT_GENERATION_IN_MILLISECONDS) { arrayOfNulls(SAMPLING_KEY_COUNT) }

internal actual fun trimTexturePaints() = texturePaints.trim()

internal actual fun clearTexturePaints() = texturePaints.clear()

private fun texturePaintFor(texture: ImageBitmap, replace: Boolean, tileMode: TileMode, filterQuality: FilterQuality): Paint {
    val paints = texturePaints[texture]
    val sampling = samplingKey(tileMode, filterQuality)
    val paint = paints[sampling] ?: createTexturePaint(texture, tileMode, filterQuality).also { paints[sampling] = it }
    return paint.apply { blendMode = if (replace) BlendMode.SRC else BlendMode.SRC_OVER }
}

private fun createTexturePaint(texture: ImageBitmap, tileMode: TileMode, filterQuality: FilterQuality): Paint {
    val image = Image.makeFromBitmap(texture.asSkiaBitmap())
    val skiaTileMode = tileMode.toSkiaTileMode()
    return Paint().apply {
        color = -1
        shader = image.makeShader(skiaTileMode, skiaTileMode, filterQuality.toSamplingMode())
    }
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
