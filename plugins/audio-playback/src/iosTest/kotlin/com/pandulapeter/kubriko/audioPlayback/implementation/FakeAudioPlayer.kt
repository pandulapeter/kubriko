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

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSURL
import kotlin.concurrent.Volatile

/**
 * Plays without an audio device, which a simulator on a build server lacks. Its time only moves when told to, and the file
 * behind the URI is only there because the superclass has to open one.
 */
@OptIn(ExperimentalForeignApi::class)
internal class FakeAudioPlayer(
    uri: String,
    private val canPlay: () -> Boolean = { true },
) : AVAudioPlayer(contentsOfURL = NSURL.URLWithString(uri)!!, fileTypeHint = null, error = null) {

    @Volatile
    private var isRunning = false

    @Volatile
    private var time = 0.0

    @Volatile
    private var loudness = 1f

    override fun play(): Boolean {
        isRunning = isRunning || canPlay()
        return isRunning
    }

    override fun pause() {
        isRunning = false
    }

    override fun stop() {
        isRunning = false
    }

    override fun isPlaying() = isRunning

    override fun currentTime() = time

    override fun setCurrentTime(currentTime: Double) {
        time = currentTime
    }

    override fun volume() = loudness

    override fun setVolume(volume: Float) {
        loudness = volume
    }

    override fun setPan(pan: Float) = Unit

    override fun setNumberOfLoops(numberOfLoops: Long) = Unit

    /** What a track that isn't looped does at its end. */
    fun reachEnd() {
        isRunning = false
        time = 0.0
    }
}
