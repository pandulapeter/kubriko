/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameSpaceSquadron.implementation.actors.base

import com.pandulapeter.kubriko.collision.extensions.segmentCast
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.collision.mask.ComplexCollisionMask
import com.pandulapeter.kubriko.types.SceneOffset

/**
 * The index of the first of these masks something hits on its way from [start] to [end], or -1. That is one it is already in at the
 * [start] if there is any, as the target may have moved over it since the last frame.
 */
internal fun List<CollisionMask>.indexOfFirstHit(start: SceneOffset, end: SceneOffset): Int {
    for (index in indices) {
        val mask = this[index]
        if (mask is ComplexCollisionMask && mask.isSceneOffsetInside(start)) return index
    }
    val hit = segmentCast(start = start, end = end) ?: return -1
    for (index in indices) {
        if (this[index] === hit.mask) return index
    }
    return -1
}
