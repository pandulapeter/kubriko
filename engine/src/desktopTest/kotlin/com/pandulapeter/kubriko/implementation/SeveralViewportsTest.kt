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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.manager.MetadataManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.types.TargetFrameRate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** One instance shown by several viewports at once, composed offscreen. */
class SeveralViewportsTest {
    private class TickCounter : Manager() {
        var ticks = 0

        override fun onUpdate(deltaTimeInMilliseconds: Int) {
            ticks++
        }
    }

    private val tickCounter = TickCounter()
    private val kubriko = Kubriko.newInstance(ViewportManager.newInstance(initialTargetFrameRate = TargetFrameRate.DisplayDefault), tickCounter)
    private val runtime get() = kubriko.get<MetadataManager>().totalRuntimeInMilliseconds

    /** Frames [FRAME_TIME] apart. With a [scheduler], what the loops sleep passes in the time of the frames too. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private class Frames(private val scene: ImageComposeScene, private val scheduler: TestCoroutineScheduler?) {
        private var count = 0L

        fun render(times: Int = 1) = repeat(times) {
            scheduler?.advanceTimeBy(FRAME_TIME)
            scheduler?.runCurrent()
            scene.render(count++ * FRAME_TIME * 1_000_000L).close()
        }

        fun renderUntil(condition: () -> Boolean) = awaitCondition {
            render()
            condition()
        }
    }

    private fun show(content: @Composable () -> Unit, scheduler: TestCoroutineScheduler? = null, test: Frames.() -> Unit) {
        val dispatcher = if (scheduler == null) Dispatchers.Unconfined else StandardTestDispatcher(scheduler)
        val scene = ImageComposeScene(width = 800, height = 400, coroutineContext = dispatcher) { Row { content() } }
        try {
            Frames(scene, scheduler).test()
        } finally {
            scene.close()
            kubriko.dispose()
        }
    }

    @Composable
    private fun Viewport(size: Int) = Box(Modifier.size(size.dp)) { KubrikoViewport(kubriko = kubriko) }

    @Test
    fun theGameRunsAtItsOwnSpeedAlsoWhileOneOfThemLeaves() {
        var isFirstShown by mutableStateOf(true)
        show({
            if (isFirstShown) Viewport(size = 100)
            Viewport(size = 100)
        }) {
            renderUntil { runtime > 0L }
            render(5)
            val start = runtime
            render(100)
            assertEquals(100 * FRAME_TIME, runtime - start, "Game time in 100 frames")
            isFirstShown = false
            render(100)
            assertEquals(200 * FRAME_TIME, runtime - start, "Game time in 200 frames, with a viewport leaving after 100")
        }
    }

    @Test
    fun theGameKeepsToItsFrameRateLimit() {
        kubriko.get<ViewportManager>().setTargetFrameRate(TargetFrameRate.Limit(10))
        show({ repeat(2) { Viewport(size = 100) } }, TestCoroutineScheduler()) {
            renderUntil { runtime > 0L }
            render(50)
            val startRuntime = runtime
            val startTicks = tickCounter.ticks
            render(250)
            val elapsed = 250 * FRAME_TIME
            val ticks = tickCounter.ticks - startTicks
            assertTrue(ticks in 39..41, "$ticks ticks in $elapsed ms")
            assertTrue(abs(elapsed - (runtime - startRuntime)) <= 100 + FRAME_TIME, "${runtime - startRuntime} ms of game time in $elapsed ms")
        }
    }

    @Test
    fun theRemainingOneGetsItsSizeBack() {
        val size = kubriko.get<ViewportManager>().size
        var isSmallShown by mutableStateOf(false)
        show({
            Viewport(size = 300)
            if (isSmallShown) Viewport(size = 50)
        }) {
            renderUntil { size.value.width == 300f }
            isSmallShown = true
            renderUntil { size.value.width == 50f }
            isSmallShown = false
            renderUntil { size.value.width == 300f }
        }
    }

    @Test
    fun theGameGoesOnInOneWhileTheOtherIsCollapsed() {
        val size = kubriko.get<ViewportManager>().size
        var secondSize by mutableStateOf(50)
        show({
            Viewport(size = 300)
            Viewport(size = secondSize)
        }) {
            renderUntil { size.value.width == 50f && runtime > 0L }
            secondSize = 0
            renderUntil { size.value.width == 300f }
            val start = runtime
            render(50)
            assertEquals(50 * FRAME_TIME, runtime - start, "Game time in 50 frames")
        }
    }

    private class Window : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    @Test
    fun oneOfTwoWindowsLosingFocusLeavesTheGameFocused() {
        val isFocused = kubriko.get<StateManager>().isFocused
        val windows = List(2) { Window() }
        show({
            windows.forEach { window ->
                CompositionLocalProvider(LocalLifecycleOwner provides window) { Viewport(size = 100) }
            }
        }) {
            renderUntil { runtime > 0L }
            windows[1].lifecycle.currentState = Lifecycle.State.STARTED
            repeat(50) {
                render()
                Thread.sleep(1)
                assertTrue(isFocused.value, "The first window is still focused")
            }
            windows[0].lifecycle.currentState = Lifecycle.State.STARTED
            renderUntil { !isFocused.value }
        }
    }

    @Test
    fun anotherInstanceLeavingKeepsTheSharedStateManagerFocused() {
        val stateManager = kubriko.get<StateManager>()
        val background = Kubriko.newInstance(stateManager)
        var isBackgroundShown by mutableStateOf(true)
        show({
            Viewport(size = 100)
            if (isBackgroundShown) Box(Modifier.size(100.dp)) { KubrikoViewport(kubriko = background) }
        }) {
            renderUntil { runtime > 0L }
            isBackgroundShown = false
            repeat(50) {
                render()
                Thread.sleep(1)
                assertTrue(stateManager.isFocused.value, "The game is still shown")
            }
        }
        background.dispose()
    }

    private companion object {
        const val FRAME_TIME = 16L
    }
}
