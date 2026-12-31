/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.implementation

import com.pandulapeter.kubriko.implementation.FrameTickScheduler.Companion.NO_TICK
import com.pandulapeter.kubriko.implementation.FrameTickScheduler.Companion.RE_ANCHOR
import com.pandulapeter.kubriko.types.TargetFrameRate
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The timeline shared by the frame loops of several viewports; `FrameTickSchedulerTest` covers a single one. */
class TickTimelineTest {

    private fun FrameTickScheduler.frame(
        frameTimeInMilliseconds: Long,
        targetFrameRate: TargetFrameRate = TargetFrameRate.DisplayDefault,
        canTick: Boolean = true,
    ) = onFrame(frameTimeInMilliseconds, frameTimeInMilliseconds, canTick, targetFrameRate)

    @Test
    fun aFrameNoNewerThanTheLastOneOfAnotherViewportIsIgnored() {
        val timeline = TickTimeline()
        val (first, second) = List(2) { FrameTickScheduler(timeline) }
        assertEquals(RE_ANCHOR, first.frame(100))
        assertEquals(NO_TICK, second.frame(100))
        assertEquals(16, first.frame(116))
        assertEquals(NO_TICK, second.frame(110))
        assertEquals(NO_TICK, second.frame(116))
        assertEquals(4, second.frame(120))
        assertEquals(12, first.frame(132))
        assertEquals(0, first.frame(132), "The same viewport's own frame at the same time")
    }

    @Test
    fun aSleepIsNoAbsenceWhoeverDeliversFramesDuringIt() {
        val timeline = TickTimeline()
        val (sleeping, other) = List(2) { FrameTickScheduler(timeline) }
        sleeping.frame(0)
        sleeping.onSlept(5_000)
        assertEquals(3_000, other.frame(3_000))
        assertEquals(2_016, sleeping.frame(5_016))
        assertEquals(RE_ANCHOR, other.frame(7_017))
    }

    @Test
    fun severalViewportsKeepRealTimeUnderEveryTarget() = repeat(400) { seed ->
        for (target in TARGETS) checkRandomly(seed, target)
    }

    /** A frame loop as `InternalViewport` runs it, against a vsync grid whose rate changes on the way. */
    private class Loop(
        timeline: TickTimeline,
        private val offset: Double,
        val periodAt: (Double) -> Double,
        val startsAt: Double = 0.0,
        val stopsAt: Double = Double.MAX_VALUE,
    ) {
        val scheduler = FrameTickScheduler(timeline)
        var isWaitingAtGate = false
        var nextFrameTime = 0.0

        /** The display frames that passed while the loop ran, slept through or not. */
        var displayFrames = 0.0
            private set

        fun awaitFrame(now: Double, targetFrameRate: TargetFrameRate) {
            val sleep = scheduler.sleepBeforeNextFrame(now.roundToLong(), targetFrameRate)
            if (sleep > 0L) scheduler.onSlept(sleep)
            val wokenAt = now + sleep
            val period = periodAt(wokenAt)
            nextFrameTime = (floor((wokenAt - offset) / period + 1e-6) + 1) * period + offset
            displayFrames += (nextFrameTime - now) / period
        }
    }

