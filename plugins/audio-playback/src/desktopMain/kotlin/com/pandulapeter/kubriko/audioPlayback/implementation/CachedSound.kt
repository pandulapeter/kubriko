/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import java.io.ByteArrayInputStream
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.Line
import javax.sound.sampled.LineEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * A sound with a pool of [clips] opened up front, so that it can be played several times at once.
 *
 * A clip whose audio device went away never stops: it hangs where it was and keeps its thread busy, even once a device is
 * back. While a clip plays, [scope] therefore watches it, and replaces the ones that stand still although their sound is over:
 * one may also stand still for a while and go on, after the computer was asleep or while the sound server is stalled.
 *
 * @param duration How long the sound is.
 * @param missingClipCount How many clips the pool lacks, to be opened once a play finds none idle.
 * @param scope Has to allow blocking: opening, reading, and closing a clip may all wait for the device.
 * @param openClip Opens another clip of the same sound, or returns `null` when no device takes it.
 */
internal class CachedSound(
    clips: List<Clip>,
    private var missingClipCount: Int,
    private val duration: Duration,
    private val scope: CoroutineScope,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    private val openClip: () -> Clip?,
) {
    private val lock = Any()

    /** The clips that aren't playing. Only touched while holding [lock], like every other state of the class. */
    private val idleClips = ArrayDeque(clips)
    private val runningPlays = ArrayList<Play>(clips.size)
    private var isWatching = false
    private var isDisposed = false

    init {
        clips.forEach(::returnToPoolOnceStopped)
    }

    /** Plays the sound at [volume], and returns whether it could: not when every clip is busy, nor once disposed. */
    fun play(volume: Float): Boolean = synchronized(lock) {
        if (isDisposed) return false
        val clip = idleClips.removeFirstOrNull()
        if (clip == null) {
            if (missingClipCount > 0) startWatching()
            return false
        }
        runningPlays.add(Play(clip, end = timeSource.markNow() + duration + END_MARGIN))
        startWatching()
        clip.framePosition = 0
        clip.applyVolume(volume)
        clip.start()
        true
    }

    private fun returnToPoolOnceStopped(clip: Clip) = clip.addLineListener { event ->
        if (event.type == LineEvent.Type.STOP) {
            synchronized(lock) {
                if (runningPlays.removeAll { it.clip === clip }) {
                    idleClips.addLast(clip)
                }
            }
        }
    }

    private fun startWatching() {
        if (isWatching) return
        isWatching = true
        scope.launch {
            do {
                openMissingClips()
                delay(WATCH_INTERVAL_IN_MILLISECONDS)
                val hasAbandonedClips = abandonHungClips()
            } while (shouldKeepWatching(hasAbandonedClips))
        }
    }

    private fun openMissingClips() {
        repeat(synchronized(lock) { missingClipCount }) {
            val clip = openClip() ?: return
            returnToPoolOnceStopped(clip)
            val isNeeded = synchronized(lock) {
                if (!isDisposed) {
                    missingClipCount--
                    idleClips.addLast(clip)
                }
                !isDisposed
            }
            if (!isNeeded) {
                close(clip)
                return
            }
        }
    }

    /**
     * Gives up on every clip that has not moved between two looks after the time it should have ended by. The idle ones were opened
     * on the same device, and would hang the same way once played, so they go too. Returns whether there was any.
     */
    private fun abandonHungClips(): Boolean {
        // Read outside the lock: a hung device may keep a call to its line waiting, which must not hold up play().
        val framePositions = synchronized(lock) { runningPlays.filter { it.end.hasPassedNow() } }.map { it to it.clip.longFramePosition }
        val abandonedClips = synchronized(lock) {
            if (isDisposed) return false
            val hungPlays = framePositions.filter { (play, framePosition) ->
                val isHung = play.lastFramePosition == framePosition
                play.lastFramePosition = framePosition
                isHung && runningPlays.any { it === play }
            }.map { (play, _) -> play }
            if (hungPlays.isEmpty()) return false
            runningPlays.removeAll(hungPlays)
            val abandonedClips = hungPlays.map(Play::clip) + idleClips
            idleClips.clear()
            missingClipCount += abandonedClips.size
            abandonedClips
        }
        abandonedClips.forEach { clip -> scope.launch { close(clip) } }
        return true
    }

    private fun shouldKeepWatching(hasAbandonedClips: Boolean) = synchronized(lock) {
        isWatching = !isDisposed && (hasAbandonedClips || runningPlays.isNotEmpty())
        isWatching
    }

    fun dispose() {
        val clips = synchronized(lock) {
            if (isDisposed) return
            isDisposed = true
            idleClips + runningPlays.map(Play::clip)
        }
        clips.forEach(::close)
    }

    private fun close(clip: Clip) {
        runCatching { clip.stop() }
        runCatching { clip.close() }
    }

    /** @param end When the sound is over at the latest, on a device that works. */
    private class Play(val clip: Clip, val end: TimeMark) {
        /** Where it was at the last look since [end]. */
        var lastFramePosition = -1L
    }

    companion object {
        private const val WATCH_INTERVAL_IN_MILLISECONDS = 2_000L
        private val END_MARGIN = 2.seconds

        /**
         * Returns `null` when none of the clips opens, so the sound counts as a failed load. On a system with no Clip
         * line at all (no audio device) the empty sound is returned instead: retrying cannot fix that, and every
         * `play()` of a failed sound would retry the load.
         */
        @OptIn(DelicateCoroutinesApi::class)
        fun create(
            audioData: ByteArray,
            audioFormat: AudioFormat,
            maxSimultaneousStreams: Int,
            isClipSupported: () -> Boolean = { AudioSystem.isLineSupported(Line.Info(Clip::class.java)) },
            newClip: () -> Clip = { AudioSystem.getClip() },
        ): CachedSound? {
            val frameCount = audioData.size / audioFormat.frameSize
            // A clip without a frame never tells that it stopped, and there is nothing to hear.
            if (frameCount == 0) return CachedSound(emptyList(), missingClipCount = 0, duration = Duration.ZERO, scope = GlobalScope, openClip = { null })
            val clips = List(maxSimultaneousStreams) { openClip(audioData, audioFormat, newClip) }.filterNotNull()
            if (clips.isEmpty() && isClipSupported()) return null
            return CachedSound(
                clips = clips,
                missingClipCount = if (clips.isEmpty()) maxSimultaneousStreams else 0,
                duration = (frameCount.toDouble() / audioFormat.frameRate).seconds,
                scope = GlobalScope + Dispatchers.IO,
                openClip = { openClip(audioData, audioFormat, newClip) },
            )
        }

        private fun openClip(audioData: ByteArray, audioFormat: AudioFormat, newClip: () -> Clip): Clip? = try {
            newClip().apply {
                open(
                    AudioInputStream(
                        ByteArrayInputStream(audioData),
                        audioFormat,
                        audioData.size.toLong() / audioFormat.frameSize,
                    ),
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}
