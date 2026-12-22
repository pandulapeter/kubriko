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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextureCacheTest {
    private var now = 0L
    private var createdCount = 0
    private val cache = TextureCache(generationInMilliseconds = 100, clock = { now }) { createdCount++ }

    private fun drawFrame(textures: List<ImageBitmap>, frameTimeInMilliseconds: Long = 16) {
        textures.forEach { texture ->
            now += frameTimeInMilliseconds / textures.size
            cache[texture]
        }
        cache.trim()
    }

    @Test
    fun `any number of textures drawn on every frame are created once`() {
        val textures = List(300) { FakeImageBitmap() }

        repeat(200) {
            now += 16
            drawFrame(textures)
        }

        assertEquals(textures.size, createdCount)
    }

    @Test
    fun `textures drawn on every frame are created once even when a frame takes longer than a generation`() {
        val textures = List(5) { FakeImageBitmap() }

        repeat(50) { drawFrame(textures, frameTimeInMilliseconds = 250) }

        assertEquals(textures.size, createdCount)
    }

    @Test
    fun `textures that are no longer drawn are let go of while others are`() {
        val current = FakeImageBitmap()
        drawFrame(List(20) { FakeImageBitmap() } + current)

        repeat(100) {
            now += 16
            drawFrame(listOf(current))
        }

        assertEquals(1, cache.size)
    }

    @Test
    fun `textures that are no longer drawn are let go of while nothing is`() {
        drawFrame(List(20) { FakeImageBitmap() })

        repeat(100) {
            now += 16
            cache.trim()
        }

        assertEquals(0, cache.size)
    }

    @Test
    fun `a new texture on every frame does not pile up`() {
        repeat(1_000) {
            now += 16
            drawFrame(listOf(FakeImageBitmap()))
        }

        assertTrue(cache.size < 40, "${cache.size} textures kept")
    }
}
