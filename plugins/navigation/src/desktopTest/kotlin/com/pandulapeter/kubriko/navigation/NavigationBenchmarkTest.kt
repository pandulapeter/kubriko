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

import org.junit.Assume
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * How long the ticks of a crowd take, printed, and only run with `KUBRIKO_STRESS=1`, since a time says something only on a computer
 * that does nothing else.
 */
class NavigationBenchmarkTest {

    @Test
    fun aCrowdOfFiveHundred() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        scene {
            val random = Random(1)
            fun place() = at(random.nextFloat() * 4_000, random.nextFloat() * 4_000)
            val houses = List(150) { place().let { Wall(box(it.x.raw, it.y.raw, it.x.raw + 160, it.y.raw + 120)) } }
            val walkers = List(500) { Walker(manager, place(), place(), radius = 12f, speed = 100f) }
            add(*houses.toTypedArray(), *walkers.toTypedArray())
            var arrivedCount = 0
            var arrivedThereCount = 0
            var standingCount = 0L
            val places = Array(walkers.size) { walkers[it].position }
            val times = LongArray(TICK_COUNT)
            for (tick in 0 until TICK_COUNT) {
                val before = System.nanoTime()
                kubriko.tick()
                times[tick] = System.nanoTime() - before
                for ((index, walker) in walkers.withIndex()) {
                    if (walker.position == places[index]) standingCount++
                    places[index] = walker.position
                    if (!walker.navigator.hasArrived) continue
                    arrivedCount++
                    if (distance(walker.position, walker.destination) < 1f) arrivedThereCount++
                    walker.destination = place()
                }
            }
            val settled = times.copyOfRange(TICK_COUNT / 4, TICK_COUNT).also(LongArray::sort)
            println(
                "500 walkers among 150 houses: a tick takes ${settled.average() / 1_000} µs on average, ${settled[settled.size * 99 / 100] / 1_000} µs at the " +
                    "99th percentile, and ${settled.last() / 1_000} µs at most. $arrivedCount arrived, $arrivedThereCount of them at the very place, and ${standingCount / TICK_COUNT} stood still at a time.",
            )
            assertTrue(arrivedCount > 500)
        }
    }

    private companion object {
        const val TICK_COUNT = 6_000
    }
}
