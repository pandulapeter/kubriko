/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.testFixtures

import com.pandulapeter.kubriko.audioPlayback.MusicManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.lang.reflect.Proxy
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn

/**
 * Stands in for the platform's player in a real [MusicManager], and tells which tracks would be heard.
 *
 * Only for modules that depend on the audio playback plugin. Its player is internal there, hence the reflection.
 */
class RecordingMusicPlayer {
    private val loadGates = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val _playingUris = MutableStateFlow(emptySet<String>())

    /**
     * The tracks that play right now.
     */
    val playingUris: Set<String> get() = _playingUris.value

    /**
     * The [MusicManager] to give to the instance under test.
     */
    val musicManager: MusicManager = createMusicManager()

    /**
     * Keeps [uri] loading until [finishLoading] or [failLoading]. Has to be called before it is first asked for.
     */
    fun holdLoading(uri: String) {
        loadGates[uri] = CompletableDeferred()
    }

    /**
     * Lets [uri] load after [holdLoading] or [failLoading].
     */
    fun finishLoading(uri: String) {
        loadGates.put(uri, CompletableDeferred(true))?.complete(true)
    }

    /**
     * Makes the load of [uri] that is held by [holdLoading] fail, and every other until [finishLoading].
     */
    fun failLoading(uri: String) {
        loadGates.getValue(uri).complete(false)
    }

    private fun createMusicManager(): MusicManager {
        val playerType = Class.forName("com.pandulapeter.kubriko.audioPlayback.implementation.MusicPlayer")
        val player = Proxy.newProxyInstance(playerType.classLoader, arrayOf(playerType)) { _, method, arguments ->
            val uri = arguments?.firstOrNull() as? String
            when (method.name) {
                "preload" -> {
                    @Suppress("UNCHECKED_CAST")
                    load(uri!!, arguments[1] as Continuation<Any?>)
                }
                "play" -> {
                    _playingUris.update { it + uri!! }
                }
                "isPlaying" -> uri in _playingUris.value
                "pause", "stop", "dispose" -> {
                    if (uri != null) _playingUris.update { it - uri }
                    null
                }
                "setVolume" -> null
                else -> error("Unexpected call of ${method.name}.")
            }
        }
        return Class.forName("com.pandulapeter.kubriko.audioPlayback.MusicManagerImpl")
            .getConstructor(Boolean::class.javaPrimitiveType, String::class.java, playerType)
            .newInstance(false, null, player) as MusicManager
    }

    /** The loaded track is its own [uri], which the player is then called with. */
    private fun load(uri: String, continuation: Continuation<Any?>): Any? {
        val block: suspend () -> Any? = {
            if (loadGates[uri]?.await() == false) null else uri
        }
        return block.startCoroutineUninterceptedOrReturn(continuation)
    }
}
