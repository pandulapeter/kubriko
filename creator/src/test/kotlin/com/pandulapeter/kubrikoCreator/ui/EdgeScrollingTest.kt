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

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class EdgeScrollingTest {

    @Test
    fun aListHeldByTheWheelScrollsAtItsEdgeAgainOnceItIsLetGo() = uiTest(width = 200, height = 200) {
        val listState = LazyListState()
        val wheel = CompletableDeferred<Unit>()
        lateinit var scope: CoroutineScope
        var isDragging by mutableStateOf(false)
        showing {
            scope = rememberCoroutineScope()
            LazyColumn(state = listState) { items(400) { Box(Modifier.size(20.dp)) } }
            ScrollingAtEdges(listState, isDragging) { _, maximumStep -> maximumStep }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        scope.launch { listState.scroll(MutatePriority.UserInput) { wheel.await() } }
        isDragging = true
        Snapshot.sendApplyNotifications()
        mainClock.advanceTimeBy(200)
        assertEquals(0, listState.firstVisibleItemIndex)
        wheel.complete(Unit)
        mainClock.advanceTimeBy(1_000)
        assertTrue(listState.firstVisibleItemIndex > 0, "The list scrolls on.")
        isDragging = false
        Snapshot.sendApplyNotifications()
        mainClock.advanceTimeBy(100)
    }
}
