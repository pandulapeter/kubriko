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

import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.testFixtures.BareEngineTick
import com.pandulapeter.kubriko.testFixtures.InterpretedAllocation
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.measureInterpretedAllocatedBytes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NavigationAllocationTest {

    @Test
    fun aSearchAllocatesNothing() {
        val allocated = measureInterpretedAllocatedBytes(Search::class)

        assertTrue(allocated < 1, "Measured $allocated B per search")
    }

    @Test
    fun aTickOfWalkersAllocatesNothing() {
        val allocated = measureInterpretedAllocatedBytes(Ticks::class) - measureInterpretedAllocatedBytes(BareEngineTick::class)

        // An instance with actors allocates a little for them itself, whether or not they navigate.
        assertTrue(allocated < 200, "Measured $allocated B per tick")
    }

    @Test
    fun aLongWaitAllocatesNothingWithoutLogging() = scene {
        val manager = manager as NavigationManagerImpl
        val navigator = manager.newNavigator(20f.sceneUnit)
        navigator.update(at(150f, 10f), at(300f, 0f), 5f.sceneUnit, 16)

        assertEquals(0.0, measureAllocatedBytesPerRun { manager.onLongWait(navigator) })
    }

    /**
     * Ways around walls that move between the searches, on a ground of its own, some leading nowhere.
     */
    object Search : InterpretedAllocation {
        override fun measure(): Double {
            val wall = box(100f, -200f, 120f, 100f)
            val grid = gridOf(wall, circle(150f, 150f, 30f), box(240f, -40f, 320f, 40f))
            val finder = PathFinder(grid) { place -> (place.y.raw + 300f).sceneUnit }
            val path = NavigationPath()
            var run = 0
            return measureAllocatedBytesPerRun(warmUpRuns = 60, measuredRuns = 60) {
                run++
                wall.position = at(110f, if (run % 2 == 0) -50f else 50f)
                grid.rebuild()
                finder.invalidate(at(100f, -200f), at(120f, 200f))
                finder.findPath(at(0f, 0f), at(if (run % 3 == 0) 280f else 400f, 0f), 20f.sceneUnit, path)
            }
        }
    }

    /**
     * Walkers going to and fro around a wall, so they search, settle, and set off again.
     */
    object Ticks : InterpretedAllocation {
        override fun measure(): Double {
            var allocated = 0.0
            scene {
                val walkers = List(10) { Walker(manager, at(0f, it * 50f), at(400f, it * 50f)) }
                add(Wall(box(200f, -100f, 220f, 600f)), *walkers.toTypedArray())
                allocated = measureAllocatedBytesPerRun(warmUpRuns = 1_500, measuredRuns = 1_500) {
                    kubriko.tick()
                    for (index in walkers.indices) {
                        val walker = walkers[index]
                        if (walker.navigator.hasArrived) walker.destination = at(400f - walker.destination.x.raw, walker.destination.y.raw)
                    }
                }
            }
            return allocated
        }
    }
}
