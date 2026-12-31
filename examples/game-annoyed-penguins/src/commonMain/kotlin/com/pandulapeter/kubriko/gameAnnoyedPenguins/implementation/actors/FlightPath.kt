/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameAnnoyedPenguins.implementation.actors

import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit

/** Whether something moving straight from [start] to [end] comes closer to [point] than [reach]. */
internal fun isWithinReachOfPath(point: SceneOffset, start: SceneOffset, end: SceneOffset, reach: SceneUnit): Boolean {
    val pathX = end.x.raw - start.x.raw
    val pathY = end.y.raw - start.y.raw
    val pointX = point.x.raw - start.x.raw
    val pointY = point.y.raw - start.y.raw
    val squaredLength = pathX * pathX + pathY * pathY
    val nearest = if (squaredLength == 0f) 0f else ((pointX * pathX + pointY * pathY) / squaredLength).coerceIn(0f, 1f)
    val distanceX = pointX - nearest * pathX
    val distanceY = pointY - nearest * pathY
    return distanceX * distanceX + distanceY * distanceY < reach.raw * reach.raw
}
