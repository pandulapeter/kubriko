/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import com.pandulapeter.kubrikoCreator.testing.creatorDirectory
import com.pandulapeter.kubrikoCreator.testing.creatorSourceRoots
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Finds what would redraw the window on every display frame for as long as something goes on, which may be an hour: that is
 * a `Spinner` or `pulsing`, and Material's bar only with how much is done.
 */
class CalmMotionTest {

    @Test
    fun nothingMovesOnEveryFrameForAsLongAsSomethingGoesOn() {
        val found = creatorSourceRoots().flatMap { root ->
            root.walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
                endlessMotionIn(file.readText()).map { "${file.relativeTo(creatorDirectory()).invariantSeparatorsPath}: $it" }
            }
        }
        assertEquals(emptyList(), found)
    }

    @Test
    fun aBarIsFoundOnlyWithoutItsProgress() {
        assertEquals(listOf("LinearProgressIndicator"), endlessMotionIn("LinearProgressIndicator(modifier = Modifier.width(width(progress)))"))
        assertEquals(emptyList(), endlessMotionIn("LinearProgressIndicator(\n    modifier = Modifier.width(2.dp),\n    progress = { done(it) },\n)"))
        assertEquals(listOf("CircularProgressIndicator"), endlessMotionIn("CircularProgressIndicator()"))
    }

    private fun endlessMotionIn(source: String): List<String> {
        val bars = Regex("\\bLinearProgressIndicator\\(").findAll(source).filterNot { "progress = " in argumentsFrom(source, it.range.last) }
        return (Regex("\\b(CircularProgressIndicator|rememberInfiniteTransition|infiniteRepeatable)\\(").findAll(source) + bars).map { it.value.dropLast(1) }.toList()
    }

    private fun argumentsFrom(source: String, opening: Int): String {
        var depth = 0
        for (index in opening until source.length) {
            when (source[index]) {
                '(' -> depth++
                ')' -> if (--depth == 0) return source.substring(opening, index)
            }
        }
        return source.substring(opening)
    }
}
