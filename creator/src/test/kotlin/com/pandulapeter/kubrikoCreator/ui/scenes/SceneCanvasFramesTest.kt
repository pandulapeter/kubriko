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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorTypeLook
import com.pandulapeter.kubrikoCreator.sceneRuntime.FrameHandle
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
import kotlin.test.fail

/**
 * That an open Scene is ticked and drawn once for each change to it, and otherwise not at all. It isn't drawn a few times
 * more after a change here, so that every tick counted is the change's own: `SceneFramesTest` checks those, and that a
 * sprite that finished loading draws the Scene.
 */
@OptIn(ExperimentalTestApi::class)
class SceneCanvasFramesTest {
    /**
     * Counts the ticks of the Scene's Kubriko instance and how often its Actors' layer is drawn.
     */
    private class Counter : Manager() {
        var ticks = 0
        var draws = 0
        var onDraw = {}

        override fun onUpdate(deltaTimeInMilliseconds: Int) {
            ticks++
        }

        @Composable
        override fun processModifier(modifier: Modifier, layerIndex: Int?, gameTime: State<Long>) = if (layerIndex == null) {
            modifier
        } else {
            modifier.drawWithContent {
                draws++
                onDraw()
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
        entryPoint = object : CreatorEntryPoint {
            override fun createSerializationManager() = EditableMetadata.newSerializationManagerInstance()

            override fun createCustomManagers() = listOf(counter)
        },
        settlingGapsInMilliseconds = emptyList(),
    )
    private val host = Host()
    private var actors by mutableStateOf(listOf(ball("ball", 0f)))
    private var looks by mutableStateOf(mapOf("Ball" to look(0xFF3366CC)))
    private var selectedIds by mutableStateOf(emptyList<String>())
    private var width by mutableStateOf(400)
    private var isShown by mutableStateOf(true)
    private var isInFocusedWindow by mutableStateOf(true)

    @AfterTest
    fun tearDown() = view.dispose()

    private fun ball(id: String, x: Float) = SceneActorEntry("Ball", SceneDocument.blockBuiltState(x, 0f, 60f, 60f), id)

    private fun look(color: Long) = ActorTypeLook(ActorShape.RECTANGLE, color = color, width = 60f, height = 60f)

    /**
     * Runs [block] once the Scene is shown and nothing about it changes any more, with the clock standing still.
     */
    private fun showingAScene(block: ComposeUiTest.() -> Unit) = uiTest(width = 500, height = 300) {
        showing {
            val window = LocalWindowInfo.current
            val windowInfo = remember(window) {
                object : WindowInfo by window {
                    override val isWindowFocused get() = isInFocusedWindow
                }
            }
            CompositionLocalProvider(LocalWindowInfo provides windowInfo) {
                if (isShown) Canvas()
            }
        }
        awaitLoaded(revision = 1, actorCount = 1)
        waitUntil(timeoutMillis = 5_000) { counter.draws > 0 }
        mainClock.autoAdvance = false
        awaitSettled()
        block()
    }

    @Composable
    private fun Canvas() = Box(
        modifier = Modifier.size(width.dp, 300.dp),
    ) {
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
            dragState = remember { SidebarDragState() },
            canPlace = { true },
            onPlace = { _, _, _ -> },
            grid = remember { SceneGrid(16f, isSnappingByDefault = false) },
            isSnapping = false,
            menuActions = { emptyList() },
            pictureHost = host,
        )
    }

    /**
     * Waits for the threads that create and add the Actors, which the test's clock doesn't move.
     */
    private fun ComposeUiTest.awaitLoaded(revision: Int, actorCount: Int) = waitUntil(timeoutMillis = 5_000) {
        view.loadRevision.value >= revision && view.kubriko.get<ActorManager>().allActors.value.count { it is Visible } == actorCount
    }

    private fun ComposeUiTest.showFrames(count: Int) = repeat(count) {
        mainClock.advanceTimeByFrame()
        waitForIdle()
    }

    /**
     * Shows frames until several in a row didn't tick the Scene.
     */
    private fun ComposeUiTest.awaitSettled() {
        var quietFrameCount = 0
        repeat(500) {
            val ticks = counter.ticks
            showFrames(1)
            quietFrameCount = if (counter.ticks == ticks) quietFrameCount + 1 else 0
            if (quietFrameCount == 10) return
        }
        fail("The Scene is ticked though nothing about it changes.")
    }

    /**
     * That [change] ticks a settled Scene [expectedTicks] times, drawing it, within the few frames that notice and show it.
     */
    private fun ComposeUiTest.assertDraws(name: String, expectedTicks: IntRange = 1..1, change: () -> Unit) {
        awaitSettled()
        val (ticks, draws) = counter.ticks to counter.draws
        change()
        showFrames(4)
        assertTrue(counter.ticks - ticks in expectedTicks, "$name ticks the Scene, which was ticked ${counter.ticks - ticks} times")
        assertTrue(counter.draws > draws, "$name draws the Scene")
    }

    /**
     * As [assertDraws], for a [change] that loads the Scene again, partly on other threads. Its Actors may be added and
     * removed on other frames than the one that shows the rest, up to [expectedTicks].
     */
    private fun ComposeUiTest.assertDrawsOnceLoaded(name: String, actorCount: Int, expectedTicks: IntRange, change: () -> Unit) = assertDraws(name, expectedTicks) {
        val revision = view.loadRevision.value
        change()
        mainClock.autoAdvance = true
        awaitLoaded(revision + 1, actorCount)
        mainClock.autoAdvance = false
    }

