/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.window

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import com.pandulapeter.kubrikoCreator.settings.SavedWindow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class WindowKeeperTest {
    private val screens = listOf(Rectangle(0, 25, 1440, 800))
    private val saves = mutableListOf<SavedWindow>()

    private fun keeper(saved: SavedWindow? = null) = WindowKeeper(saved, screens, saves::add)

    @Test
    fun aMaximizedWindowOpensSoOverItsFloatingBounds() {
        val state = keeper(SavedWindow(100, 60, 1000, 700, isMaximized = true)).state
        assertEquals(WindowPlacement.Maximized, state.placement)
        assertEquals(WindowPosition(100.dp, 60.dp), state.position)
        assertEquals(DpSize(1000.dp, 700.dp), state.size)
    }

    @Test
    fun aDragIsSavedOnceTheWindowRests() = runTest {
        val keeper = keeper(SavedWindow(100, 60, 1000, 700, isMaximized = false))
        backgroundScope.launch { keeper.saveChanges() }
        runCurrent()
        advanceTimeBy(1_000)
        assertEquals(emptyList(), saves, "A window nobody moved has nothing to save.")
        (1..10).forEach { step ->
            keeper.state.position = WindowPosition((100 + step).dp, 60.dp)
            Snapshot.sendApplyNotifications()
            advanceTimeBy(100)
        }
        assertEquals(emptyList(), saves)
        advanceTimeBy(1_000)
        assertEquals(listOf(SavedWindow(110, 60, 1000, 700, isMaximized = false)), saves)
    }

    @Test
    fun quittingSavesAMoveMadeJustBefore() {
        val keeper = keeper(SavedWindow(100, 60, 1000, 700, isMaximized = false))
        keeper.state.size = DpSize(1200.dp, 700.dp)
        keeper.saveNow()
        keeper.saveNow()
        assertEquals(listOf(SavedWindow(100, 60, 1200, 700, isMaximized = false)), saves)
    }

    @Test
    fun aMinimizedWindowKeepsWhatWasSaved() {
        val keeper = keeper(SavedWindow(100, 60, 1000, 700, isMaximized = false))
        keeper.state.isMinimized = true
        keeper.state.position = WindowPosition((-32_000).dp, (-32_000).dp)
        keeper.saveNow()
        assertEquals(emptyList(), saves)
    }
}
