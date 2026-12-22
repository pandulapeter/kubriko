/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.actor.looks

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.implementation.FakeImageBitmap
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextureMeanColorsTest {

    @Test
    fun `each of many textures is read back once`() {
        val textures = List(100) { index -> FakeImageBitmap(height = 1, argb = OPAQUE_BLACK + index) }

        repeat(3) {
            textures.forEachIndexed { index, texture ->
                assertEquals(OPAQUE_BLACK + index, TextureMeanColors.argbOf(texture, left = 0, top = 0, width = 8, height = 1))
            }
        }

        assertEquals(setOf(1), textures.map { it.readCount }.toSet())
    }

    @Test
    fun `the colors are let go of once the last viewport is gone`() {
        val texture = FakeImageBitmap(height = 1)
        val kubriko = Kubriko.newInstance()
        val scene = ImageComposeScene(width = 100, height = 100) { KubrikoViewport(modifier = Modifier.fillMaxSize(), kubriko = kubriko) }
        awaitCondition {
            scene.render().close()
            kubriko.get<ViewportManager>().size.value.width > 0f
        }
        TextureMeanColors.argbOf(texture, left = 0, top = 0, width = 8, height = 1)

        scene.close()
        kubriko.dispose()

        TextureMeanColors.argbOf(texture, left = 0, top = 0, width = 8, height = 1)
        assertEquals(2, texture.readCount)
    }

    @Test
    fun `each of many regions of a texture is read back once`() {
        val texture = FakeImageBitmap(width = 100, height = 1)

        repeat(3) {
            for (left in 0 until 100) TextureMeanColors.argbOf(texture, left = left, top = 0, width = 1, height = 1)
        }

        assertEquals(100, texture.readCount)
    }

    @Test
    fun `regions that differ in a single coordinate are told apart`() {
        val colors = RegionColors()
        val regions = (0 until 4_000).map { listOf(it % 10, it / 10 % 10, it / 100 % 10, it / 1_000) }

        regions.forEachIndexed { index, (left, top, width, height) -> colors.add(left, top, width, height, index) }

        regions.forEachIndexed { index, (left, top, width, height) ->
            assertEquals(index, colors.argbAt(colors.indexOf(left, top, width, height)))
        }
        assertEquals(-1, colors.indexOf(10, 0, 0, 0))
    }

    @Test
    fun `a region sliding over its texture does not grow the table without bounds`() {
        val colors = RegionColors()

        repeat(100_000) { colors.add(it, 0, 8, 8, it) }

        assertEquals(99_999, colors.argbAt(colors.indexOf(99_999, 0, 8, 8)))
        assertTrue(colors.size <= 4_096)
    }

    private companion object {
        const val OPAQUE_BLACK = 0xFF000000.toInt()
    }
}
