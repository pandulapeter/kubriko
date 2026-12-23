/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.demoNavigation.implementation.actors

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.traits.Overlay
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.types.SceneOffset

/**
 * Draws the way every one of the [walkers] is on.
 */
internal class PathRenderer(private val walkers: List<Walker>) : Overlay {
    private lateinit var viewportManager: ViewportManager
    var isVisible = true

    override fun onAdded(kubriko: Kubriko) {
        viewportManager = kubriko.get()
    }

    override fun DrawScope.drawToViewport() {
        if (!isVisible) return
        val topLeft = viewportManager.topLeft.value
        val scale = size.width / (viewportManager.bottomRight.value.x - topLeft.x).raw
        for (index in walkers.indices) {
            val path = walkers[index].path ?: continue
            for (point in 1 until path.count) {
                drawLine(
                    color = walkers[index].color,
                    start = path.pointAt(point - 1).onScreen(topLeft, scale),
                    end = path.pointAt(point).onScreen(topLeft, scale),
                    strokeWidth = LINE_WIDTH * scale,
                    cap = StrokeCap.Round,
                    alpha = LINE_ALPHA,
                )
            }
        }
    }

    private fun SceneOffset.onScreen(topLeft: SceneOffset, scale: Float) = Offset((x - topLeft.x).raw * scale, (y - topLeft.y).raw * scale)

    private companion object {
        const val LINE_WIDTH = 5f
        const val LINE_ALPHA = 0.5f
    }
}
