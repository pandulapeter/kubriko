/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.performance

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.body.PointBody
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.testFixtures.InterpretedAllocation
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.measureInterpretedAllocatedBytes
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Holds a tick to what its bytecode allocates ([measureInterpretedAllocatedBytes]), so that no allocation of the tick
 * hides behind the JIT. All a tick may allocate is a boxed `Long` for each of `MetadataManager`'s two runtime counters,
 * whose public `StateFlow`s need one per value.
 */
class InterpretedTickAllocationTest {

    @Test
    fun aTickThatCullsAllocatesOnlyTheRuntimeCounters() {
        val tickBytes = measureInterpretedAllocatedBytes(CullingTick::class)
        val counterBytes = measureInterpretedAllocatedBytes(RuntimeCounters::class)
        assertTrue(tickBytes <= counterBytes, "A tick allocates $tickBytes bytes, publishing the runtime counters $counterBytes.")
    }

    /**
     * Visible and Dynamic actors, near and far, on frames long enough that every tick culls both sets.
     */
    object CullingTick : InterpretedAllocation {
        override fun measure(): Double {
            val tickSource = TickSource.manual()
            val kubriko = Kubriko.newInstance(tickSource = tickSource)
            kubriko.get<ViewportManager>().setHeadlessSize(Size(1920f, 1080f))
            val faraway = SceneOffset(100_000f.sceneUnit, 0f.sceneUnit)
            kubriko.get<ActorManager>().add(
                StillVisible(SceneOffset.Zero),
                StillDynamic(SceneOffset.Zero),
                StillVisible(faraway),
                StillDynamic(faraway),
            )
            tickSource.start()
            kubriko.get<ActorManager>().awaitProcessed()
            return measureAllocatedBytesPerRun(warmUpRuns = RUNS, measuredRuns = RUNS) { tickSource.tick(FRAME_IN_MILLISECONDS) }
        }
    }

    /**
     * What publishing two `Long` counters costs per tick.
     */
    object RuntimeCounters : InterpretedAllocation {
        override fun measure(): Double {
            val firstCounter = MutableStateFlow(0L)
            val secondCounter = MutableStateFlow(0L)
            return measureAllocatedBytesPerRun(warmUpRuns = RUNS, measuredRuns = RUNS) {
                firstCounter.value += FRAME_IN_MILLISECONDS
                secondCounter.value += FRAME_IN_MILLISECONDS
            }
        }
    }

    private class StillVisible(position: SceneOffset) : Actor, Visible, Dynamic {
        override val body = BoxBody(initialPosition = position, initialSize = SceneSize(10f.sceneUnit, 10f.sceneUnit))

        override fun update(deltaTimeInMilliseconds: Int) = Unit

        override fun DrawScope.draw() = Unit
    }

    private class StillDynamic(position: SceneOffset) : Actor, Dynamic, Positionable {
        override val body = PointBody(initialPosition = position)

        override fun update(deltaTimeInMilliseconds: Int) = Unit
    }

    private companion object {
        const val FRAME_IN_MILLISECONDS = 250
        const val RUNS = 2_000
    }
}
