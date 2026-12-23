/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.persistence

import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PersistenceManagerStorageTest {

    private val dispatcher = QueuedDispatcher()
    private val persistenceManager = PersistenceManagerImpl(
        fileName = "kubrikoPersistenceStorageTest",
        isLoggingEnabled = false,
        instanceNameForLogging = null,
        dispatcher = dispatcher,
    )
    private val kubriko: ManualKubriko = newManualKubriko(persistenceManager)

    @AfterTest
    fun tearDown() = kubriko.dispose()

    @Test
    fun changesAreStoredWhileTheInstanceLives() {
        val store = InMemoryKeyValuePersistenceManager()
        val score = persistenceManager.int("score", 0)
        persistenceManager.connect(store)
        dispatcher.runAll()

        score.value = 5
        dispatcher.runAll()

        assertEquals(5, store.getInt("score", 0))
    }

    @Test
    fun valueSetRightBeforeDisposalIsStored() {
        val store = InMemoryKeyValuePersistenceManager()
        val score = persistenceManager.int("score", 0)
        persistenceManager.connect(store)
        dispatcher.runAll()

        score.value = 5
        kubriko.dispose()

        assertEquals(5, store.getInt("score", 0))
    }

    @Test
    fun disposalBeforeAValueIsLoadedLeavesTheStoredOneAlone() {
        val store = InMemoryKeyValuePersistenceManager().apply { putInt("score", 3) }
        persistenceManager.int("score", 0)
        persistenceManager.connect(store)

        kubriko.dispose()

        assertEquals(3, store.getInt("score", 0))
    }

    @Test
    fun disposalDoesNotStoreWhatHasNotChanged() {
        val store = InMemoryKeyValuePersistenceManager()
        persistenceManager.int("score", 0)
        persistenceManager.connect(store)
        dispatcher.runAll()
        store.putInt("score", 7)

        kubriko.dispose()

        assertEquals(7, store.getInt("score", 0))
    }

    @Test
    fun valuesRegisteredWhileTheOthersAreLoadedAreLoadedToo() {
        var isLateValueRegistered = false
        val store = InMemoryKeyValuePersistenceManager(
            onGet = {
                if (!isLateValueRegistered) {
                    isLateValueRegistered = true
                    persistenceManager.int("late", 0)
                }
            },
        ).apply {
            putInt("first", 1)
            putInt("second", 2)
            putInt("late", 3)
        }
        val first = persistenceManager.int("first", 0)
        val second = persistenceManager.int("second", 0)

        persistenceManager.connect(store)
        dispatcher.runAll()

        assertEquals(listOf(1, 2, 3), listOf(first.value, second.value, persistenceManager.int("late", 0).value))
    }

    @Test
    fun valueRegisteredBeforeTheOthersAreLoadedIsLoadedOnlyOnce() {
        val store = InMemoryKeyValuePersistenceManager().apply { putInt("score", 3) }
        persistenceManager.connect(store)
        val score = persistenceManager.int("score", 0)
        dispatcher.runNext()
        assertEquals(3, score.value)

        score.value = 9
        dispatcher.runAll()

        assertEquals(9, score.value)
        assertEquals(9, store.getInt("score", 0))
    }

    /** Runs what is dispatched to it only when told to, on the calling thread. Everything in this test happens on one thread. */
    private class QueuedDispatcher : CoroutineDispatcher() {
        private val tasks = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            tasks.addLast(block)
        }

        fun runNext() = tasks.removeFirst().run()

        fun runAll() {
            while (tasks.isNotEmpty()) runNext()
        }
    }
}
