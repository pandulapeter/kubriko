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

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.countRetained
import java.lang.ref.WeakReference
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** What walkers and walls leave behind once they are gone. */
class LongNavigationSessionTest {

    private fun Scene.playLevel(random: Random): List<WeakReference<Any>> {
        val walls = List(15) {
            val x = random.nextInt(100, 1_500).toFloat()
            val y = random.nextInt(-600, 600).toFloat()
            Wall(box(x, y, x + random.nextInt(10, 200), y + random.nextInt(10, 200)))
        }
        val walkers = List(10) {
            Walker(
                manager = manager,
                start = at(0f, it * 60f - 300f),
                destination = at(1_700f, random.nextInt(-600, 600).toFloat()),
                radius = random.nextInt(5, 30).toFloat(),
                walls = walls.map { wall -> wall.collisionMask },
            )
        }
        val actors: List<Actor> = walls + walkers
        kubriko.actorManager.add(actors)
        kubriko.actorManager.awaitProcessed()
        repeat(200) {
            kubriko.tick()
            if (it % 10 == 0) Thread.sleep(1)
        }
        kubriko.actorManager.removeAll()
        kubriko.actorManager.awaitProcessed()
        kubriko.tick(count = 5)
        return (actors + walkers.map { it.navigator }).map { WeakReference(it) }
    }

    @Test
    fun aHundredLevelsLeaveNothingBehind() = scene {
        val random = Random(3)
        val levels = List(100) { playLevel(random) }
        Thread.sleep(200)
        kubriko.tick(count = 50)
        val retained = levels.map { it.countRetained() }
        assertTrue(retained.dropLast(1).sum() == 0, "Retained of earlier levels: $retained")
    }
}
