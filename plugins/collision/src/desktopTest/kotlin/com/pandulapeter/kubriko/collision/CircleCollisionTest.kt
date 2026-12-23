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
import kotlin.test.assertNull

class CircleCollisionTest {

    @Test
    fun twoCirclesOverlapByWhatTheirDistanceIsLessThanTheirRadii() {
        listOf(true, false).forEach { shouldSkip ->
            val result = assertNotNull(circle(0f).collisionResultWith(circle(15f), shouldSkip))
            assertEquals(5f, result.penetration.raw)
            assertEquals(SceneOffset(1f.sceneUnit, 0f.sceneUnit), result.contactNormal)
            assertEquals(SceneOffset(10f.sceneUnit, 0f.sceneUnit), result.contact)
            assertNull(circle(0f).collisionResultWith(circle(20f), shouldSkip), "They only touch.")
        }
    }

    @Test
    fun aCircleThatIsNowhereOverlapsNone() {
        listOf(true, false).forEach { shouldSkip ->
            assertNull(circle(0f).collisionResultWith(circle(Float.NaN), shouldSkip))
            assertNull(circle(Float.POSITIVE_INFINITY).collisionResultWith(circle(Float.POSITIVE_INFINITY), shouldSkip))
        }
    }

    private fun circle(x: Float) = CircleCollisionMask(SceneOffset(x.sceneUnit, 0f.sceneUnit), 10f.sceneUnit)
}
