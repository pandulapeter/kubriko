/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.helpers.extensions.get
import kotlin.test.Test
import kotlin.test.assertEquals

class ManagerDisposalTest {

    /** Writes down what happens to it, and does [onInitialized] and [onDisposed] on top. */
    private open class RecordingManager(
        private val onInitialized: (Kubriko) -> Unit = {},
        private val onDisposed: () -> Unit = {},
    ) : Manager() {
        val events = mutableListOf<String>()

        override fun onInitialize(kubriko: Kubriko) {
            events += "initializing"
            onInitialized(kubriko)
            events += "initialized"
        }

        override fun onUpdate(deltaTimeInMilliseconds: Int) {
            events += "updated"
        }

        override fun onDispose() {
            events += "disposed"
            onDisposed()
        }
    }

    private class OtherManager : Manager() {
        var initializationCount = 0

        override fun onInitialize(kubriko: Kubriko) {
            initializationCount++
        }
    }

    /** Has a property that needs its instance once it is initialized. */
    private class LazyManager : RecordingManager(onInitialized = { it.dispose() }) {
        private lateinit var kubriko: Kubriko
        val stateManager by autoInitializingLazy { kubriko.get<StateManager>() }

        override fun onInitialize(kubriko: Kubriko) {
            this.kubriko = kubriko
            super.onInitialize(kubriko)
        }
    }

    @Test
    fun aManagerThatDisposesItsInstanceWhileInitializedIsDisposedAfterwards() {
        val manager = RecordingManager(onInitialized = { it.dispose() })
        val laterManager = OtherManager()
        val tickSource = TickSource.manual()
        Kubriko.newInstance(manager, laterManager, tickSource = tickSource)

        tickSource.start()

        assertEquals(listOf("initializing", "initialized", "disposed"), manager.events)
        assertEquals(0, laterManager.initializationCount)
    }

    @Test
    fun thePropertiesOfOneDisposedWhileInitializedDoNotFailTheStart() {
        val manager = LazyManager()
        val tickSource = TickSource.manual()
        Kubriko.newInstance(manager, tickSource = tickSource)

        tickSource.start()

        assertEquals(listOf("initializing", "initialized", "disposed"), manager.events)
    }

    @Test
    fun aManagerThatDisposesItsInstanceWhileDisposedIsDisposedOnce() {
        lateinit var kubriko: Kubriko
        val manager = RecordingManager(onDisposed = { kubriko.dispose() })
        val tickSource = TickSource.manual()
        kubriko = Kubriko.newInstance(manager, tickSource = tickSource)
        tickSource.start()

        kubriko.dispose()

        assertEquals(1, manager.events.count { it == "disposed" })
    }

    @Test
    fun aSharedManagerIsInitializedOnceAndDisposedWithTheFirstInstance() {
        val manager = RecordingManager()
        val tickSources = List(2) { TickSource.manual() }
        val instances = tickSources.map { Kubriko.newInstance(manager, tickSource = it) }
        tickSources.forEach { it.start() }
        assertEquals(listOf("initializing", "initialized"), manager.events)

        instances[0].dispose()
        tickSources[1].tick(16)
        instances[1].dispose()

        assertEquals(listOf("initializing", "initialized", "disposed"), manager.events)
    }
}
