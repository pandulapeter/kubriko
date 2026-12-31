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

import com.pandulapeter.kubriko.types.TargetFrameRate
import kotlin.math.roundToInt

/**
 * The time an instance has ticked so far, shared by the [FrameTickScheduler]s of all the viewports showing it: whichever
 * of them delivers a display frame moves the same timeline on, so the game runs in real time however many there are, and
 * at whatever rates their frames come. Only touched from the UI thread.
 */
internal class TickTimeline {
    /** Timestamp of the newest display frame of any viewport, used to derive the per-frame delta, -1 before the first. */
    private var lastFrameTime = -1L

    /** Timestamp of the last emitted tick; the emitted delta is the real time elapsed since it. */
    private var lastProcessedFrameTime = -1L

    /** The loop that delivered the newest display frame. */
    private var lastFrameLoop: FrameTickScheduler? = null

    /**
     * The time until which a loop chose to sleep, so that the viewports' own throttling is never mistaken for the app
     * having been away. The latest one counts, until [sleepingLoop] delivers its next frame.
     */
    private var sleepsUntil = -1L
    private var sleepingLoop: FrameTickScheduler? = null

    /**
     * Subtract-interval accumulator for TargetFrameRate.Limit; preserves the remainder across
     * frames so the achieved rate stays accurate on panels whose refresh rate is not an integer
     * multiple of the target (resetting to zero would drift, e.g. 60 fps on 90 Hz -> 45 fps).
     */
    private var phaseInMilliseconds = 0f

    /** Display-frame counter for TargetFrameRate.DisplayDivider; emits on every divisor-th frame. */
    private var displayFramesSinceTick = 0

    /** The loops of the viewports being shown. */
    private val loops = ArrayList<FrameTickScheduler>(2)

    /** Whether a TargetFrameRate.DisplayDivider last counted the frames of several displays, in [phaseInMilliseconds]. */
    private var isOnSeveralDisplays = false

    fun attach(loop: FrameTickScheduler) {
        if (loop !in loops) loops.add(loop)
    }

    fun detach(loop: FrameTickScheduler) {
        loops.remove(loop)
    }

    /** Anchors the timeline to the next frame, so that the time until then is never emitted. */
    fun restart() {
        lastFrameTime = -1L
        lastFrameLoop = null
        sleepsUntil = -1L
        sleepingLoop = null
        phaseInMilliseconds = 0f
        displayFramesSinceTick = 0
    }

    fun onSlept(loop: FrameTickScheduler, sleepInMilliseconds: Long) {
        val wakesAt = lastFrameTime + sleepInMilliseconds
        if (sleepingLoop === loop || wakesAt > sleepsUntil) {
            sleepsUntil = wakesAt
            sleepingLoop = loop
        }
    }

    /**
     * Whether a frame at [frameTimeInMilliseconds] restarts the timeline: the first one does, and so does one after a long
     * gap (the app was in the background), instead of being emitted as one giant delta.
     */
    fun isRestartedBy(frameTimeInMilliseconds: Long) = lastFrameTime == -1L ||
            frameTimeInMilliseconds - maxOf(lastFrameTime, sleepsUntil) > MAXIMUM_FRAME_GAP_IN_MILLISECONDS

    /** The number of display frames, [displayFrameInterval] apart, until the one that carries the next tick. */
    fun displayFramesUntilTick(targetFrameRate: TargetFrameRate, displayFrameInterval: Float) = when (targetFrameRate) {
        TargetFrameRate.DisplayDefault -> 1
        is TargetFrameRate.Limit -> displayFramesUntil(1000f / targetFrameRate.framesPerSecond, displayFrameInterval)
        is TargetFrameRate.DisplayDivider -> {
            val sharedInterval = sharedInterval(targetFrameRate.divisor)
            if (sharedInterval > 0f) displayFramesUntil(sharedInterval, displayFrameInterval) else targetFrameRate.divisor - displayFramesSinceTick
        }
    }

    private fun displayFramesUntil(tickInterval: Float, displayFrameInterval: Float) =
        ((tickInterval - phaseInMilliseconds) / displayFrameInterval).roundToInt()

    /**
     * The time in which the displays showing the game have [divisor] frames together, or 0 if there is only one, whose frames can be
     * counted one by one. Those of several can't, as each loop sleeps through frames that no other one sees, and ticks on the
     * [divisor]th one would come in bursts wherever the displays' frames nearly coincide.
     */
    private fun sharedInterval(divisor: Int): Float {
        if (divisor == 1 || loops.size < 2) return 0f
        var framesPerMillisecond = 0f
        var displayCount = 0
        for (i in loops.indices) {
            if (isFirstOfItsDisplay(i)) {
                framesPerMillisecond += 1f / loops[i].likelyDisplayFrameInterval
                displayCount++
            }
        }
        return if (displayCount > 1) divisor / framesPerMillisecond else 0f
    }

    private fun isFirstOfItsDisplay(index: Int): Boolean {
        if (!hasKnownFrames(loops[index])) return false
        for (i in 0 until index) {
            if (loops[i].display === loops[index].display && hasKnownFrames(loops[i])) return false
        }
        return true
    }

