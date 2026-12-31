/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoShowcase.implementation

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.shared.StateHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Selects, leaves, and selects entries again at random moments, also before their screen is composed, while it is still fading out, while
 * two windows show it, and while none does, as when Android recreates the Activity.
 * A failure message starts with the seed that reproduces it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ShowcaseEntryHoppingTest {

    private class FakeStateHolder(val entry: ShowcaseEntry, val instance: Kubriko?) : StateHolder {
        override val kubriko: Flow<Kubriko?> = if (instance == null) emptyFlow() else flowOf(instance)
        var isMusicWanted = true
            private set
        var isDisposed = false
            private set

        override fun setMusicWanted(isWanted: Boolean) {
            isMusicWanted = isWanted
        }

        override fun dispose() {
            isDisposed = true
            instance?.dispose()
        }
    }

    /** What [collectKubriko] hands on for the selected entry, composed one [frame] at a time without a window. */
    private class ActiveKubriko(private val testScope: TestScope, session: ShowcaseSession) {
        private val clock = BroadcastFrameClock()
        private val recomposer = Recomposer(testScope.backgroundScope.coroutineContext + clock)
        private val composition = Composition(NoNodes(), recomposer)
        var value: Kubriko? = null
            private set

        init {
            testScope.backgroundScope.launch(clock) { recomposer.runRecomposeAndApplyChanges() }
            composition.setContent { value = session.selectedEntry.value?.let(session::holderFor).collectKubriko() }
            testScope.runCurrent()
        }

        fun frame() {
            Snapshot.sendApplyNotifications()
            testScope.runCurrent()
            clock.sendFrame(0L)
            testScope.runCurrent()
        }

        fun dispose() {
            composition.dispose()
            recomposer.cancel()
        }
    }

    private class NoNodes : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }

    @Test
    fun onlyTheSelectedEntryIsHandedOnAndHeardAndOnlyWhatIsUsedIsKept() = runTest {
        repeat(SEED_COUNT) { seed -> hopBetweenEntries(seed) }
    }

    private fun TestScope.hopBetweenEntries(seed: Int) {
        val random = Random(seed)
        val stateHolders = mutableListOf<FakeStateHolder>()
        val session = ShowcaseSession { entry, _ ->
            FakeStateHolder(entry, if (entry in entriesWithoutKubriko) null else Kubriko.newInstance()).also(stateHolders::add)
        }
        val activeKubriko = ActiveKubriko(this, session)
        val shownScreens = mutableListOf<ShowcaseEntry>()
        fun hideScreen(entry: ShowcaseEntry) {
            shownScreens -= entry
            session.onScreenHidden(entry)
        }

        repeat(STEP_COUNT) { step ->
            val message = "Seed $seed, step $step"
            when (random.nextInt(10)) {
                in 0..2 -> session.selectedEntry.value?.let { entry ->
                    if (shownScreens.count { it == entry } < 2) {
                        shownScreens += entry
                        session.onScreenShown(entry)
                    }
                }
                in 3..4 -> shownScreens.filterNot(session::isSelected).randomOrNull(random)?.let(::hideScreen)
                5 -> shownScreens.shuffled(random).forEach(::hideScreen)
                else -> session.select(selectableEntries.random(random))
            }
            val keptStateHolders = stateHolders.filterNot { it.isDisposed }
            assertEquals(
                expected = (shownScreens + listOfNotNull(session.selectedEntry.value)).distinct().sorted(),
                actual = keptStateHolders.map { it.entry }.sorted(),
                message = "$message: the entries kept",
            )
            val selectedStateHolder = session.selectedEntry.value?.let(session::holderFor) as FakeStateHolder?
            keptStateHolders.forEach { stateHolder ->
                assertEquals(stateHolder === selectedStateHolder, stateHolder.isMusicWanted, "$message: the music")
            }

            val selectedKubriko = selectedStateHolder?.instance
            activeKubriko.frame()
            assertTrue(activeKubriko.value.let { it == null || it === selectedKubriko }, "$message: another entry's instance")
            if (random.nextBoolean()) {
                repeat(2) { activeKubriko.frame() }
                assertSame(selectedKubriko, activeKubriko.value, "$message: the settled instance")
            }
        }

        activeKubriko.dispose()
        session.select(null)
        shownScreens.toList().forEach(::hideScreen)
        assertTrue(stateHolders.all { it.isDisposed }, "Seed $seed: an entry is still kept")
    }

    private companion object {
        const val SEED_COUNT = 20
        const val STEP_COUNT = 100
        val entriesWithoutKubriko = setOf(ShowcaseEntry.LICENSES, ShowcaseEntry.ABOUT)
        val selectableEntries = entriesWithoutKubriko + setOf(null, ShowcaseEntry.WALLBREAKER, ShowcaseEntry.PHYSICS, ShowcaseEntry.AUDIO)
    }
}
