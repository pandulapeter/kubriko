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

import com.pandulapeter.kubriko.implementation.drawTrianglesThroughFastPath
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Color
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.Surface
import org.jetbrains.skia.VertexMode

/**
 * Skia rasterizes these batches itself instead of handing them to a device driver, so the texture coordinates
 * are honoured wherever this build runs and there is nothing to ask.
 * @see TriangleBatchSupport
 */
internal actual suspend fun probeTextureSampling() = true

/**
 * Draws the probe on the CPU with a paint of its own through the call a batch takes (on the web the fast upload path
 * once `WasmTriangleBridge` has loaded, which is what passes the paint into Skia's heap), so it shares no state with
 * drawing on another thread.
 * @see TriangleBatchSupport.isRuntimeShaderSampledPerVertex
 */
internal actual suspend fun probeRuntimeShaderSampling(): Boolean {
    val size = RUNTIME_SHADER_PROBE_SIZE.toFloat()
    val positions = floatArrayOf(0f, 0f, size, 0f, size, size, 0f, size)
    val colors = IntArray(4) { RUNTIME_SHADER_PROBE_COLOR }
    val indices = shortArrayOf(0, 1, 2, 0, 2, 3)
    val texCoords = RUNTIME_SHADER_PROBE_TEXTURE_COORDINATES
    val effect = RuntimeEffect.makeForShader(RUNTIME_SHADER_PROBE_SOURCE)
    val shader = effect.makeShader(null, null, null)
    val paint = Paint().apply {
        color = -1
        this.shader = shader
    }
    val surface = Surface.makeRasterN32Premul(RUNTIME_SHADER_PROBE_SIZE, RUNTIME_SHADER_PROBE_SIZE)
    val bitmap = Bitmap()
    return try {
        val canvas = surface.canvas
        canvas.clear(Color.BLACK)
        if (!drawTrianglesThroughFastPath(canvas, paint, positions, colors, indices, 4, indices.size, texCoords)) {
            canvas.drawVertices(VertexMode.TRIANGLES, positions, colors, texCoords, indices, BlendMode.MODULATE, paint)
        }
        bitmap.allocPixels(ImageInfo.makeN32Premul(RUNTIME_SHADER_PROBE_SIZE, RUNTIME_SHADER_PROBE_SIZE))
        surface.readPixels(bitmap, 0, 0)
        val row = RUNTIME_SHADER_PROBE_SIZE / 2
        val left = bitmap.getColor(RUNTIME_SHADER_PROBE_LEFT_COLUMN, row)
        val right = bitmap.getColor(RUNTIME_SHADER_PROBE_RIGHT_COLUMN, row)
        isRuntimeShaderProbeResultCorrect(Color.getR(left), Color.getG(left), Color.getR(right))
    } finally {
        bitmap.close()
        surface.close()
        paint.close()
        shader.close()
        effect.close()
    }
}