    /** A window may stop getting frames without leaving, such as a minimized one. */
    private fun hasKnownFrames(loop: FrameTickScheduler) = loop.likelyDisplayFrameInterval > 0f &&
            lastFrameTime - loop.awaitsFrameFrom <= MAXIMUM_FRAME_GAP_IN_MILLISECONDS

    /**
     * Moves on to a display frame of [loop], whose panel's frames are [displayFrameInterval] apart, answering as
     * [FrameTickScheduler.onFrame] does. A frame no newer than the last one changes nothing if that was another loop's.
     */
    fun onFrame(
        loop: FrameTickScheduler,
        frameTimeInMilliseconds: Long,
        canTick: Boolean,
        targetFrameRate: TargetFrameRate,
        displayFrameInterval: Float,
        hasSkippedDisplayFrames: Boolean,
    ): Int {
        if (isRestartedBy(frameTimeInMilliseconds)) {
            restart()
            lastFrameTime = frameTimeInMilliseconds
            lastFrameLoop = loop
            lastProcessedFrameTime = frameTimeInMilliseconds
            return FrameTickScheduler.RE_ANCHOR
        }
        if (sleepingLoop === loop) {
            sleepsUntil = -1L
            sleepingLoop = null
        }
        if (lastFrameLoop !== loop && frameTimeInMilliseconds <= lastFrameTime) return FrameTickScheduler.NO_TICK
        val frameDelta = (frameTimeInMilliseconds - lastFrameTime).toInt()
        lastFrameTime = frameTimeInMilliseconds
        lastFrameLoop = loop
        if (!canTick) {
            // Paused: keep the timeline anchored to the latest frame so resuming does not
            // produce a single giant catch-up delta, and discard accumulated phase.
            lastProcessedFrameTime = frameTimeInMilliseconds
            phaseInMilliseconds = 0f
            displayFramesSinceTick = 0
            return FrameTickScheduler.NO_TICK
        }
        val isTickDue = when (targetFrameRate) {
            TargetFrameRate.DisplayDefault -> true
            is TargetFrameRate.Limit -> isLimitDue(
                frameDelta = frameDelta,
                interval = 1000f / targetFrameRate.framesPerSecond,
                displayFrame = if (hasSkippedDisplayFrames) displayFrameInterval else frameDelta.toFloat(),
            )
            is TargetFrameRate.DisplayDivider -> isDividerDue(targetFrameRate.divisor, frameDelta, displayFrameInterval, hasSkippedDisplayFrames)
        }
        if (!isTickDue) return FrameTickScheduler.NO_TICK
        return (frameTimeInMilliseconds - lastProcessedFrameTime).toInt().also { lastProcessedFrameTime = frameTimeInMilliseconds }
    }

    private fun isDividerDue(divisor: Int, frameDelta: Int, displayFrameInterval: Float, hasSkippedDisplayFrames: Boolean): Boolean {
        val sharedInterval = sharedInterval(divisor)
        if (isOnSeveralDisplays != sharedInterval > 0f) {
            isOnSeveralDisplays = sharedInterval > 0f
            phaseInMilliseconds = 0f
            displayFramesSinceTick = 0
        }
        if (isOnSeveralDisplays) {
            return isLimitDue(
                frameDelta = frameDelta,
                interval = sharedInterval,
                displayFrame = if (hasSkippedDisplayFrames) displayFrameInterval else frameDelta.toFloat(),
                // The frames of several displays may come close together and then leave a gap longer than an interval.
                maximumBacklog = 2 * sharedInterval,
            )
        }
        displayFramesSinceTick += if (hasSkippedDisplayFrames) (frameDelta / displayFrameInterval).roundToInt().coerceAtLeast(1) else 1
        return (displayFramesSinceTick >= divisor).also { isDue -> if (isDue) displayFramesSinceTick = 0 }
    }

    private fun isLimitDue(frameDelta: Int, interval: Float, displayFrame: Float, maximumBacklog: Float = interval): Boolean {
        phaseInMilliseconds += frameDelta
        // Tick on whichever display frame lands closest to the deadline instead of on the
        // first one past it: display frames arrive on a grid the target rarely divides, so
        // demanding a full interval postpones every near-miss by a whole frame and quantizes
        // the achieved rate down to a fraction of the target - most visibly when the panel
        // itself runs at the target rate (see PlatformFrameRateHint), where the two throttles
        // compound instead of stacking. After a sleep the delta spans several display frames,
        // so the tolerance is half of the panel's own interval rather than of the delta.
        if (phaseInMilliseconds < interval - displayFrame / 2f) return false
        phaseInMilliseconds -= interval
        // Catch-up guard: after a long stall (e.g. backgrounding) collapse the
        // backlog instead of bursting many ticks to catch up.
        if (phaseInMilliseconds >= maximumBacklog) {
            phaseInMilliseconds = 0f
        }
        return true
    }

    companion object {
        /** Display frames further apart than this, the loops' own sleep not counted, mean that the app was away. */
        const val MAXIMUM_FRAME_GAP_IN_MILLISECONDS = 2_000L
    }
}
