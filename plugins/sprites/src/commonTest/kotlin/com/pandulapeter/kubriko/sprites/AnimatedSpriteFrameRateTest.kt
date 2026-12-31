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

import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

class AnimatedSpriteFrameRateTest {

    @Test
    fun anAnimationPlaysAtItsOwnSpeedAtAnyFrameRate() = repeat(2_000) { seed ->
        val random = Random(seed)
        val frameCount = random.nextInt(1, 60)
        val framesPerSecond = random.nextInt(1, 61).toFloat()
        val longestFrame = listOf(5, 17, 210, 2_000).random(random)
        val isLooping = random.nextBoolean()
        val isForward = random.nextBoolean()
        val sprite = AnimatedSprite(
            getImageBitmap = { null },
            frameSize = IntSize(1, 1),
            frameCount = frameCount,
            framesPerRow = 4,
            framesPerSecond = framesPerSecond,
        )
        var position = if (isForward) 0.0 else frameCount - 1.0
        sprite.frameIndex = position.toInt()
        repeat(400) { frame ->
            val delta = random.nextInt(longestFrame + 1)
            if (isForward) sprite.stepForward(delta, shouldLoop = isLooping) else sprite.stepBackwards(delta, shouldLoop = isLooping)
            position += (if (isForward) 1 else -1) * framesPerSecond.toDouble() * delta / 1_000
            position = if (isLooping) position.mod(frameCount.toDouble()) else position.coerceIn(0.0, frameCount - 1.0)
            val difference = abs(sprite.frameIndex - floor(position).toInt())
            val name = "Seed $seed, frame $frame: ${sprite.frameIndex} of $frameCount, and not $position"
            assertTrue(sprite.frameIndex in 0 until frameCount, name)
            assertTrue(difference <= 1 || (isLooping && difference == frameCount - 1), name)
        }
    }
}
