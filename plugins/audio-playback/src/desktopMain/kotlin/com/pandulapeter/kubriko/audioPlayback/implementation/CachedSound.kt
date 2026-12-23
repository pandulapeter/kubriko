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

import java.io.ByteArrayInputStream
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.Line
import javax.sound.sampled.LineEvent

/**
 * A sound with a pool of [clips] opened up front, so that it can be played several times at once.
 */
internal class CachedSound(
    private val clips: List<Clip>,
) {
    private val lock = Any()

    /** The clips that aren't playing. Only touched while holding [lock], like [isDisposed]. */
    private val idleClips = ArrayDeque(clips)
    private var isDisposed = false

    init {
        clips.forEach { clip ->
            clip.addLineListener { event ->
                if (event.type == LineEvent.Type.STOP) {
                    returnClipToPool(clip)
                }
            }
        }
    }

    /** Plays the sound at [volume], and returns whether it could: not when every clip is busy, nor once disposed. */
    fun play(volume: Float): Boolean = synchronized(lock) {
        if (isDisposed) return false
        val clip = idleClips.removeFirstOrNull() ?: return false
        clip.framePosition = 0
        clip.applyVolume(volume)
        clip.start()
        true
    }

    private fun returnClipToPool(clip: Clip) = synchronized(lock) {
        if (clip !in idleClips) {
            idleClips.addLast(clip)
        }
    }

    fun dispose() {
        synchronized(lock) {
            if (isDisposed) return
            isDisposed = true
        }
        clips.forEach { clip ->
            runCatching { clip.stop() }
            runCatching { clip.close() }
        }
    }

    companion object {
        /**
         * Returns `null` when none of the clips opens, so the sound counts as a failed load. On a system with no Clip
         * line at all (no audio device) the empty sound is returned instead: retrying cannot fix that, and every
         * `play()` of a failed sound would retry the load.
         */
        fun create(audioData: ByteArray, audioFormat: AudioFormat, maxSimultaneousStreams: Int): CachedSound? {
            val clips = List(maxSimultaneousStreams) { openClip(audioData, audioFormat) }.filterNotNull()
            return if (clips.isEmpty() && AudioSystem.isLineSupported(Line.Info(Clip::class.java))) null else CachedSound(clips)
        }

        private fun openClip(audioData: ByteArray, audioFormat: AudioFormat): Clip? = try {
            AudioSystem.getClip().apply {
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
