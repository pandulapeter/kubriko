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

import androidx.compose.ui.graphics.ImageBitmap
import kotlin.time.TimeSource

/**
 * Values derived from textures ([create]), each kept for as long as its texture is looked up now and then. However many
 * textures a scene draws they all stay, while those of a scene that was left, or of a game that draws a new bitmap every
 * frame, are let go of after two to three generations of [generationInMilliseconds].
 *
 * Used from the drawing thread only.
 */
internal class TextureCache<V : Any>(
    private val generationInMilliseconds: Long,
    private val clock: Clock = MonotonicClock,
    private val create: (ImageBitmap) -> V,
) {
    /** A `() -> Long` would box what it returns. */
    fun interface Clock {
        fun nowInMilliseconds(): Long
    }

    private class Entry<V>(val value: V, var lastUsedGeneration: Int)

    private val entries = HashMap<ImageBitmap, Entry<V>>()
    private var lastTexture: ImageBitmap? = null
    private var lastEntry: Entry<V>? = null
    private var generation = 0
    private var generationStart = clock.nowInMilliseconds()
    private var lookupsUntilClockCheck = LOOKUPS_PER_CLOCK_CHECK
    val size get() = entries.size

    operator fun get(texture: ImageBitmap): V {
        if (--lookupsUntilClockCheck <= 0) endGenerationIfDue()
        val recent = lastEntry
        if (recent != null && lastTexture === texture) {
            recent.lastUsedGeneration = generation
            return recent.value
        }
        val entry = entries[texture] ?: run {
            endGenerationIfDue()
            Entry(create(texture), generation).also { entries[texture] = it }
        }
        entry.lastUsedGeneration = generation
        lastTexture = texture
        lastEntry = entry
        return entry.value
    }

    /** To be called on every frame, so that unused textures are let go of even while nothing is looked up. */
    fun trim() {
        if (entries.isNotEmpty() && --lookupsUntilClockCheck <= 0) endGenerationIfDue()
    }

    fun clear() {
        entries.clear()
        lastTexture = null
        lastEntry = null
    }

    private fun endGenerationIfDue() {
        lookupsUntilClockCheck = LOOKUPS_PER_CLOCK_CHECK
        val now = clock.nowInMilliseconds()
        if (now - generationStart < generationInMilliseconds) return
        generationStart = now
        generation++
        lastTexture = null
        lastEntry = null
        val iterator = entries.values.iterator()
        while (iterator.hasNext()) {
            // A frame slower than a generation can end one between two uses of a texture, hence the second one.
            if (generation - iterator.next().lastUsedGeneration > 2) iterator.remove()
        }
    }

    private object MonotonicClock : Clock {
        private val start = TimeSource.Monotonic.markNow()

        override fun nowInMilliseconds() = start.elapsedNow().inWholeMilliseconds
    }

    private companion object {
        const val LOOKUPS_PER_CLOCK_CHECK = 16
    }
}
