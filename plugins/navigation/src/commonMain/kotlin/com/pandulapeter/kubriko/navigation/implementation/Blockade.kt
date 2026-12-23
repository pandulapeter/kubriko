/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation.implementation

import com.pandulapeter.kubriko.navigation.NavigationPath
import kotlin.math.max
import kotlin.math.min

/**
 * The bounds of everything that came to stand on an actor's way since it was found, which it stops before until it has another.
 */
internal class Blockade {
    private var minX = 0f
    private var minY = 0f
    private var maxX = 0f
    private var maxY = 0f
    private var isUp = false

    fun add(minX: Float, minY: Float, maxX: Float, maxY: Float) {
        this.minX = if (isUp) min(this.minX, minX) else minX
        this.minY = if (isUp) min(this.minY, minY) else minY
        this.maxX = if (isUp) max(this.maxX, maxX) else maxX
        this.maxY = if (isUp) max(this.maxY, maxY) else maxY
        isUp = true
    }

    fun clear() {
        isUp = false
    }

    /**
     * Whether an actor at ([x], [y]) that goes to the place [next] of [path], and on from there, comes nearer than [distance] to it
     * within a [step].
     */
    fun isAhead(x: Float, y: Float, path: NavigationPath, next: Int, step: Float, distance: Float): Boolean {
        if (!isUp) return false
        var fromX = x
        var fromY = y
        var left = step
        for (index in next until path.count) {
            val toX = path.xs[index]
            val toY = path.ys[index]
            val length = distanceBetween(fromX, fromY, toX, toY)
            val share = if (length > left) left / length else 1f
            if (isSegmentNearBounds(fromX, fromY, fromX + (toX - fromX) * share, fromY + (toY - fromY) * share, minX, minY, maxX, maxY, distance)) return true
            left -= length
            if (left <= 0f) return false
            fromX = toX
            fromY = toY
        }
        return false
    }
}
