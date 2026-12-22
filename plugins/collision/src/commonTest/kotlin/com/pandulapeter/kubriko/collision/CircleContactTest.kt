/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.collision

import com.pandulapeter.kubriko.collision.extensions.collisionResultWith
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class CircleContactTest {

    private fun contactOf(first: CircleCollisionMask, second: CircleCollisionMask) =
        assertNotNull(first.collisionResultWith(second, shouldSkipAxisAlignedBoundingBoxCheck = false)).contact

    @Test
    fun twoCirclesTouchWhereTheyOverlap() {
        val left = CircleCollisionMask(initialRadius = 10f.sceneUnit)
        val right = CircleCollisionMask(initialPosition = SceneOffset(15f.sceneUnit, 0f.sceneUnit), initialRadius = 10f.sceneUnit)

        assertEquals(SceneOffset(10f.sceneUnit, 0f.sceneUnit), contactOf(left, right))
        assertEquals(SceneOffset(5f.sceneUnit, 0f.sceneUnit), contactOf(right, left))
    }
}
