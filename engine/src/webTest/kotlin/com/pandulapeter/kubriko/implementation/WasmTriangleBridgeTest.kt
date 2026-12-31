/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(org.jetbrains.skiko.InternalSkikoApi::class, kotlin.wasm.unsafe.UnsafeWasmMemoryApi::class, kotlin.js.ExperimentalWasmJsInterop::class)

package com.pandulapeter.kubriko.implementation

import kotlinx.coroutines.await
import kotlinx.coroutines.test.runTest
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.VertexMode
import org.jetbrains.skiko.InternalSkikoApi
import org.jetbrains.skiko.wasm.awaitSkiko
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue

/** Draws random meshes through the bridge and through Skiko's own `drawVertices`, which have to paint the very same pixels. */
@OptIn(ExperimentalWasmJsInterop::class, InternalSkikoApi::class)
class WasmTriangleBridgeTest {

    @Test
    fun theBridgeIsTakenAndPaintsWhatSkikoDoes() = runTest {
        awaitSkiko.await<JsAny?>()
        // The bridge asks for Skiko's module when it is first used, and has it only after the event loop had a turn.
        pixelsOf { drawThroughBridge(it, RandomMesh(Random(0))) }
        awaitSkiko.await<JsAny?>()
        var paintedMeshCount = 0
        repeat(MESH_COUNT) { seed ->
            val mesh = RandomMesh(Random(seed))

            val bridged = pixelsOf { assertTrue(drawThroughBridge(it, mesh), "The bridge turned mesh $seed down.") }
            val expected = pixelsOf { canvas ->
                canvas.drawVertices(VertexMode.TRIANGLES, mesh.positions, mesh.colors, mesh.texCoords, mesh.indices, BlendMode.MODULATE, mesh.paint)
            }

            assertContentEquals(expected, bridged, "Mesh $seed is painted differently.")
            if (expected.any { it != 0.toByte() }) paintedMeshCount++
        }
        assertTrue(paintedMeshCount > MESH_COUNT * 9 / 10, "Only $paintedMeshCount of the $MESH_COUNT meshes painted anything.")
    }

    private fun drawThroughBridge(canvas: Canvas, mesh: RandomMesh) = WasmTriangleBridge.draw(
        canvas = canvas,
        paint = mesh.paint,
        positions = mesh.positions,
        colors = mesh.colors,
        indices = mesh.indices,
        vertexCount = mesh.colors.size,
        indexCount = mesh.indices.size,
        texCoords = mesh.texCoords,
    )

    /** One in ten is large, and outgrows the memory the ones before it were staged in. */
    private class RandomMesh(random: Random) {
        private val isLarge = random.nextInt(10) == 0
        private val vertexCount = random.nextInt(3, if (isLarge) 9_000 else 60)
        val positions = FloatArray(vertexCount * 2) { random.nextFloat() * (SIZE + 26) - 13 }
        val colors = IntArray(vertexCount) { random.nextInt() }
        val indices = ShortArray(random.nextInt(1, if (isLarge) 3_000 else 40) * 3) { random.nextInt(vertexCount).toShort() }
        val texCoords = if (random.nextBoolean()) FloatArray(vertexCount * 2) { random.nextFloat() * 40 - 10 } else null
        val paint = Paint().apply {
            color = -1
            isAntiAlias = random.nextBoolean()
            if (random.nextInt(3) == 0) blendMode = BlendMode.SRC
            if (texCoords != null) shader = randomTexture(random)
        }
    }

    private fun pixelsOf(draw: (Canvas) -> Any): ByteArray {
        val bitmap = Bitmap().apply {
            allocPixels(INFO)
            erase(0)
        }
        draw(Canvas(bitmap))
        return checkNotNull(bitmap.readPixels(INFO, SIZE * 4, 0, 0))
    }

    private companion object {
        const val MESH_COUNT = 200
        const val SIZE = 64
        const val TEXTURE_SIZE = 8
        val INFO = ImageInfo.makeN32Premul(SIZE, SIZE)

        fun randomTexture(random: Random) = Image.makeRaster(
            imageInfo = ImageInfo.makeN32(TEXTURE_SIZE, TEXTURE_SIZE, ColorAlphaType.OPAQUE),
            bytes = random.nextBytes(TEXTURE_SIZE * TEXTURE_SIZE * 4),
            rowBytes = TEXTURE_SIZE * 4,
        ).makeShader(FilterTileMode.REPEAT, FilterTileMode.REPEAT, SamplingMode.LINEAR)
    }
}
