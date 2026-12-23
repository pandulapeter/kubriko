/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorTypeLook
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneLayerFilter
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.SidebarDragState
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CompletableFuture
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * That an open Scene is only ticked and drawn when something about it changed, and then on the next frame. When exactly it
 * settles is what `SceneFramesTest` checks, as the gaps between frames are in real time here.
 */
@OptIn(ExperimentalTestApi::class)
class SceneCanvasFramesTest {
    /**
     * Counts the ticks of the Scene's Kubriko instance and how often its Actors' layer is drawn.
     */
    private class Counter : Manager() {
        var ticks = 0
        var draws = 0

        override fun onUpdate(deltaTimeInMilliseconds: Int) {
            ticks++
        }

        @Composable
        override fun processModifier(modifier: Modifier, layerIndex: Int?, gameTime: State<Long>) = if (layerIndex == null) {
            modifier
        } else {
            modifier.drawWithContent {
                draws++
                drawContent()
            }
        }
    }

    private class Host : ScenePictureHost {
        var picture: ScenePicture? = null

        override fun provide(picture: ScenePicture) {
            this.picture = picture
        }

        override fun withdraw(picture: ScenePicture) {
            if (this.picture === picture) this.picture = null
        }
    }

    private val counter = Counter()
    private val view = SceneView(
        object : CreatorEntryPoint {
            override fun createSerializationManager() = EditableMetadata.newSerializationManagerInstance()

            override fun createCustomManagers() = listOf(counter)
        },
    )
    private val host = Host()
    private var actors by mutableStateOf(listOf(ball("ball", 0f)))
    private var looks by mutableStateOf(mapOf("Ball" to look(0xFF3366CC)))
    private var selectedIds by mutableStateOf(emptyList<String>())
    private var width by mutableStateOf(400)
    private var isShown by mutableStateOf(true)

    @AfterTest
    fun tearDown() = view.dispose()

    private fun ball(id: String, x: Float) = SceneActorEntry("Ball", SceneDocument.blockBuiltState(x, 0f, 60f, 60f), id)

    private fun look(color: Long) = ActorTypeLook(ActorShape.RECTANGLE, color = color, width = 60f, height = 60f)

    /**
     * Runs [block] once the Scene is shown, with the clock standing still.
     */
    private fun showingAScene(block: ComposeUiTest.() -> Unit) = uiTest(width = 500, height = 300) {
        showing {
            if (isShown) {
                Box(Modifier.size(width.dp, 300.dp)) {
                    SceneCanvas(
                        modifier = Modifier.testTag(CANVAS),
                        view = view,
                        actors = actors,
                        previews = looks,
                        isSceneReadable = true,
                        selectedIds = selectedIds,
                        onSelectionChange = { selectedIds = it },
                        onMove = {},
                        onTransform = { _, _, _ -> },
                        onRemove = {},
                        onDuplicate = {},
                        dragState = SidebarDragState(),
                        canPlace = { true },
                        onPlace = { _, _, _ -> },
                        grid = SceneGrid(16f, isSnappingByDefault = false),
                        isSnapping = false,
                        menuActions = { emptyList() },
                        pictureHost = host,
                    )
                }
            }
        }
        awaitActors(1)
        waitUntil(timeoutMillis = 5_000) { counter.draws > 0 }
        mainClock.autoAdvance = false
        block()
    }

    /**
     * Waits for the thread that adds the Actors, which the test's clock doesn't move.
     */
    private fun ComposeUiTest.awaitActors(count: Int) = waitUntil(timeoutMillis = 5_000) { view.kubriko.get<ActorManager>().allActors.value.size == count }

