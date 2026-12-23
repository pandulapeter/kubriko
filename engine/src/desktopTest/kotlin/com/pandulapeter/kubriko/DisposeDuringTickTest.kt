/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.testFixtures.CountingActor
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import kotlinx.coroutines.isActive
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DisposeDuringTickTest {

    private class CountingManager : Manager() {
        var updates = 0

        override fun onUpdate(deltaTimeInMilliseconds: Int) {
            updates++
        }
    }

    private class DisposingManager : Manager() {
        var isArmed = false
        private lateinit var kubriko: Kubriko

        override fun onInitialize(kubriko: Kubriko) {
            this.kubriko = kubriko
        }

        override fun onUpdate(deltaTimeInMilliseconds: Int) {
            if (isArmed) kubriko.dispose()
        }
    }

    private class DisposingActor : Actor, Dynamic {
        private lateinit var kubriko: Kubriko

        override fun onAdded(kubriko: Kubriko) {
            this.kubriko = kubriko
        }

        override fun update(deltaTimeInMilliseconds: Int) = kubriko.dispose()
    }

    @Test
    fun disposingFromUpdateEndsTheTick() {
        val countingManager = CountingManager()
        val (kubriko, tickSource) = newTestKubriko(countingManager)
        kubriko.actorManager.add(DisposingActor(), CountingActor())
        kubriko.actorManager.awaitProcessed()
        val updatesBefore = countingManager.updates
        tickSource.tick(16)
        assertEquals(updatesBefore, countingManager.updates)
        tickSource.tick(16)
        assertEquals(updatesBefore, countingManager.updates)
    }

    @Test
    fun disposingFromAManagerEndsTheTick() {
        val disposingManager = DisposingManager()
        val countingManager = CountingManager()
        val tickSource = TickSource.manual()
        val kubriko = Kubriko.newInstance(
            disposingManager,
            ActorManager.newInstance(shouldPutFarAwayActorsToSleep = false),
            countingManager,
            tickSource = tickSource,
        ) as KubrikoImpl
        tickSource.start()
        val actor = CountingActor()
        kubriko.actorManager.add(actor)
        kubriko.actorManager.awaitProcessed()
        disposingManager.isArmed = true
        tickSource.tick(16)
        assertEquals(0, countingManager.updates)
        assertEquals(0, actor.updates.get())
        tickSource.tick(16)
        assertEquals(0, countingManager.updates)
    }

    /** Waits in its update, and then fails as one does whose state is gone. */
    private class BlockingManager : Manager() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)

        override fun onUpdate(deltaTimeInMilliseconds: Int) {
            entered.countDown()
            release.await(5, TimeUnit.SECONDS)
            throw IndexOutOfBoundsException()
        }
    }

    @Test
    fun aTickCutShortByTheDisposalOnAnotherThreadDoesNotFail() {
        val blockingManager = BlockingManager()
        val (kubriko, tickSource) = newTestKubriko(blockingManager)
        var failure: Throwable? = null
        val ticking = thread {
            failure = runCatching { tickSource.tick(16) }.exceptionOrNull()
        }
        assertTrue(blockingManager.entered.await(5, TimeUnit.SECONDS))

        kubriko.dispose()
        blockingManager.release.countDown()
        ticking.join()

        assertNull(failure)
    }

    /** Waits as it is initialized. */
    private class SlowlyInitializedManager : Manager() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val events = Collections.synchronizedList(mutableListOf<String>())

        override fun onInitialize(kubriko: Kubriko) {
            entered.countDown()
            release.await(5, TimeUnit.SECONDS)
            events += "initialized"
        }

        override fun onDispose() {
            events += "disposed"
        }
    }

    private class LifecycleManager : Manager() {
        var initialized = 0
        var disposed = 0

        override fun onInitialize(kubriko: Kubriko) {
            initialized++
        }

        override fun onDispose() {
            disposed++
        }
    }

    @Test
    fun noManagerOutlivesADisposalDuringTheStart() {
        val slowManager = SlowlyInitializedManager()
        val lifecycleManager = LifecycleManager()
        val tickSource = TickSource.manual()
        val kubriko = Kubriko.newInstance(slowManager, lifecycleManager, tickSource = tickSource)
        val starting = thread { tickSource.start() }
        assertTrue(slowManager.entered.await(5, TimeUnit.SECONDS))

        kubriko.dispose()
        slowManager.release.countDown()
        starting.join()

        assertEquals(lifecycleManager.initialized, lifecycleManager.disposed)
        assertEquals(listOf("initialized", "disposed"), slowManager.events.toList())
    }

    private class FailingManager : Manager() {
        override fun onDispose() = error("Can't be disposed.")
    }

    @Test
    fun aManagerThatFailsToBeDisposedKeepsNothingElseAlive() {
        val lifecycleManager = LifecycleManager()
        val tickSource = TickSource.manual()
        val kubriko = Kubriko.newInstance(FailingManager(), lifecycleManager, tickSource = tickSource)
        tickSource.start()

        assertFailsWith<IllegalStateException> { kubriko.dispose() }

        assertEquals(1, lifecycleManager.disposed)
        assertFalse((kubriko as KubrikoImpl).isActive)
        kubriko.dispose()
        assertEquals(1, lifecycleManager.disposed)
    }
}
