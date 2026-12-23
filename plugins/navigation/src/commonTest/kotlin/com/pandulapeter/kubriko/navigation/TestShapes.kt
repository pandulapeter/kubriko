/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation

import com.pandulapeter.kubriko.collision.SpatialHashGrid
import com.pandulapeter.kubriko.collision.mask.BoxCollisionMask
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.navigation.implementation.distanceBetween
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize

internal fun at(x: Float, y: Float) = SceneOffset(x.sceneUnit, y.sceneUnit)

/**
 * A box from its edges.
 */
internal fun box(left: Float, top: Float, right: Float, bottom: Float) = BoxCollisionMask(
    initialPosition = at((left + right) / 2, (top + bottom) / 2),
    initialSize = SceneSize((right - left).sceneUnit, (bottom - top).sceneUnit),
)

internal fun circle(x: Float, y: Float, radius: Float) = CircleCollisionMask(at(x, y), radius.sceneUnit)

internal fun gridOf(vararg masks: CollisionMask) = SpatialHashGrid().also { grid ->
    masks.forEach(grid::add)
    grid.rebuild()
}

internal val NavigationPath.points get() = List(count, ::pointAt)

internal val NavigationPath.length get() = points.zipWithNext { a, b -> distance(a, b) }.sum()

internal fun distance(a: SceneOffset, b: SceneOffset) = distanceBetween(a.x.raw, a.y.raw, b.x.raw, b.y.raw)
