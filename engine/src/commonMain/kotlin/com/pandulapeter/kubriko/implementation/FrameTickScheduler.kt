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

/**
 * Decides, display frame by display frame, when a viewport's frame loop emits a tick and how long it may sleep
 * before awaiting the next frame. Pure: it is fed the frame times, the current time, the tick gate and the target,
 * and keeps no clock of its own.
 *
 * Every viewport's loop has a scheduler, which knows that viewport's own display frames and sleep.
 *
 * @param timeline The time ticked so far, shared by all viewports of the instance.
 * @param display Whatever gives the viewport its display frames, the same for viewports in one window.
 */
internal class FrameTickScheduler(
    private val timeline: TickTimeline = TickTimeline(),
    val display: Any = Any(),
) {
    /** Timestamp of this viewport's previous display frame, -1 if there is none. */
    private var lastFrameTime = -1L

    /**
     * The panel's own frame interval: the gap between two display frames awaited back to back, 0 until it has been
     * measured. Frames slept through (see below) are never observed, so the loop stays awake at least once a second to
     * re-measure it, and it is cleared whenever the timeline restarts.
     */
    var displayFrameInterval = 0f
        private set

    /** When the next display frame may come at the earliest: right after the last one, or once the loop has slept. */
    var awaitsFrameFrom = -1L
        private set

    /** Frame time of the last back-to-back measurement of [displayFrameInterval], -1 if there is none. */
    private var intervalMeasuredAtInMilliseconds = -1L

    /**
     * The gap after a frame that ticked, which may span several of the panel's frames if the game's work took longer than one:
     * it only counts once the next gap, after a frame without a tick, confirms it. 0 if there is none to confirm.
     */
    private var unconfirmedInterval = 0L

    /** [displayFrameInterval], or the last gap while every frame ticks, which leaves none to confirm it. 0 if there is neither. */
    val likelyDisplayFrameInterval get() = if (displayFrameInterval > 0f) displayFrameInterval else unconfirmedInterval.toFloat()

    /** Whether the previous display frame ticked or restarted the timeline. */
    private var hasLastFrameWorked = false

    /**
     * Whether the loop slept through display frames before awaiting the current one, in which case its
     * delta spans several of them and says nothing about the panel's interval.
     */
    private var hasSkippedDisplayFrames = false

    /** When the previous display frame was processed, on the clock the sleep is measured against. */
    private var lastFrameProcessedAtInMilliseconds = 0L

    /**
     * Processes one display frame. Returns the delta to emit as a tick, [NO_TICK], or [RE_ANCHOR] when the timeline
     * restarted (the first frame, or a long gap), on which the loop reports a zero-length update instead of a tick.
     */
    fun onFrame(
        frameTimeInMilliseconds: Long,
        processedAtInMilliseconds: Long,
        canTick: Boolean,
        targetFrameRate: TargetFrameRate,
    ): Int {
        lastFrameProcessedAtInMilliseconds = processedAtInMilliseconds
        timeline.attach(this)
        if (timeline.isRestartedBy(frameTimeInMilliseconds)) {
            forgetDisplayFrameInterval()
        } else if (lastFrameTime != -1L && !hasSkippedDisplayFrames) {
            measureDisplayFrameInterval(frameTimeInMilliseconds)
        } else {
            unconfirmedInterval = 0L
        }
        lastFrameTime = frameTimeInMilliseconds
        awaitsFrameFrom = frameTimeInMilliseconds
        val result = timeline.onFrame(
            loop = this,
            frameTimeInMilliseconds = frameTimeInMilliseconds,
            canTick = canTick,
            targetFrameRate = targetFrameRate,
            displayFrameInterval = displayFrameInterval,
            hasSkippedDisplayFrames = hasSkippedDisplayFrames,
        )
        hasSkippedDisplayFrames = false
        hasLastFrameWorked = result != NO_TICK
        return result
    }

    private fun measureDisplayFrameInterval(frameTimeInMilliseconds: Long) {
        val frameDelta = frameTimeInMilliseconds - lastFrameTime
        if (frameDelta !in 1..TickTimeline.MAXIMUM_FRAME_GAP_IN_MILLISECONDS) {
            unconfirmedInterval = 0L
        } else if (hasLastFrameWorked) {
            unconfirmedInterval = frameDelta
        } else {
            // Rounding to whole milliseconds makes one of a 240 Hz panel's intervals a quarter longer than another.
            val isConfirmed = unconfirmedInterval > 0L && unconfirmedInterval * 4 <= frameDelta * 5
            displayFrameInterval = (if (isConfirmed) unconfirmedInterval else frameDelta).toFloat()
            intervalMeasuredAtInMilliseconds = if (isConfirmed) lastFrameTime else frameTimeInMilliseconds
            unconfirmedInterval = 0L
        }
    }

    /**
     * How long the loop should sleep before awaiting the next display frame, so that a throttled target sleeps through
     * the frames that can't carry its next tick and wakes half a display frame before the one that can. 0 when it
     * should await right away.
     */
    fun sleepBeforeNextFrame(nowInMilliseconds: Long, targetFrameRate: TargetFrameRate): Long {
        if (lastFrameTime != -1L &&
            displayFrameInterval > 0f &&
            lastFrameTime - intervalMeasuredAtInMilliseconds < INTERVAL_REFRESH_PERIOD_IN_MILLISECONDS
        ) {
            val displayFramesUntilTick = timeline.displayFramesUntilTick(targetFrameRate, displayFrameInterval)
            if (displayFramesUntilTick >= 2) {
                val sleepInMilliseconds = ((displayFramesUntilTick - 0.5f) * displayFrameInterval).toLong() -
                        (nowInMilliseconds - lastFrameProcessedAtInMilliseconds)
                if (sleepInMilliseconds > 0L) {
                    return sleepInMilliseconds
                }
            }
        }
        return 0L
    }

    /** Records that the loop slept [sleepInMilliseconds] before awaiting the next display frame. */
    fun onSlept(sleepInMilliseconds: Long) {
        hasSkippedDisplayFrames = true
        awaitsFrameFrom = lastFrameTime + sleepInMilliseconds
        timeline.onSlept(loop = this, sleepInMilliseconds = sleepInMilliseconds)
    }

    /**
     * Resuming after the tick gate was closed: anchors the timeline to the next frame so it doesn't emit one giant
     * catch-up delta.
     */
    fun onResumed() {
        timeline.restart()
        lastFrameTime = -1L
        forgetDisplayFrameInterval()
    }

    /** The viewport left. */
    fun onStopped() = timeline.detach(this)

    private fun forgetDisplayFrameInterval() {
        displayFrameInterval = 0f
        intervalMeasuredAtInMilliseconds = -1L
        unconfirmedInterval = 0L
    }

    companion object {
        /** Returned by [onFrame] when the frame carries no tick. */
        const val NO_TICK = -1

        /** Returned by [onFrame] when the frame restarted the timeline. */
        const val RE_ANCHOR = -2

        private const val INTERVAL_REFRESH_PERIOD_IN_MILLISECONDS = 1_000L
    }
}
