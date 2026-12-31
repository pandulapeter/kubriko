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

package com.pandulapeter.kubriko.sprites.implementation

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import com.pandulapeter.kubriko.helpers.extensions.imageBitmapFromArgb
import com.pandulapeter.kubriko.sprites.SpriteResource
import com.pandulapeter.kubriko.sprites.TextureMipChain
import com.pandulapeter.kubriko.sprites.TextureMipChainCache
import kotlinx.coroutines.await
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.skiko.InternalSkikoApi
import org.jetbrains.skiko.wasm.awaitSkiko
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Holds the bitmaps the web makes, whose pixels take a path of their own into Skia's memory, against the ones they were made from. */
@OptIn(ExperimentalWasmJsInterop::class, InternalComposeUiApi::class, InternalResourceApi::class, InternalSkikoApi::class)
class WebAtlasPixelsTest {

    @Test
    fun atlasPagesHoldTheirSpritesExactly() = runTest {
        startSkia()
        repeat(40) { seed ->
            val random = Random(seed)
            val padding = random.nextInt(0, 4)
            val sprites = List(random.nextInt(1, 12)) { OpaqueSprite(random) }
            val resources = sprites.indices.map { SpriteResource(DrawableResource("sprite$it", emptySet())) }

            val atlas = packAtlas(
                resources = resources,
                bitmaps = sprites.map { it.bitmap },
                maximumPageSize = 128,
                padding = padding,
                pageBuilder = CanvasAtlasPageBuilder,
                mipChains = TextureMipChainCache(),
            )

            val pages = atlas.pages.associateWith { it.pixels() }
            sprites.forEachIndexed { index, sprite ->
                val region = atlas.regions.getValue(resources[index])
                val page = pages.getValue(region.page)
                for (y in -padding until sprite.height + padding) {
                    for (x in -padding until sprite.width + padding) {
                        val actual = page[(region.offset.y + y) * region.page.width + region.offset.x + x]
                        assertEquals(sprite.pixelNearest(x, y), actual, "Seed $seed, sprite $index at $x, $y")
                    }
                }
            }
        }
    }

    @Test
    fun aMipLevelAveragesTheOneBeforeIt() = runTest {
        startSkia()
        val sprite = OpaqueSprite(Random(5), width = 32, height = 32)

        val level = TextureMipChain(sprite.bitmap).level(1)

        assertEquals(16 to 16, level.width to level.height)
        val halved = level.pixels()
        for (y in 0 until level.height) {
            for (x in 0 until level.width) {
                for (shift in 0..24 step 8) {
                    fun channel(dx: Int, dy: Int) = (sprite.pixelNearest(x * 2 + dx, y * 2 + dy) ushr shift) and 0xFF
                    val average = (channel(0, 0) + channel(1, 0) + channel(0, 1) + channel(1, 1)) / 4f
                    val actual = (halved[y * level.width + x] ushr shift) and 0xFF
                    assertTrue(abs(average - actual) <= 2f, "$actual instead of $average at $x, $y, bit $shift")
                }
            }
        }
    }

    private class OpaqueSprite(random: Random, val width: Int = random.nextInt(1, 30), val height: Int = random.nextInt(1, 30)) {
        private val pixels = IntArray(width * height) { random.nextInt() or (0xFF shl 24) }
        val bitmap = imageBitmapFromArgb(pixels, width, height)

        fun pixelNearest(x: Int, y: Int) = pixels[y.coerceIn(0, height - 1) * width + x.coerceIn(0, width - 1)]
    }

    private suspend fun startSkia() {
        awaitSkiko.await<JsAny?>()
        registerSkikoComposeImplementation()
        // Pixels take the fast path only once the event loop had a turn after the first bitmap was made.
        OpaqueSprite(Random(0))
        awaitSkiko.await<JsAny?>()
    }

    private fun ImageBitmap.pixels() = IntArray(width * height).also { readPixels(it) }
}