    /**
     * Shows frames until none was drawn for longer than the longest gap between two while a Scene settles.
     */
    private fun ComposeUiTest.awaitSettled() {
        var ticks = counter.ticks
        var since = System.nanoTime()
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = 30_000) {
            if (counter.ticks != ticks) {
                ticks = counter.ticks
                since = System.nanoTime()
            }
            System.nanoTime() - since > 5_000_000_000
        }
        mainClock.autoAdvance = false
    }

    private fun ComposeUiTest.showFrames(count: Int) {
        repeat(count) { mainClock.advanceTimeByFrame() }
        waitForIdle()
    }

    /**
     * That [change] draws the Scene within two frames: the one that notices it, and the next.
     */
    private fun ComposeUiTest.assertDraws(name: String, change: () -> Unit) {
        val (ticks, draws) = counter.ticks to counter.draws
        change()
        showFrames(2)
        assertTrue(counter.ticks > ticks, "$name ticks the Scene")
        assertTrue(counter.draws > draws, "$name draws the Scene")
    }

    @Test
    fun aSettledSceneIsNeitherTickedNorDrawnForWhatIsOnlyDrawnOverItAndIsWokenByAChange() = showingAScene {
        awaitSettled()
        val (ticks, draws) = counter.ticks to counter.draws
        showFrames(60)
        assertEquals(ticks to draws, counter.ticks to counter.draws)
        selectedIds = listOf("ball")
        showFrames(10)
        assertEquals(ticks to draws, counter.ticks to counter.draws, "a selection is drawn over the Scene")
        assertDraws("moving the camera") { view.viewportManager.addToCameraPosition(Offset(10f, 0f)) }
    }

    @Test
    fun theCameraTheZoomTheSizeAndTheLayersDrawTheScene() = showingAScene {
        assertDraws("moving the camera") { view.viewportManager.addToCameraPosition(Offset(10f, 0f)) }
        assertDraws("zooming") { view.viewportManager.multiplyScaleFactor(1.5f) }
        assertDraws("resizing") { width = 450 }
        assertDraws("locking a layer") { view.setLayerFilter(SceneLayerFilter(locked = setOf(0))) }
    }

    @Test
    fun everyFrameOfADragDrawsTheScene() = showingAScene {
        onNodeWithTag(CANVAS).performMouseInput {
            moveTo(Offset(200f, 150f))
            press()
            moveBy(Offset(30f, 0f))
        }
        repeat(20) {
            val draws = counter.draws
            onNodeWithTag(CANVAS).performMouseInput { moveBy(Offset(2f, 0f)) }
            mainClock.advanceTimeByFrame()
            waitForIdle()
            assertTrue(counter.draws > draws)
        }
        assertEquals(70f, view.actorOf("ball")!!.body.position.x.raw, 0.5f)
        onNodeWithTag(CANVAS).performMouseInput { release() }
    }

    @Test
    fun whatChangesInTheSceneDrawsIt() = showingAScene {
        assertDrawsOnceLoaded("an Actor added", actorCount = 2) { actors = actors + ball("other", 100f) }
        assertDrawsOnceLoaded("an Actor moved", actorCount = 2) { actors = listOf(ball("ball", 40f), actors.last()) }
        assertDrawsOnceLoaded("a type's look changed", actorCount = 2) { looks = mapOf("Ball" to look(0xFFCC6633)) }
        assertDrawsOnceLoaded("an Actor removed", actorCount = 1) { actors = actors.take(1) }
    }

    /**
     * As [assertDraws], for a [change] loaded on another thread, so without how soon it is drawn.
     */
    private fun ComposeUiTest.assertDrawsOnceLoaded(name: String, actorCount: Int, change: () -> Unit) {
        val draws = counter.draws
        val revision = view.loadRevision.value
        change()
        mainClock.advanceTimeByFrame()
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = 5_000) { view.loadRevision.value > revision }
        awaitActors(actorCount)
        mainClock.autoAdvance = false
        waitForIdle()
        showFrames(2)
        assertTrue(counter.draws > draws, "$name draws the Scene")
    }

    @Test
    fun aPictureIsOfAFrameDrawnForIt() = showingAScene {
        val ticks = counter.ticks
        val picture = assertNotNull(host.picture)
        val taking = CompletableFuture.supplyAsync { runBlocking { picture.png() } }
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = 5_000) { taking.isDone }
        assertNotNull(taking.get())
        assertTrue(counter.ticks > ticks)
    }

    @Test
    fun aSceneShownAgainIsDrawnAgain() = showingAScene {
        isShown = false
        showFrames(2)
        val ticks = counter.ticks
        view.requestFrame()
        showFrames(20)
        assertEquals(ticks, counter.ticks)
        assertDraws("showing it") { isShown = true }
    }

    private companion object {
        const val CANVAS = "canvas"
    }
}
