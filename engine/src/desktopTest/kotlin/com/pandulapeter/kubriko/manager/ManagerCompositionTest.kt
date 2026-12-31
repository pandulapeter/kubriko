/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

class ManagerCompositionTest {

    @Test
    fun aManagerIsOnlyComposedOnceItsInitializationIsOverOnAnotherThread() {
        val manager = SlowManager()
        val tickSource = TickSource.manual()
        val kubriko = Kubriko.newInstance(manager, tickSource = tickSource)
        val scene = ImageComposeScene(width = 100, height = 100, coroutineContext = Dispatchers.Unconfined) { KubrikoViewport(kubriko = kubriko) }
        try {
            var frame = 0L
            fun render() = scene.render(frame++ * 16_000_000L).close()
            val starting = thread { tickSource.start() }
            manager.isInitializing.await()
            repeat(3) { render() }
            manager.mayFinish.countDown()
            starting.join()
            awaitCondition {
                render()
                manager.composedStates.isNotEmpty()
            }

            assertEquals(setOf("initialized"), manager.composedStates)
        } finally {
            manager.mayFinish.countDown()
            scene.close()
            kubriko.dispose()
        }
    }

    private class SlowManager : Manager() {
        val isInitializing = CountDownLatch(1)
        val mayFinish = CountDownLatch(1)
        val composedStates = mutableSetOf<String>()

        @Volatile
        private var state = "initializing"

        override fun onInitialize(kubriko: Kubriko) {
            isInitializing.countDown()
            mayFinish.await()
            state = "initialized"
        }

        @Composable
        override fun Composable(windowInsets: WindowInsets) {
            composedStates += state
        }
    }
}
