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

import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Overlay
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.newTestKubriko
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.registerSkiaGraphics
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertTrue

/** Single broken values, each with what it must not do to the rest of the scene or to the actor once it is right again. */
class BrokenDrawingInputCasesTest {
    init {
        registerSkiaGraphics()
    }

    private fun measureCulling(visibleOrder: Float, overlayOrder: Float): Double {
        val kubriko = newTestKubriko().first
        val visibleActors = PublishedActors<Visible>().apply { publish(List(50) { TestVisible(0f, 0f, drawingOrder = visibleOrder) }) }
        val overlayActors = PublishedActors<Overlay>().apply { publish(List(5) { TestOverlay(overlayOrder) }) }
        val culler = ActorCuller(
            viewportManager = kubriko.viewportManager,
            metadataManager = kubriko.metadataManager,
            shouldUpdateActorsWhileNotRunning = false,
            farAwayActorSleepMargin = null,
            invisibleActorMinimumRefreshTimeInMillis = 0,
            shouldComposeLayers = true,
            dynamicActors = PublishedActors<Dynamic>(),
            visibleActors = visibleActors,
            overlayActors = overlayActors,
            _visibleActorsWithinViewport = ActorListFlow(persistentListOf()),
            _activeDynamicActors = ActorListFlow(persistentListOf()),
        )
        return measureAllocatedBytesPerRun(warmUpRuns = 3_000, measuredRuns = 500) { culler.refreshAfterUpdate(false, false) }.also { kubriko.dispose() }
    }

    @Test
    fun aNaNDrawingOrderAllocatesNothing() {
        val healthy = measureCulling(0f, 0f)
        val visible = measureCulling(Float.NaN, 0f)
        val overlay = measureCulling(0f, Float.NaN)

        assertTrue(visible <= healthy + 1 && overlay <= healthy + 1, "Per tick: $healthy B healthy, $visible B with a NaN drawingOrder, $overlay B with a NaN overlayDrawingOrder")
    }
}
