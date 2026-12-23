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

import com.pandulapeter.kubriko.testFixtures.CountingActor
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.testFixtures.recordingUncaughtExceptions
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class KubrikoDisposeActorsTest {

    private val instance = newManualKubriko()

    @AfterTest
    fun disposeInstance() = instance.dispose()

    @Test
    fun disposeReachesLiveActorsWithoutRemovingThem() {
        val actors = List(10) { CountingActor() }
        instance.actorManager.add(actors)
        instance.actorManager.awaitProcessed()

        instance.dispose()

        actors.forEach {
            assertEquals(1, it.disposed.get())
            assertEquals(0, it.removed.get())
        }
    }

    @Test
    fun actorRemovedEarlierIsNotDisposedAgain() {
        val actor = CountingActor()
        instance.actorManager.add(actor)
        instance.actorManager.awaitProcessed()
        instance.actorManager.remove(actor)
        instance.actorManager.awaitProcessed()

        instance.dispose()

        assertEquals(1, actor.disposed.get())
    }

    @Test
    fun disposeRunsOnTheDisposingThread() {
        val actor = CountingActor()
        instance.actorManager.add(actor)
        instance.actorManager.awaitProcessed()

        val disposingThread = thread { instance.dispose() }
        disposingThread.join()

        assertSame(disposingThread, actor.disposeThread.get())
    }

    @Test
    fun throwingDisposeDoesNotStopTheOthers() {
        val thrower = CountingActor(disposeAction = { throw IllegalStateException("dispose failed") })
        val others = List(3) { CountingActor() }
        instance.actorManager.add(listOf(thrower) + others)
        instance.actorManager.awaitProcessed()

        instance.dispose()

        others.forEach { assertEquals(1, it.disposed.get()) }
    }

    /** Disposes the instance while the processor waits in a callback, between [entered] and [release], and waits until [after] is released. */
    private fun disposeMeanwhile(entered: CountDownLatch, release: CountDownLatch, after: CountingActor) {
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        instance.dispose()
        release.countDown()
        awaitCondition { after.disposed.get() > 0 }
        // Long enough for a second call to show.
        Thread.sleep(50)
    }

    @Test
    fun anActorBeingAddedDuringTheDisposalIsReleased() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val present = CountingActor()
        instance.actorManager.add(present)
        instance.actorManager.awaitProcessed()
        val blocking = CountingActor(onAddedAction = {
            entered.countDown()
            release.await(5, TimeUnit.SECONDS)
        })
        val later = CountingActor()
        instance.actorManager.add(blocking, later)

        disposeMeanwhile(entered, release, after = blocking)

        assertEquals(1, blocking.disposed.get())
        assertEquals(1, present.disposed.get())
        assertEquals(0, later.added.get())
        assertEquals(0, later.disposed.get())
    }

    @Test
    fun anActorBeingRemovedDuringTheDisposalIsReleased() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val blocking = CountingActor(onRemovedAction = {
            entered.countDown()
            release.await(5, TimeUnit.SECONDS)
        })
        val removed = CountingActor()
        instance.actorManager.add(blocking, removed)
        instance.actorManager.awaitProcessed()
        instance.actorManager.remove(removed, blocking)

        disposeMeanwhile(entered, release, after = removed)

        assertEquals(1, blocking.disposed.get())
        assertEquals(1, removed.disposed.get())
        assertEquals(0, removed.removed.get())
    }

    @Test
    fun aCallbackThatIsCancelledDoesNotEndTheProcessing() = recordingUncaughtExceptions { recorded ->
        instance.actorManager.add(CountingActor(onAddedAction = { throw CancellationException("Too long") }))
        val next = CountingActor()

        instance.actorManager.awaitProcessed()
        instance.actorManager.add(next)
        instance.actorManager.awaitProcessed()

        assertEquals(1, next.added.get())
        awaitCondition { recorded.isNotEmpty() }
    }
}
