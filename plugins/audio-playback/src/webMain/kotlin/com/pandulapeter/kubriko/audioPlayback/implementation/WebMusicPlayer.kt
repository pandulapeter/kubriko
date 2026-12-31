/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.kubriko.audioPlayback.implementation

import kotlinx.browser.window
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import org.khronos.webgl.ArrayBuffer
import kotlin.js.Promise

internal class WebMusicPlayer private constructor(
    private var audioBuffer: AudioBuffer?,
) {
    private var audioContext: AudioContext? = null
    private var sourceNode: AudioBufferSourceNode? = null
    private var channelSplitterNode: ChannelSplitterNode? = null
    private var channelMergerNode: ChannelMergerNode? = null
    private var leftGainNode: GainNode? = null
    private var rightGainNode: GainNode? = null
    var isPlaying = false
        private set
    private var pausedAt = 0.0
    private var startedAt = 0.0
    private var leftVolume = 1f
    private var rightVolume = 1f

    /**
     * Starts playback unless disposed – when [shouldRestart] is true we rewind the position before starting.
     */
    fun play(shouldLoop: Boolean, shouldRestart: Boolean) {
        val buffer = audioBuffer ?: return
        if (shouldRestart) {
            stopInternal(resetPosition = true)
        }

        if (!isPlaying) {
            rebuildAudioGraph(buffer, shouldLoop)
            sourceNode?.start(0.0, pausedAt)
            audioContext?.let { context ->
                if (context.state == WebAudioUnlocker.STATE_SUSPENDED) {
                    context.resumeIgnoringRejection()
                }
                WebAudioUnlocker.register(context)
            }
            startedAt = (audioContext?.currentTime ?: 0.0) - pausedAt
            isPlaying = true
        } else {
            sourceNode?.loop = shouldLoop
        }
    }

    fun pause() {
        if (!isPlaying) return
        val elapsed = (audioContext?.currentTime ?: 0.0) - startedAt
        val duration = audioBuffer?.duration ?: 0.0
        pausedAt = if (duration > 0.0) elapsed % duration else 0.0
        stopInternal(resetPosition = false)
    }

    fun stop() {
        stopInternal(resetPosition = true)
    }

    fun setVolume(leftVolume: Float, rightVolume: Float) {
        this.leftVolume = leftVolume.coerceIn(0f, 1f)
        this.rightVolume = rightVolume.coerceIn(0f, 1f)
        applyVolumeToNodes()
    }

    fun dispose() {
        stopInternal(resetPosition = true)
        audioBuffer = null
        audioContext = null
    }

    private fun stopInternal(resetPosition: Boolean) {
        sourceNode?.let {
            runCatching { it.stop() }
            it.disconnect()
            it.buffer = null
        }
        sourceNode = null
        tearDownAudioGraph()
        audioContext?.let {
            WebAudioUnlocker.unregister(it)
            it.suspend()
            it.close()
        }
        audioContext = null
        isPlaying = false
        if (resetPosition) {
            pausedAt = 0.0
        }
        startedAt = 0.0
    }

    private fun rebuildAudioGraph(buffer: AudioBuffer, shouldLoop: Boolean) {
        tearDownAudioGraph()
        val context = AudioContext().also { audioContext = it }
        val source = context.createBufferSource().apply {
            this.buffer = buffer
            loop = shouldLoop
        }
        source.onended = {
            if (sourceNode === source) {
                stopInternal(resetPosition = true)
            }
        }
        val splitter = context.createChannelSplitter(2)
        val merger = context.createChannelMerger(2)
        val leftGain = context.createGain()
        val rightGain = context.createGain()

        source.connect(splitter)
        splitter.connect(leftGain, output = 0)
        // The splitter leaves the second output of a mono source silent.
        splitter.connect(rightGain, output = if (buffer.numberOfChannels == 1) 0 else 1)
        leftGain.connect(merger, output = 0, input = 0)
        rightGain.connect(merger, output = 0, input = 1)
        merger.connect(context.destination)

        sourceNode = source
        channelSplitterNode = splitter
        channelMergerNode = merger
        leftGainNode = leftGain
        rightGainNode = rightGain
        applyVolumeToNodes()
    }

    private fun applyVolumeToNodes() {
        leftGainNode?.gain?.value = leftVolume.toDouble()
        rightGainNode?.gain?.value = rightVolume.toDouble()
    }

    private fun tearDownAudioGraph() {
        channelSplitterNode?.disconnect()
        channelMergerNode?.disconnect()
        leftGainNode?.disconnect()
        rightGainNode?.disconnect()
        channelSplitterNode = null
        channelMergerNode = null
        leftGainNode = null
        rightGainNode = null
    }

    companion object {
        /** Fetches and decodes [uri], or returns `null` when either step fails. */
        suspend fun load(uri: String): WebMusicPlayer? = try {
            val response = window.fetch(uri).await()
            if (!response.ok) {
                null
            } else {
                val arrayBuffer = response.arrayBuffer().await()
                val decodingContext = AudioContext()
                val audioBuffer = try {
                    decodingContext.decodeAudioData(arrayBuffer).await()
                } finally {
                    decodingContext.close()
                }
                WebMusicPlayer(audioBuffer)
            }
        } catch (exception: Throwable) {
            if (exception is CancellationException) throw exception
            null
        }
    }
}

internal external class AudioContext : JsAny {
    fun decodeAudioData(audioData: ArrayBuffer): Promise<AudioBuffer>
    fun createBufferSource(): AudioBufferSourceNode
    fun createGain(): GainNode
    fun createChannelSplitter(numberOfOutputs: Int = definedExternally): ChannelSplitterNode
    fun createChannelMerger(numberOfInputs: Int = definedExternally): ChannelMergerNode
    fun suspend()
    fun resume(): Promise<JsAny?>
    fun close()
    val destination: AudioNode
    val currentTime: Double
    val state: String
    var onstatechange: ((JsAny) -> Unit)?
}

internal external class AudioBuffer : JsAny {
    val duration: Double
    val numberOfChannels: Int
}

internal external class AudioBufferSourceNode : AudioNode {
    var buffer: AudioBuffer?
    var loop: Boolean
    var onended: ((JsAny) -> Unit)?
    fun start(time: Double = definedExternally, resume: Double = definedExternally)
    fun stop(time: Double = definedExternally)
}

internal external class GainNode : AudioNode {
    val gain: AudioParam
}

internal external class ChannelSplitterNode : AudioNode

internal external class ChannelMergerNode : AudioNode

internal external class AudioParam : JsAny {
    var value: Double
}

internal abstract external class AudioNode : JsAny {
    fun connect(destinationNode: AudioNode, output: Int = definedExternally, input: Int = definedExternally)
    fun disconnect()
}
