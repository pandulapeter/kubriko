/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creatorSession.implementation

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.testFixtures.registerSkiaGraphics
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StateDisplayTest {
    private val entryPoint = TestEntryPoint()
    private val display = StateDisplay(RunningGame { entryPoint })

    @AfterTest
    fun tearDown() {
        display.show(false)
    }

    private fun play(vararg actors: Actor) = newManualKubriko(ActorManager.newInstance(initialActors = actors.toList()))

    private val ManualKubriko.overlays get() = actorManager.allActors.value.filterIsInstance<StateOverlay>()

    private fun ManualKubriko.awaitOverlay(): StateOverlay {
        awaitCondition { overlays.singleOrNull()?.isAdded == true }
        return overlays.single()
    }

    @Test
    fun theStatesOfTheActorsInAnyAreShownAndFollowed() {
        val guard = Guard(state = "idle")
        play(guard, Guard(x = 50f, state = null)).use { game ->
            entryPoint.instances = listOf(game.kubriko)
            assertTrue(display.show(true))
            val overlay = game.awaitOverlay()
            assertEquals(listOf("idle"), overlay.labels.map { it.second })
            guard.state = "alert"
            display.refresh()
            assertEquals(listOf(guard to "alert"), overlay.labels)
        }
    }

    @Test
    fun aSceneChangeAndAnInstanceThatAppearsLaterKeepTheStatesShown() = play(Guard()).use { game ->
        display.show(true)
        entryPoint.instances = listOf(game.kubriko)
        display.refresh()
        game.awaitOverlay()
        game.actorManager.removeAll()
        awaitCondition { game.actorManager.allActors.value.isEmpty() }
        awaitCondition {
            display.refresh()
            game.overlays.singleOrNull()?.isAdded == true
        }
    }

    @Test
    fun hidingTheStatesLeavesNothingInTheGame() = play(Guard()).use { game ->
        entryPoint.instances = listOf(game.kubriko)
        display.show(true)
        game.awaitOverlay()
        assertTrue(display.show(false))
        awaitCondition { game.overlays.isEmpty() }
    }

    @Test
    fun aGameThatDoesNotReportItsInstancesOrDisposedThemIsLeftAlone() {
        entryPoint.instances = null
        assertFalse(display.show(true))
        entryPoint.instances = listOf(play(Guard()).also { it.dispose() }.kubriko)
        assertTrue(display.show(true))
    }

    @Test
    fun aStateIsDrawnAboveItsActorOnly() = play(Guard(state = "guarding"), Guard(x = Float.NaN)).use { game ->
        registerSkiaGraphics()
        game.kubriko.get<ViewportManager>().setHeadlessSize(Size(SIZE.toFloat(), SIZE.toFloat()))
        entryPoint.instances = listOf(game.kubriko)
        display.show(true)
        val overlay = game.awaitOverlay()
        val bitmap = ImageBitmap(SIZE, SIZE)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(SIZE.toFloat(), SIZE.toFloat())) {
            with(overlay) { drawToViewport() }
        }
        val pixels = bitmap.toPixelMap()
        val rows = (0 until SIZE).filter { y -> (0 until SIZE).any { x -> pixels[x, y].alpha > 0f } }
        assertTrue(rows.isNotEmpty(), "Nothing was drawn.")
        assertTrue(rows.last() < SIZE / 2 - 10, "The label reaches into its Actor: $rows")
        assertTrue(rows.first() > SIZE / 2 - 50, "The label is far from its Actor: $rows")
    }

    private companion object {
        const val SIZE = 200
    }
}
