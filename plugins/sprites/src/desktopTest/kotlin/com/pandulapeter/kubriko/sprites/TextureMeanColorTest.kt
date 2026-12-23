/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.sprites

import kotlin.test.Test
import kotlin.test.assertEquals

/** Apart from [TextureMipChainTest], since a bitmap's pixels are read by Compose's Skia, which browser tests don't load. */
class TextureMeanColorTest {

    @Test
    fun `the mean color is read from the smallest level`() {
        val chain = TextureMipChain(
            base = FakeImageBitmap(64, 64, argb = 0xFFFFFFFF.toInt()),
            levelCount = 3,
            downscale = { _, width, height -> FakeImageBitmap(width, height, argb = 0xFF102030.toInt()) },
            finish = { it },
        )

        assertEquals(0xFF102030.toInt(), chain.meanArgb)
    }
}
