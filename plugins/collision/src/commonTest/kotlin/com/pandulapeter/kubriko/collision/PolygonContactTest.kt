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
import com.pandulapeter.kubriko.collision.mask.BoxCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.length
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PolygonContactTest {

    private fun offset(x: Float, y: Float) = SceneOffset(x.sceneUnit, y.sceneUnit)

    private fun box(position: SceneOffset, rotation: Float = 0f) = BoxCollisionMask(
        initialPosition = position,
        initialSize = SceneSize(40f.sceneUnit, 20f.sceneUnit),
        initialRotation = rotation.rad,
    )

    /** Rounding leaves boxes far from the center that barely touch without a point that is inside of the other one. */
    @Test
    fun boxesFarFromTheCenterThatBarelyTouchDoSoWhereTheyAre() {
        val random = Random(1)
        repeat(5_000) { round ->
            val center = offset(random.nextFloat() * 60_000f - 30_000f, random.nextFloat() * 60_000f - 30_000f)
            val direction = random.nextFloat() * 6.3f
            val first = box(center, random.nextFloat() * 6.3f)
            val second = box(center, random.nextFloat() * 6.3f)
            fun placeAt(distance: Float) {
                second.position = center + offset(cos(direction) * distance, sin(direction) * distance)
            }

            var near = 0f
            var far = 60f
            repeat(20) {
                val middle = (near + far) / 2
                placeAt(middle)
                if (first.collisionResultWith(second, shouldSkipAxisAlignedBoundingBoxCheck = false) == null) far = middle else near = middle
            }
            placeAt(near)
            // What was compared before has no say in it.
            val contacts = listOf(offset(0f, 0f), offset(700f, -900f)).map { elsewhere ->
                box(elsewhere).collisionResultWith(box(elsewhere + offset(5f, 5f)), shouldSkipAxisAlignedBoundingBoxCheck = false)
                first.collisionResultWith(second, shouldSkipAxisAlignedBoundingBoxCheck = false)?.contact
            }

            assertEquals(contacts[0], contacts[1], "Round $round")
            assertTrue(contacts.all { it != null && (it - center).length().raw < 30f }, "Round $round: boxes at $center touch at $contacts.")
        }
    }
}
