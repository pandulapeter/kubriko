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

import com.pandulapeter.kubriko.shaders.collection.VignetteShader
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Shaders asked for from `onAdded`, on the batch processor's thread, while the UI thread draws the ones before them. */
class ShaderPreparationConcurrencyTest {

    @Test
    fun everyShaderIsDrawnWhileOthersAreAskedForOnAnotherThread() {
        repeat(200) {
            val preparation = ShaderPreparation { }
            val shaders = List(200) { index -> VignetteShader(layerIndex = index) }
            val drawn = HashSet<Int?>()
            val requesting = thread { shaders.forEach { preparation.enqueue(listOf(it)) } }
            while (requesting.isAlive || preparation.current.value != null) {
                val request = preparation.current.value ?: continue
                drawn.add(request.shader.layerIndex)
                preparation.onDrawn(request)
            }
            assertEquals(shaders.size, drawn.size)
            assertFalse(preparation.isPreparing.value)
            preparation.dispose()
        }
    }
}
