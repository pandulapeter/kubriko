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

import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class MetadataManagerTest {

    private val instance = newManualKubriko()
    private val metadataManager = instance.kubriko.get<MetadataManager>()

    @AfterTest
    fun disposeInstance() = instance.dispose()

    private fun ManualKubriko.pause() = kubriko.get<StateManager>().updateIsRunning(false)

    @Test
    fun totalRuntimeIsTheSumOfTheTickDeltas() {
        instance.tick(16, count = 5)
        instance.tick(20)

        assertEquals(100L, metadataManager.totalRuntimeInMilliseconds)
    }

    @Test
    fun activeRuntimeLeavesOutTheTimeSpentPaused() {
        instance.tick(16, count = 2)
        instance.pause()

        instance.tick(16, count = 3)

        assertEquals(32L, metadataManager.activeRuntimeInMilliseconds)
        assertEquals(80L, metadataManager.totalRuntimeInMilliseconds)
    }

    @Test
    fun fpsReflectsTheTickRate() {
        instance.tick(10, count = 30)

        assertEquals(100f, metadataManager.fps, absoluteTolerance = 1f)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun theCountersCanBeObservedAsSnapshotState() {
        val scheduler = TestCoroutineScheduler()
        val scope = CoroutineScope(StandardTestDispatcher(scheduler))
        val observed = mutableListOf<Long>()
        scope.launch { snapshotFlow { metadataManager.totalRuntimeInMilliseconds }.collect(observed::add) }
        scheduler.runCurrent()

        repeat(2) {
            instance.tick(16)
            Snapshot.sendApplyNotifications()
            scheduler.runCurrent()
        }

        scope.cancel()

        assertEquals(listOf(0L, 16L, 32L), observed)
    }

    @Test
    fun platformIsDesktopOnTheJvm() {
        assertIs<MetadataManager.Platform.Desktop>(metadataManager.platform)
    }
}
