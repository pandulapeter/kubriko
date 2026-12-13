/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameWallbreaker.implementation.actors

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.pointerInput.PointerInputAware
import com.pandulapeter.kubriko.pointerInput.PointerInputManager
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Without a window the cursor can't be moved back to the centre, so every move counts, as on the web.
 */
class PaddlePointerTest {

    @Test
    fun aPointerMovingWithoutAButtonMovesThePaddleByEveryStep() = movesThePaddleByEveryStep(isPressed = false)

    @Test
    fun aPointerMovingWithAButtonHeldMovesThePaddleByEveryStep() = movesThePaddleByEveryStep(isPressed = true)

    private fun movesThePaddleByEveryStep(isPressed: Boolean) {
        val pointerInputManager = PointerInputManager.newInstance(isActiveAboveViewport = true)
        val viewportManager = ViewportManager.newInstance(
            aspectRatioMode = ViewportManager.AspectRatioMode.Fixed(ratio = 1f, width = 1200.sceneUnit),
        )
        newManualKubriko(viewportManager, pointerInputManager).use { manualKubriko ->
            viewportManager.setHeadlessSize(Size(1200f, 1200f))
            val paddle = Paddle()
            val listener = MoveListener()
            manualKubriko.actorManager.add(paddle, listener)
            var probeDistance = 0f
            manualKubriko.tickUntil {
                pointerInputManager.movePointer(MOUSE, CENTER - Offset(++probeDistance, 0f))
                listener.hasHeardAMove
            }
            pointerInputManager.movePointer(MOUSE, CENTER)
            if (isPressed) pointerInputManager.pressPointer(MOUSE, CENTER)
            val start = paddle.body.position.x.raw
            val distances = List(10) { index ->
                pointerInputManager.movePointer(MOUSE, CENTER + Offset(STEP * (index + 1), 0f))
                manualKubriko.tick()
                paddle.body.position.x.raw - start
            }

            assertEquals(List(10) { STEP * (it + 1) * Paddle.POINTER_SPEED_MULTIPLIER }, distances)
        }
    }

    /**
     * Added with the paddle: once it hears a move, the manager reports them to the paddle too.
     */
    private class MoveListener : PointerInputAware {
        var hasHeardAMove = false

        override fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) {
            hasHeardAMove = true
        }
    }

    private companion object {
        val MOUSE = PointerId(0L)
        val CENTER = Offset(600f, 600f)
        const val STEP = 10f
    }
}
