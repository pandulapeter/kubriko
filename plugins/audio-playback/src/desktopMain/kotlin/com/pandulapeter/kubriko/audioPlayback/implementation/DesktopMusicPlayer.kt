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

import javazoom.jl.decoder.Bitstream
import javazoom.jl.decoder.Decoder
import javazoom.jl.decoder.JavaLayerException
import javazoom.jl.decoder.SampleBuffer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.InputStream
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.SourceDataLine
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Streams one MP3 track. Every playback job builds its own decoder chain (decoder, output, and bitstream) and closes it
 * when it ends, so a cancelled job can never touch the chain of the job that replaced it.
 *
 * @param onProblem Told, once each time, what keeps the track from being heard.
 * @param dispatcher Has to allow blocking: writing to an audio line waits for the device.
 * @param deviceDispatcher Has to allow blocking as well: opening, draining, and closing a line wait for the device, maybe forever.
 * @param timeSource Paces the track while no audio device does.
 * @param openLine See [MusicOutput].
 */
internal class DesktopMusicPlayer(
    inputStream: InputStream,
    private val onProblem: (String) -> Unit = {},
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    private val deviceDispatcher: CoroutineDispatcher = dispatcher,
    private val openLine: suspend (AudioFormat) -> SourceDataLine? = ::openMusicLine,
) {
    // Buffer the entire input stream so that we can rewind / restart playback cheaply.
    private val audioData: ByteArray = inputStream.use(InputStream::readBytes)

    private val lock = Any()

    /** Only touched while holding [lock]. */
    private var isDisposed = false

    @Volatile
    private var musicPlayingJob: Job? = null

    // A flow rather than a flag, so the decoding loop can suspend on a resume instead of polling for one.
    private val isMusicPaused = MutableStateFlow(false)

    @Volatile
    private var shouldLoop = false

    @Volatile
    private var leftVolume = 1f

    @Volatile
    private var rightVolume = 1f

    val isPlaying get() = musicPlayingJob?.isActive == true && !isMusicPaused.value

    /** Starts playback unless disposed; when [shouldRestart] is true we rewind to the beginning before playing. */
    fun play(scope: CoroutineScope, shouldLoop: Boolean, shouldRestart: Boolean): Unit = synchronized(lock) {
        if (isDisposed) return
        this.shouldLoop = shouldLoop
        if (shouldRestart) {
            cancelCurrentJob()
        }
        isMusicPaused.value = false
        if (musicPlayingJob == null) {
            musicPlayingJob = startPlayback(scope)
        }
    }

    private fun startPlayback(scope: CoroutineScope) = scope.launch(dispatcher) {
        val decoder = Decoder()
        val output = MusicOutput(deviceDispatcher, openLine)
        val silence = SilentPlayback(timeSource)
        try {
            do {
                // Nothing would slow down the loop of a track without a single sample.
                val hasPlayed = playOnce(decoder, output, silence)
                if (!hasPlayed) onProblem("The music has nothing in it that can be played.")
            } while (shouldLoop && hasPlayed)
            output.drain()
        } finally {
            // A cancelled job cuts its audio instead of playing out the buffered tail over whatever comes next.
            output.close()
            synchronized(lock) {
                if (musicPlayingJob === coroutineContext.job) {
                    musicPlayingJob = null
                    isMusicPaused.value = false
                }
            }
        }
    }

    /** Plays the track from its start to its end, and returns whether there was anything in it to play. */
    private suspend fun playOnce(decoder: Decoder, output: MusicOutput, silence: SilentPlayback): Boolean {
        val bitstream = Bitstream(BufferedInputStream(ByteArrayInputStream(audioData)))
        var hasPlayed = false
        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                if (isMusicPaused.value) {
                    // Suspends while paused rather than waking to read the flag again.
                    isMusicPaused.first { !it }
                    silence.skipToNow()
                }
                val samples = decodeFrame(bitstream, decoder) ?: return hasPlayed
                if (samples.bufferLength > 0) {
                    applyVolume(samples)
                    play(samples, output, silence)
                    hasPlayed = true
                }
            }
        } finally {
            runCatching { bitstream.close() }
        }
    }

    /** Without an audio device the track goes on unheard, to end when it would have, or be heard from where it is by the time there is one. */
    private suspend fun play(samples: SampleBuffer, output: MusicOutput, silence: SilentPlayback) {
        if (silence.shouldTryDevice) {
            // The start of a track waits for its device. From then on the track keeps its pace, however long a device takes.
            val isOpen = output.open(samples, patience = if (silence.isOngoing) Duration.ZERO else MAXIMUM_OPENING_TIME)
            if (isOpen && output.write(samples)) {
                silence.end()
                return
            }
            if (!silence.isOngoing) onProblem("No audio device plays the music. It goes on silently until one does.")
            if (!output.isOpening) silence.postponeNextAttempt()
        }
        silence.pass((samples.bufferLength.toDouble() / samples.channelCount / samples.sampleFrequency).seconds)
    }

    fun pause() {
        // Checked inside the playback loop – decoding stops while keeping the bitstream position.
        isMusicPaused.value = true
    }

    fun stop() = synchronized(lock) {
        cancelCurrentJob()
    }

    private fun cancelCurrentJob() {
        musicPlayingJob?.cancel()
        musicPlayingJob = null
        isMusicPaused.value = false
    }

    fun dispose() = synchronized(lock) {
        isDisposed = true
        cancelCurrentJob()
    }

    fun setVolume(leftVolume: Float, rightVolume: Float) {
        // Store the latest volume so that it can be applied on the next decoded frame.
        this.leftVolume = leftVolume
        this.rightVolume = rightVolume
    }

    /** Returns `null` at the end of the track, which is also where it can't be decoded any further. */
    private fun decodeFrame(bitstream: Bitstream, decoder: Decoder): SampleBuffer? = try {
        bitstream.readFrame()?.let { header ->
            (decoder.decodeFrame(header, bitstream) as SampleBuffer).also { bitstream.closeFrame() }
        }
    } catch (_: JavaLayerException) {
        null
    } catch (_: ArrayIndexOutOfBoundsException) {
        null
    }

    /**
     * Applies per-channel gain so that left / right sliders behave the same way as on Android.
     */
    private fun applyVolume(buffer: SampleBuffer) {
        val channels = buffer.channelCount
        val array = buffer.buffer
        if (channels <= 0) return

        val clampedLeft = leftVolume.coerceIn(0f, 1f)
        val clampedRight = rightVolume.coerceIn(0f, 1f)
        if (channels == 1) {
            // Mono streams get the average gain to remain centered.
            val gain = (clampedLeft + clampedRight) / 2f
            for (index in 0 until buffer.bufferLength) {
                array[index] = scaleSample(array[index], gain)
            }
        } else {
            for (index in 0 until buffer.bufferLength) {
                val gain = if (index % channels == 0) clampedLeft else clampedRight
                array[index] = scaleSample(array[index], gain)
            }
        }
    }

    private fun scaleSample(sample: Short, gain: Float): Short {
        val scaled = (sample.toInt() * gain).roundToInt()
        return scaled.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }

    private companion object {
        val MAXIMUM_OPENING_TIME = 5.seconds
    }
}
