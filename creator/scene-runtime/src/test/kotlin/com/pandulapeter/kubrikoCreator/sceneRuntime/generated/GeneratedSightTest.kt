/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Runs what every generated game tells whether an Actor can see another through, as `codegen/GeneratedSight.kt` among
 * core's resources has it.
 */
class GeneratedSightTest {
    private class Thing(x: Float, y: Float, width: Float = 10f, height: Float = 10f) : Positionable {
        override val body = BoxBody(
            initialPosition = SceneOffset(x.sceneUnit, y.sceneUnit),
            initialSize = SceneSize(width.sceneUnit, height.sceneUnit),
            initialPivot = SceneOffset((width / 2f).sceneUnit, (height / 2f).sceneUnit),
        )
        var isRemoved = false
    }

    private val guard = Thing(0f, 0f)

    private fun sees(
        actors: List<Thing>,
        distance: Float = 300f,
        angle: Float = 360f,
        facing: Float = 0f,
        blockers: List<Thing> = emptyList(),
    ) = GeneratedSight.canSee(guard, actors, distance, angle, facing, { it.isRemoved }) { target ->
        GeneratedSight.isBlocked(guard, target, blockers) { it.isRemoved }
    }

    @Test
    fun anActorIsSeenWithinTheDistanceButNotItselfNorARemovedOne() {
        assertTrue(sees(listOf(Thing(100f, 0f))))
        assertTrue(sees(listOf(Thing(300f, 0f))), "At the distance itself.")
        assertFalse(sees(listOf(Thing(301f, 0f))))
        assertFalse(sees(listOf(guard)))
        assertFalse(sees(listOf(Thing(100f, 0f).apply { isRemoved = true })))
        assertTrue(sees(listOf(Thing(500f, 0f), Thing(0f, 50f))), "Any of them.")
        assertFalse(sees(listOf(Thing(10f, 0f)), distance = -1f))
        assertFalse(sees(listOf(Thing(10f, 0f)), distance = Float.NaN))
    }

    @Test
    fun anAngleLooksHalfOfItToEachSideOfTheFacingDirectionClockwiseFromTheRight() {
        val below = listOf(Thing(0f, 100f))
        assertTrue(sees(below, angle = 90f, facing = 90f), "90 degrees is down.")
        assertFalse(sees(below, angle = 90f, facing = 0f))
        assertTrue(sees(below, angle = 180f, facing = 0f), "At the edge of the angle.")
        assertFalse(sees(below, angle = 179f, facing = 0f))
        assertFalse(sees(below, angle = 0f, facing = 90f), "No angle sees nothing.")
        assertTrue(sees(listOf(Thing(-100f, 0f)), angle = 90f, facing = 180f))
        assertTrue(sees(listOf(Thing(100f, -100f)), angle = 90f, facing = 270f + 45f), "Up and right, facing past a full turn.")
        assertTrue(sees(listOf(Thing(100f, 0f)), angle = 30f, facing = 350f), "Across 0 degrees.")
        assertTrue(sees(listOf(Thing(100f, 0f)), angle = 30f, facing = -10f), "A negative facing.")
        assertTrue(sees(listOf(Thing(0f, 0f)), angle = 10f, facing = 180f), "Right here is always in view.")
    }

    @Test
    fun aBoxInTheWayBlocksSightButNotOneBesideIt() {
        val goblin = listOf(Thing(200f, 0f))
        assertFalse(sees(goblin, blockers = listOf(Thing(100f, 0f, height = 40f))))
        assertTrue(sees(goblin, blockers = listOf(Thing(100f, 50f, height = 40f))), "Above the line.")
        assertTrue(sees(goblin, blockers = listOf(Thing(300f, 0f, height = 40f))), "Behind the goblin.")
        assertTrue(sees(goblin, blockers = listOf(Thing(-100f, 0f, height = 40f))), "Behind the guard.")
        assertTrue(sees(goblin, blockers = listOf(Thing(100f, 0f).apply { isRemoved = true })))
        assertTrue(sees(goblin, blockers = goblin + guard), "The two themselves never block.")
        assertFalse(sees(listOf(Thing(200f, 200f)), blockers = listOf(Thing(100f, 100f))), "On a slanted line.")
        assertTrue(sees(listOf(Thing(200f, 200f)), blockers = listOf(Thing(100f, 0f))), "Beside a slanted line.")
        assertFalse(sees(listOf(Thing(0f, 200f)), blockers = listOf(Thing(0f, 100f))), "On an upright line.")
        assertTrue(sees(listOf(Thing(0f, 200f)), blockers = listOf(Thing(30f, 100f))), "Beside an upright line.")
    }

    @Test
    fun aBoxOnlyTouchingTheLineOrHoldingEitherEndOfItBlocksNothing() {
        val goblin = listOf(Thing(200f, 0f))
        assertTrue(sees(goblin, blockers = listOf(Thing(200f, 0f, width = 40f, height = 40f))), "The goblin inside a bush.")
        assertTrue(sees(goblin, blockers = listOf(Thing(195f, 0f))), "A box whose edge is where the goblin stands.")
        assertFalse(sees(goblin, blockers = listOf(Thing(185f, 0f))), "A wall just before it.")
        assertTrue(sees(goblin, blockers = listOf(Thing(0f, 0f, width = 40f, height = 40f))), "The guard inside a box.")
        assertTrue(sees(goblin, blockers = listOf(Thing(5f, 0f))), "A box whose edge is where the guard stands.")
        assertTrue(sees(goblin, blockers = listOf(Thing(100f, 10f))), "A box whose edge only grazes the line.")
        assertFalse(sees(goblin, blockers = listOf(Thing(100f, 4f))), "One reaching over it.")
    }

    @Test
    fun lookingAllocatesNothing() {
        val goblins = listOf(Thing(200f, 0f), Thing(0f, 250f))
        val walls = listOf(Thing(100f, 0f, height = 40f), Thing(50f, 50f))
        assertTrue(measureAllocatedBytesPerRun { sees(goblins, angle = 120f, facing = 45f, blockers = walls) } < 1.0, "Looking allocates.")
    }
}
