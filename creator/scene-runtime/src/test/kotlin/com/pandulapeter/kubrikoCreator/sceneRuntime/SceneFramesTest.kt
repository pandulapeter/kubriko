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

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware
import com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.pointerInput.PointerInputAware
import com.pandulapeter.kubriko.pointerInput.PointerInputManager
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.sprites.SpriteResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.InternalResourceApi
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SceneFramesTest {
    private class Ticks : Manager() {
        val deltas = mutableListOf<Int>()

        override fun onUpdate(deltaTimeInMilliseconds: Int) {
            deltas += deltaTimeInMilliseconds
        }
    }

    private val frames = SceneFrames()
    private val ticks = Ticks()
    private val kubriko = Kubriko.newInstance(ticks, tickSource = frames.tickSource)

    @AfterTest
    fun tearDown() = kubriko.dispose()

    /**
     * A display that shows a frame every [FRAME] milliseconds of the test's time, when one is asked for.
     */
    private class Display(private val scope: TestScope) : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R {
            delay(FRAME - scope.currentTime % FRAME)
            return onFrame(scope.currentTime * 1_000_000)
        }
    }

    private fun TestScope.show(vararg changes: Flow<*>) = showing { frames.run(changes.toList()) }

    private fun TestScope.showing(drawFrames: suspend () -> Unit) =
        CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler) + Display(this)).launch { drawFrames() }

    private fun TestScope.ticksWithin(milliseconds: Long): Int {
        val before = ticks.deltas.size
        advanceTimeBy(milliseconds)
        testScheduler.runCurrent()
        return ticks.deltas.size - before
    }

    @Test
    fun aSceneIsDrawnAtOnceAndAFewTimesMoreAndThenNotAtAll() = runTest {
        show()
        assertEquals(1, ticksWithin(FRAME))
        assertTrue(ticksWithin(20_000) in 1..8)
        assertEquals(0, ticksWithin(24 * 60 * 60 * 1_000L))
    }

    @Test
    fun aRequestIsDrawnOnTheNextFrameHoweverLongNothingChanged() = runTest {
        show()
        ticksWithin(60_000)
        frames.request()
        frames.request()
        assertEquals(1, ticksWithin(FRAME))
        assertTrue(ticks.deltas.last() in 100..250, "long enough for Kubriko to cull again, and no more than a moment: ${ticks.deltas.last()}")
    }

    @Test
    fun everyFrameIsDrawnWhileSomethingKeepsChanging() = runTest {
        show()
        ticksWithin(60_000)
        repeat(100) {
            frames.request()
            assertEquals(1, ticksWithin(FRAME))
        }
        assertEquals(List(99) { FRAME.toInt() }, ticks.deltas.takeLast(99))
    }

    @Test
    fun aChangeWhileTheSceneSettlesStartsThatOver() = runTest {
        show()
        ticksWithin(FRAME)
        val settling = ticksWithin(60_000)
        frames.request()
        ticksWithin(3_000)
        frames.request()
        assertEquals(1 + settling, ticksWithin(60_000))
    }

    @Test
    fun whatIsFollowedDrawsTheSceneWhenItChanges() = runTest {
        val camera = MutableStateFlow(0)
        val size = MutableStateFlow(0)
        show(camera, size)
        ticksWithin(60_000)
        camera.value++
        assertEquals(1, ticksWithin(FRAME))
        ticksWithin(60_000)
        size.value++
        assertEquals(1, ticksWithin(FRAME))
    }

    @Test
    fun awaitingAFrameReturnsOnceTheSceneWasTickedForIt() = runTest {
        show()
        ticksWithin(60_000)
        val before = ticks.deltas.size
        var ticksWhenReturned = 0
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            frames.awaitNext()
            ticksWhenReturned = ticks.deltas.size
        }
        assertEquals(0, ticksWhenReturned)
        ticksWithin(FRAME)
        assertEquals(before + 1, ticksWhenReturned)
    }

    @Test
    fun aSceneShownAgainIsDrawnAgain() = runTest {
        val shown = show()
        ticksWithin(60_000)
        shown.cancel()
        frames.request()
        assertEquals(0, ticksWithin(60_000))
        show()
        assertEquals(1, ticksWithin(FRAME))
    }

    private class Listener : PointerInputAware, KeyboardInputAware

    /**
     * How often a settled Scene holding [listener], if any, is ticked for each kind of input.
     */
    private fun TestScope.ticksPerInput(listener: Actor?): List<Int> {
        val sceneTicks = Ticks()
        val view = SceneView(
            object : CreatorEntryPoint {
                override fun createSerializationManager() = EditableMetadata.newSerializationManagerInstance()

                override fun createCustomManagers() = listOf(sceneTicks)
            },
        )
        try {
            if (listener != null) view.kubriko.get<ActorManager>().add(listener)
            showing { view.drawFrames() }
            val keyboard = view.kubriko.get<KeyboardInputManager>()
            val pointer = view.kubriko.get<PointerInputManager>()
            val mouse = PointerId(0)
            return listOf<() -> Unit>(
                { keyboard.pressKey(Key.A) },
                { keyboard.releaseKey(Key.A) },
                { pointer.movePointer(mouse, Offset(10f, 10f)) },
                { pointer.pressPointer(mouse, Offset(10f, 10f)) },
                { pointer.movePointer(mouse, Offset(20f, 10f)) },
                { pointer.releasePointer(mouse) },
            ).map { input ->
                ticksWithin(60_000)
                val before = sceneTicks.deltas.size
                input()
                ticksWithin(FRAME)
                sceneTicks.deltas.size - before
            }
        } finally {
            view.dispose()
        }
    }

    @Test
    fun inputDrawsASceneWhoseActorsHearItAndNoOther() = runTest {
        assertEquals(List(6) { 1 }, ticksPerInput(Listener()))
        assertEquals(List(6) { 0 }, ticksPerInput(listener = null))
    }

    @Test
    @OptIn(InternalResourceApi::class)
    fun aSpriteThatFinishedLoadingDrawsTheScene() = runTest {
        val file = File.createTempFile("ball", ".png").apply { ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB), "png", this) }
        val loader = ProjectSpriteLoader(mapOf("ball" to file))
        val sceneTicks = Ticks()
        val view = SceneView(
            SpriteLoadingEntryPoint(
                entryPoint = object : CreatorEntryPoint {
                    override fun createSerializationManager() = EditableMetadata.newSerializationManagerInstance()

                    override fun createCustomManagers() = listOf(sceneTicks)
                },
                loader = loader,
            ),
        )
        try {
            showing { view.drawFrames() }
            ticksWithin(60_000)
            val before = sceneTicks.deltas.size
            ticksWithin(60_000)
            assertEquals(before, sceneTicks.deltas.size)
            loader.load(SpriteResource(DrawableResource("drawable:ball", emptySet())))
            ticksWithin(FRAME)
            assertEquals(before + 1, sceneTicks.deltas.size)
        } finally {
            view.dispose()
            file.delete()
        }
    }

    private companion object {
        const val FRAME = 16L
    }
}
