/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.shaders

import com.pandulapeter.kubriko.shaders.collection.BlurShader
import com.pandulapeter.kubriko.shaders.collection.ChromaticAberrationShader
import com.pandulapeter.kubriko.shaders.collection.RippleShader
import com.pandulapeter.kubriko.shaders.collection.VignetteShader
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.test.fail

class ShaderPreparationTest {

    private val preparation = ShaderPreparation()
    private val first = VignetteShader()
    private val second = ChromaticAberrationShader()
    private val third = RippleShader()

    @Test
    fun nothingIsPreparedUntilAsked() {
        assertNull(preparation.current.value)
        assertFalse(preparation.isPreparing.value)
    }

    @Test
    fun shadersAreDrawnOneAtATimeInOrder() {
        preparation.enqueue(listOf(first, second))

        assertEquals(listOf<Shader<*>>(first, second), drawAll())
    }

    @Test
    fun preparingLastsFromTheCallUntilTheLastShaderIsDrawn() {
        preparation.enqueue(listOf(first, second))
        assertTrue(preparation.isPreparing.value)

        drawCurrent()
        assertTrue(preparation.isPreparing.value)

        drawCurrent()
        assertFalse(preparation.isPreparing.value)
        assertNull(preparation.current.value)
    }

    @Test
    fun anInstanceIsQueuedOnce() {
        preparation.enqueue(listOf(first, second, second, first))
        preparation.enqueue(listOf(first, second))

        assertEquals(listOf<Shader<*>>(first, second), drawAll())
    }

    @Test
    fun anotherInstanceOfTheSameShaderIsQueued() {
        val other = VignetteShader()
        preparation.enqueue(listOf(first, other))

        assertSame(first, preparation.current.value?.shader)
        drawCurrent()
        assertSame(other, preparation.current.value?.shader)
    }

    @Test
    fun shadersQueuedMidwayFollowTheOnesWaiting() {
        preparation.enqueue(listOf(first, second))
        drawCurrent()
        preparation.enqueue(listOf(third))

        assertEquals(listOf<Shader<*>>(second, third), drawAll())
    }

    @Test
    fun aShaderIsPreparedAgainWhenAskedLater() {
        preparation.enqueue(listOf(first))
        drawCurrent()
        preparation.enqueue(listOf(first))

        assertEquals(listOf<Shader<*>>(first), drawAll())
    }

    @Test
    fun aBlurHasNothingToPrepare() {
        preparation.enqueue(listOf(BlurShader()))

        assertNull(preparation.current.value)
        assertFalse(preparation.isPreparing.value)
    }

    @Test
    fun askingAgainIsANewRequest() {
        preparation.enqueue(listOf(first))
        val request = preparation.current.value
        drawCurrent()
        preparation.enqueue(listOf(first))

        assertNotSame(request, preparation.current.value)
    }

    @Test
    fun onlyTheCurrentRequestMovesTheQueueOn() {
        preparation.enqueue(listOf(first, second))
        val request = preparation.current.value!!
        drawCurrent()
        preparation.onDrawn(request)

        assertSame<Shader<*>?>(second, preparation.current.value?.shader)
    }

    @Test
    fun anEmptyRequestPreparesNothing() {
        preparation.enqueue(emptyList())

        assertFalse(preparation.isPreparing.value)
    }

    @Test
    fun whatNoViewportDrawsIsDroppedAfterAWhile() = runTest {
        var givenUpCount = 0
        backgroundScope.launch { preparation.giveUpWithoutViewport { givenUpCount++ } }
        preparation.enqueue(listOf(first, second))

        advanceTimeBy(1_000)
        assertTrue(preparation.isPreparing.value)
        advanceTimeBy(5_000)

        assertFalse(preparation.isPreparing.value)
        assertNull(preparation.current.value)
        assertEquals(1, givenUpCount)
    }

    @Test
    fun aViewportIsWaitedForHoweverSlowlyItDraws() = runTest {
        backgroundScope.launch { preparation.giveUpWithoutViewport { fail("Gave up on ${preparation.current.value}") } }
        preparation.enqueue(listOf(first, second))
        advanceTimeBy(1_000)
        preparation.onViewportShown()

        advanceTimeBy(60_000)

        assertEquals(listOf<Shader<*>>(first, second), drawAll())
    }

    private fun drawCurrent() = preparation.onDrawn(preparation.current.value!!)

    private fun drawAll() = generateSequence { preparation.current.value?.also(preparation::onDrawn)?.shader }.toList()
}
