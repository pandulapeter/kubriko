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
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.MetadataManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertTrue

class FocusLostBetweenFramesTest {

    private class Window : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    /** With frames while unfocused, as iOS delivers them on the way to the background and back, and without any. */
    @Test
    fun theTimeAwayIsNoGameTimeWhenFramesComeMeanwhile() = assertPaused(gameTimeWithTimeAway(framesWhileUnfocused = 1))

    @Test
    fun theTimeAwayIsNoGameTimeWhenNoFrameComesMeanwhile() = assertPaused(gameTimeWithTimeAway(framesWhileUnfocused = 0))

    @Test
    fun theTimeAwayIsPlayedByAGameThatDoesNotPauseOnFocusLoss() {
        val gameTime = gameTimeWithTimeAway(framesWhileUnfocused = 0, tickSource = TickSource.viewportFrames(shouldPauseOnFocusLoss = false))
        assertTrue(gameTime >= TIME_AWAY, "$gameTime ms of game time")
    }

    private fun assertPaused(gameTime: Long) = assertTrue(gameTime <= 64, "$gameTime ms of game time, most of them while unfocused")

    private fun gameTimeWithTimeAway(framesWhileUnfocused: Int, tickSource: TickSource = TickSource.viewportFrames()): Long {
        val kubriko = Kubriko.newInstance(tickSource = tickSource)
        val window = Window()
        val scene = ImageComposeScene(width = 200, height = 200) {
            CompositionLocalProvider(LocalLifecycleOwner provides window) {
                Box(Modifier.size(100.dp)) { KubrikoViewport(kubriko = kubriko) }
            }
        }
        try {
            var time = 0L
            fun render(milliseconds: Long) {
                time += milliseconds
                scene.render(time * 1_000_000L).close()
            }
            val metadata = kubriko.get<MetadataManager>()
            val isFocused = kubriko.get<StateManager>().isFocused
            awaitCondition {
                render(16)
                metadata.totalRuntimeInMilliseconds > 100L
            }
            val before = metadata.totalRuntimeInMilliseconds
            window.lifecycle.currentState = Lifecycle.State.STARTED
            awaitCondition { !isFocused.value }
            // In a game the frames come on the main thread, where the instance has heard of the loss by the next one: the event that
            // publishes it ends first, and then comes the one it queued.
            repeat(2) { SwingUtilities.invokeAndWait {} }
            repeat(framesWhileUnfocused) { render(16) }
            window.lifecycle.currentState = Lifecycle.State.RESUMED
            awaitCondition { isFocused.value }
            render(TIME_AWAY)
            repeat(3) { render(16) }
            return metadata.totalRuntimeInMilliseconds - before
        } finally {
            scene.close()
            kubriko.dispose()
        }
    }

    private companion object {
        const val TIME_AWAY = 1_500L
    }
}