    private fun checkRandomly(seed: Int, target: TargetFrameRate) {
        val random = Random(seed)
        val name = "Seed $seed, $target"
        val timeline = TickTimeline()
        val isSteady = target !is TargetFrameRate.Limit && seed % 2 == 0

        fun changingPeriod(): (Double) -> Double {
            val periods = List(if (isSteady) 1 else 4) { 1000.0 / PANEL_RATES.random(random) }
            return { time -> periods[(time / 2_500).toInt().coerceAtMost(periods.lastIndex)] }
        }
        val shownPeriod = changingPeriod()
        val shown = Loop(timeline, offset = 0.0, periodAt = shownPeriod)
        val others = listOf(
            Loop(timeline, offset = 0.0, periodAt = shownPeriod),
            Loop(timeline, offset = random.nextDouble(16.0), periodAt = changingPeriod()),
            Loop(timeline, offset = random.nextDouble(HIDDEN_PERIOD), periodAt = { HIDDEN_PERIOD }),
            Loop(timeline, offset = random.nextDouble(16.0), periodAt = changingPeriod(), stopsAt = random.nextDouble(DURATION)),
            Loop(timeline, offset = random.nextDouble(16.0), periodAt = changingPeriod(), startsAt = random.nextDouble(DURATION)),
        ).filter { random.nextBoolean() }
        val loops = (others + shown).shuffled(random)
        val gateClosesAt = if (random.nextBoolean()) random.nextDouble(2_000.0, 6_000.0) else Double.MAX_VALUE
        val gateOpensAt = gateClosesAt + random.nextDouble(3_000.0)

        var gameTime = 0L
        var ticks = 0
        var isClosureNoticed = false
        loops.forEach { it.awaitFrame(now = it.startsAt, target) }
        while (true) {
            val loop = loops.filter { it.nextFrameTime < it.stopsAt }.minBy { it.nextFrameTime }
            val now = loop.nextFrameTime
            if (now > DURATION) break
            if (loop.isWaitingAtGate) {
                loop.isWaitingAtGate = false
                loop.awaitFrame(now, target)
                continue
            }
            val isGateOpen = now !in gateClosesAt..gateOpensAt
            val result = loop.scheduler.frame(now.roundToLong(), target, canTick = isGateOpen)
            if (result >= 0) {
                assertTrue(isGateOpen, "$name: ticked at $now while it may not")
                gameTime += result
                ticks++
            }
            if (isGateOpen) {
                loop.awaitFrame(now, target)
            } else {
                isClosureNoticed = true
                loop.scheduler.onResumed()
                loop.isWaitingAtGate = true
                loop.nextFrameTime = gateOpensAt
            }
        }

        // A gate that closes and opens while every loop sleeps is not noticed, as with a single viewport.
        val closures = if (isClosureNoticed) 1 else 0
        val openTime = DURATION - if (closures == 0) 0.0 else gateOpensAt - gateClosesAt
        val stretches = closures + 1
        assertTrue(gameTime <= openTime + stretches * 2 * SLOWEST_PERIOD, "$name: $gameTime ms of game time in $openTime ms")
        if (target is TargetFrameRate.Limit) {
            // One interval may be under way at the end and one as the gate closes. It is longer after a tick on the frame nearest to
            // its deadline, which comes early by up to half a frame of the viewport delivering it, or half the time since the last
            // frame of any if that viewport has just joined.
            val tickInterval = 1000.0 / target.framesPerSecond
            val earliness = if (loops.any { it.startsAt > 0.0 }) tickInterval / 2 else minOf(HIDDEN_PERIOD, tickInterval) / 2
            val tolerance = stretches * (tickInterval + earliness + 2 * SLOWEST_PERIOD)
            assertTrue(gameTime >= openTime - tolerance, "$name: $gameTime ms of game time in $openTime ms")
            val expectedTicks = openTime * target.framesPerSecond / 1000.0
            assertTrue(ticks <= expectedTicks + 2, "$name: $ticks ticks, of $expectedTicks")
            assertTrue(ticks >= expectedTicks - 3 * stretches, "$name: $ticks ticks, of $expectedTicks")
        } else {
            val divisor = if (target is TargetFrameRate.DisplayDivider) target.divisor else 1
            // Alone, the window always shown sleeps until the frame that is due. Another window's frame during that sleep keeps the
            // ones slept through before it from being counted, so that each sleep may bring the tick only one frame nearer.
            val isOneWindow = loops.all { it.periodAt === shownPeriod }
            val framesBetweenTicks = if (isOneWindow) divisor.toDouble() else divisor * (divisor + 1) / 2 + divisor / 2.0
            val longestInterval = framesBetweenTicks * LONGEST_MEASURED_PERIOD + 2 * SLOWEST_PERIOD
            assertTrue(gameTime >= openTime - stretches * (longestInterval + 2 * SLOWEST_PERIOD), "$name: $gameTime ms of game time in $openTime ms")
            val fewestTicks = openTime / longestInterval - 2 * stretches
            assertTrue(ticks >= fewestTicks, "$name: $ticks ticks, of $fewestTicks at least")
            if (isSteady) {
                // A period measured in whole milliseconds can be short by a seventh, at 144 Hz, which counts four frames slept through
                // as five. Viewports of one window share its frames, and so their function of the period.
                val mostTicks = 1.25 * loops.distinctBy { it.periodAt }.sumOf { it.displayFrames } / divisor + 1
                assertTrue(ticks <= mostTicks, "$name: $ticks ticks, of $mostTicks at most")
            }
        }
    }

    private companion object {
        const val DURATION = 10_000.0
        val PANEL_RATES = listOf(60.0, 90.0, 120.0, 144.0)
        const val SLOWEST_PERIOD = 1000.0 / 60.0

        /** [SLOWEST_PERIOD] between two frame times in whole milliseconds. */
        const val LONGEST_MEASURED_PERIOD = 17.0

        /** What macOS slows the frames of an occluded window to. */
        const val HIDDEN_PERIOD = 300.0
        val TARGETS = listOf(1, 10, 24, 30, 60).map { TargetFrameRate.Limit(it) } +
                listOf(2, 5, 300).map { TargetFrameRate.DisplayDivider(it) } +
                TargetFrameRate.DisplayDefault
    }
}
