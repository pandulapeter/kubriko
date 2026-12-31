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

    @Test
    fun aDividerCountsTheFramesOfEveryDisplayAndTicksEvenly() {
        for (divisor in 2..12) {
            val timeline = TickTimeline()
            val tickTimes = tickTimes(
                loops = listOf(Loop(timeline, offset = 0.0, periodAt = { 1000.0 / 60 }), Loop(timeline, offset = 5.0, periodAt = { 1000.0 / 120 })),
                divisor = divisor,
            )
            val rate = tickTimes.size * 1000 / DURATION
            assertTrue(rate in 0.93 * 180 / divisor..1.07 * 180 / divisor, "$rate ticks a second with a divisor of $divisor")
            val longestGap = tickTimes.zipWithNext { one, other -> other - one }.drop(10).max()
            assertTrue(longestGap <= 1000.0 * divisor / 180 + LONGEST_MEASURED_PERIOD, "$longestGap ms between two ticks with a divisor of $divisor")
        }
    }

    /** The frames of these displays come in turns, so that one of them may well carry every tick from the start. */
    @Test
    fun aDisplayWhoseEveryFrameTicksIsCountedToo() {
        val timeline = TickTimeline()
        val tickTimes = tickTimes(
            loops = listOf(0.0, 5.0, 11.0).map { offset -> Loop(timeline, offset = offset, periodAt = { 1000.0 / 60 }, display = Any()) },
            divisor = 2,
        )
        val rate = tickTimes.size * 1000 / DURATION
        assertTrue(rate in 85.0..95.0, "$rate ticks a second in three windows at 60 Hz")
    }

    @Test
    fun aWindowThatGetsNoMoreFramesIsNotCountedByADivider() {
        val timeline = TickTimeline()
        val tickTimes = tickTimes(
            loops = listOf(
                Loop(timeline, offset = 0.0, periodAt = { 1000.0 / 60 }),
                Loop(timeline, offset = 5.0, periodAt = { time -> if (time < 1_000) 1000.0 / 60 else 1_000_000.0 }),
            ),
            divisor = 4,
        )
        val rateAtTheEnd = tickTimes.count { it > DURATION / 2 } * 2_000 / DURATION
        assertTrue(rateAtTheEnd in 14.0..16.0, "$rateAtTheEnd ticks a second in the only window left")
    }

    private fun tickTimes(loops: List<Loop>, divisor: Int): List<Double> {
        val target = TargetFrameRate.DisplayDivider(divisor)
        val tickTimes = ArrayList<Double>()
        loops.forEach { it.awaitFrame(now = 0.0, target) }
        while (true) {
            val loop = loops.minBy { it.nextFrameTime }
            val now = loop.nextFrameTime
            if (now > DURATION) return tickTimes
            if (loop.scheduler.frame(now.roundToLong(), target) >= 0) tickTimes += now
            loop.awaitFrame(now, target)
        }
    }

    /** A frame loop as `InternalViewport` runs it, against a vsync grid whose rate changes on the way. */
    private class Loop(
        timeline: TickTimeline,
        private val offset: Double,
        val periodAt: (Double) -> Double,
        val startsAt: Double = 0.0,
        val stopsAt: Double = Double.MAX_VALUE,
        /** Viewports of one window share its frames, and so their function of the period. */
        display: Any = periodAt,
    ) {
        val scheduler = FrameTickScheduler(timeline, display)
        var isWaitingAtGate = false
        var nextFrameTime = 0.0

        fun awaitFrame(now: Double, targetFrameRate: TargetFrameRate) {
            val sleep = scheduler.sleepBeforeNextFrame(now.roundToLong(), targetFrameRate)
            if (sleep > 0L) scheduler.onSlept(sleep)
            val wokenAt = now + sleep
            val period = periodAt(wokenAt)
            nextFrameTime = (floor((wokenAt - offset) / period + 1e-6) + 1) * period + offset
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
            loops.forEach { if (it.stopsAt < now) it.scheduler.onStopped() }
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
            val longestInterval = divisor * LONGEST_MEASURED_PERIOD + 2 * SLOWEST_PERIOD
            assertTrue(gameTime >= openTime - stretches * (longestInterval + 2 * SLOWEST_PERIOD), "$name: $gameTime ms of game time in $openTime ms")
            // A window joins the count once its period is known, which takes two of its frames.
            val fewestTicks = openTime / longestInterval - 2 * stretches
            assertTrue(ticks >= fewestTicks, "$name: $ticks ticks, of $fewestTicks at least")
            if (isSteady) {
                val displayFrames = loops.distinctBy { it.periodAt }.sumOf { loop ->
                    val end = minOf(loop.stopsAt, DURATION)
                    val closed = if (closures == 0) 0.0 else (minOf(gateOpensAt, end) - maxOf(gateClosesAt, loop.startsAt)).coerceAtLeast(0.0)
                    (end - loop.startsAt - closed) / loop.periodAt(0.0)
                }
                // Periods are measured in whole milliseconds, so that of 144 Hz can be off by a seventh.
                val mostTicks = 1.2 * displayFrames / divisor + 2
                assertTrue(ticks <= mostTicks, "$name: $ticks ticks, of $mostTicks at most")
                if (divisor > 1) {
                    val leastTicks = 0.8 * displayFrames / divisor - 3 * stretches - loops.size
                    assertTrue(ticks >= leastTicks, "$name: $ticks ticks, of $leastTicks for all displays")
                }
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