    private fun screenPointOf(handle: FrameHandle) = assertNotNull(view.frameOf("ball")).pointOf(handle).let { view.toScreen(SceneOffset(it.x.sceneUnit, it.y.sceneUnit)) }

    private fun ComposeUiTest.selectTheBall() {
        onNodeWithTag(CANVAS).performMouseInput { click(view.toScreen(SceneOffset.Zero)) }
        showFrames(2)
        assertEquals(listOf("ball"), selectedIds)
    }

    @Test
    fun aSettledSceneIsNeitherTickedNorDrawnForWhatIsOnlyDrawnOverItAndIsWokenByAChange() = showingAScene {
        val (ticks, draws) = counter.ticks to counter.draws
        showFrames(60)
        assertEquals(ticks to draws, counter.ticks to counter.draws)
        selectedIds = listOf("ball")
        showFrames(10)
        assertEquals(ticks to draws, counter.ticks to counter.draws, "a selection is drawn over the Scene")
        assertDraws("moving the camera") { view.viewportManager.addToCameraPosition(Offset(10f, 0f)) }
    }

    @Test
    fun theCameraTheZoomTheSizeTheLayersAndTheWindowsFocusDrawTheScene() = showingAScene {
        assertDraws("moving the camera") { view.viewportManager.addToCameraPosition(Offset(10f, 0f)) }
        assertDraws("zooming") { view.viewportManager.multiplyScaleFactor(1.5f) }
        assertDraws("resizing") { width = 450 }
        assertDraws("locking a layer") { view.setLayerFilter(SceneLayerFilter(locked = setOf(0))) }
        assertDraws("leaving the window") { isInFocusedWindow = false }
        assertDraws("coming back to the window") { isInFocusedWindow = true }
    }

    @Test
    fun everyFrameOfADragDrawsTheScene() = showingAScene {
        onNodeWithTag(CANVAS).performMouseInput {
            moveTo(Offset(200f, 150f))
            press()
            moveBy(Offset(30f, 0f))
        }
        repeat(5) {
            assertDraws("dragging") { onNodeWithTag(CANVAS).performMouseInput { moveBy(Offset(8f, 0f)) } }
        }
        assertEquals(70f, view.actorOf("ball")!!.body.position.x.raw, 0.5f)
        onNodeWithTag(CANVAS).performMouseInput { release() }
    }

    @Test
    fun everyFrameOfAHandlesDragDrawsTheScene() = showingAScene {
        selectTheBall()
        onNodeWithTag(CANVAS).performMouseInput {
            moveTo(screenPointOf(FrameHandle.BOTTOM_RIGHT))
            press()
            moveBy(Offset(30f, 30f))
        }
        repeat(5) {
            assertDraws("resizing an Actor") { onNodeWithTag(CANVAS).performMouseInput { moveBy(Offset(2f, 2f)) } }
        }
        assertEquals(100f, assertNotNull(view.frameOf("ball")).size.x, 0.5f)
        onNodeWithTag(CANVAS).performMouseInput { release() }
    }

    @Test
    fun whatAHeldArrowKeyMovesIsDrawnWhereItIsAlsoAfterTheSceneIsLoadedAgain() = showingAScene {
        var drawnX: Float? = null
        counter.onDraw = { drawnX = view.actorOf("ball")?.body?.position?.x?.raw }
        selectTheBall()
        assertDraws("pressing an arrow key") { onNodeWithTag(CANVAS).performKeyInput { keyDown(Key.DirectionRight) } }
        assertEquals(1f, drawnX)
        assertDrawsOnceLoaded("loading the Scene", actorCount = 1, expectedTicks = 1..2) { actors = listOf(ball("ball", 40f)) }
        assertEquals(41f, drawnX)
        onNodeWithTag(CANVAS).performKeyInput { keyUp(Key.DirectionRight) }
    }

    @Test
    fun whatChangesInTheSceneDrawsIt() = showingAScene {
        assertDrawsOnceLoaded("an Actor added", actorCount = 2, expectedTicks = 1..2) { actors = actors + ball("other", 100f) }
        assertDrawsOnceLoaded("an Actor moved", actorCount = 2, expectedTicks = 1..1) { actors = listOf(ball("ball", 40f), actors.last()) }
        assertDrawsOnceLoaded("a type's look changed", actorCount = 2, expectedTicks = 1..3) { looks = mapOf("Ball" to look(0xFFCC6633)) }
        assertDrawsOnceLoaded("an Actor removed", actorCount = 1, expectedTicks = 1..2) { actors = actors.take(1) }
        assertDraws("an Actor added by the project's own code") {
            val actorManager = view.kubriko.get<ActorManager>()
            val actor = object : Actor {}
            actorManager.add(actor)
            waitUntil(timeoutMillis = 5_000) { actor in actorManager.allActors.value }
        }
    }

    @Test
    fun aPictureIsOfAFrameDrawnForIt() = showingAScene {
        val ticks = counter.ticks
        val picture = assertNotNull(host.picture)
        val taking = CompletableFuture.supplyAsync { runBlocking { picture.png() } }
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = 5_000) { taking.isDone }
        assertNotNull(taking.get())
        assertEquals(ticks + 1, counter.ticks)
    }

    @Test
    fun aSceneShownAgainIsDrawnAgain() = showingAScene {
        isShown = false
        showFrames(2)
        val ticks = counter.ticks
        view.requestFrame()
        showFrames(20)
        assertEquals(ticks, counter.ticks)
        assertDraws("showing it", expectedTicks = 1..3) { isShown = true }
    }

    private companion object {
        const val CANVAS = "canvas"
    }
}
