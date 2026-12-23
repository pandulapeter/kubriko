/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime

import androidx.compose.runtime.withFrameNanos
import com.pandulapeter.kubriko.helpers.TickSource
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Ticks a Scene's Kubriko instance, which draws all of it again, only once something about the Scene changed, so that a
 * Scene left open costs nothing: on the next display frame after each change, and then a few times more at growing gaps.
 *
 * Those later ones ([settlingGapsInMilliseconds] after each other) pick up what follows a change without telling:
 * Kubriko culls Actors at most every tenth of a second, and a sprite is drawn only once the project's own
 * `SpriteManager` packed it into its atlas, some time after it was loaded.
 */
internal class SceneFrames(
    private val settlingGapsInMilliseconds: List<Long> = SETTLING_GAPS_IN_MILLISECONDS,
) {
    private val manualTickSource = TickSource.manual()

    /**
     * What the Scene's Kubriko instance is ticked by while [run] runs, which starts it.
     */
    val tickSource: TickSource get() = manualTickSource
    private val requested = MutableStateFlow(0)
    private val drawn = MutableStateFlow(0)

    /**
     * Has the Scene drawn on the next frame, from any thread.
     */
    fun request(): Unit = requested.update { it + 1 }

    /**
     * Returns once the Scene was ticked for a frame after this call, which is only while [run] runs and frames are shown.
     */
    suspend fun awaitNext() {
        val request = requested.updateAndGet { it + 1 }
        drawn.first { it >= request }
    }

    /**
     * Draws the Scene on the frame clock of the calling coroutine, and again after every [request] and whenever one of
     * [changes] emits, until cancelled.
     */
    suspend fun run(changes: List<Flow<*>>): Unit = coroutineScope {
        manualTickSource.start()
        request()
        launch { changes.merge().collect { request() } }
        var settlingFrameCount = 0
        var lastFrameTime: Long? = null
        val onFrame: (Long) -> Unit = { frameTime ->
            val request = requested.value
            settlingFrameCount = if (request == drawn.value) settlingFrameCount + 1 else 0
            val elapsedTime = lastFrameTime?.let { (frameTime - it) / NANOSECONDS_PER_MILLISECOND } ?: 0
            lastFrameTime = frameTime
            // A tick that takes no time draws nothing.
            manualTickSource.tick(elapsedTime.coerceIn(1, MAXIMUM_TICK_IN_MILLISECONDS).toInt())
            drawn.value = request
        }
        while (true) {
            val lastDrawn = drawn.value
            val gap = settlingGapsInMilliseconds.getOrNull(settlingFrameCount)
            if (gap == null) {
                requested.first { it != lastDrawn }
            } else {
                withTimeoutOrNull(gap) { requested.first { it != lastDrawn } }
            }
            withFrameNanos(onFrame)
        }
    }

    companion object {
        val SETTLING_GAPS_IN_MILLISECONDS = listOf(120L, 250L, 500L, 1_000L, 2_000L, 4_000L)
        private const val NANOSECONDS_PER_MILLISECOND = 1_000_000L

        /**
         * Longer than Kubriko waits between culls, so that the first frame after a pause culls.
         */
        private const val MAXIMUM_TICK_IN_MILLISECONDS = 250L
    }
}
