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

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.actor.traits.Unique
import com.pandulapeter.kubriko.testFixtures.Blocker
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ActorManagerTypedListTest {

    private val instance = newManualKubriko(shouldStart = false)
    private val actorManager = instance.actorManager

    @AfterTest
    fun disposeInstance() = instance.dispose()

    /** An interface of the game's own, unrelated to [Actor]. */
    private interface Marked

    private class MarkedActor : Actor, Marked

    private class PlainActor : Actor

    private class MarkedUnique : Actor, Marked, Unique

    private class ActorGroup(override val actors: List<Actor>) : Actor, Group

    private fun start() {
        instance.tickSource.start()
        actorManager.awaitProcessed()
    }

    /** Holds the processor back while [issue] runs, so that everything it issues is applied as one batch. */
    private fun inOneBatch(issue: () -> Unit) {
        val blocker = Blocker()
        actorManager.add(blocker)
        assertTrue(blocker.entered.await(5, TimeUnit.SECONDS), "The blocker never ran.")
        issue()
        blocker.release.countDown()
        actorManager.awaitProcessed()
    }

    private fun addAndAwait(vararg actors: Actor) {
        actorManager.add(*actors)
        actorManager.awaitProcessed()
    }

    private fun assertMatchesAFilter() =
        assertEquals<List<Any>>(actorManager.allActors.value.filterIsInstance<Marked>(), actorManager.actorsOfType<Marked>().value)

    @Test
    fun theSameTypeIsServedByTheSameFlow() {
        assertSame(actorManager.actorsOfType<Marked>(), actorManager.actorsOfType(Marked::class))
    }

    @Test
    fun aTypeAskedForBeforeTheStartSeesTheInitialActors() {
        val marked = MarkedActor()
        val flow = actorManager.actorsOfType<Marked>()
        actorManager.add(PlainActor(), marked)
        assertTrue(flow.value.isEmpty())

        instance.tickSource.start()

        assertEquals(listOf<Marked>(marked), flow.value)
    }

    @Test
    fun aTypeAskedForLaterStartsFromTheScene() {
        start()
        val marked = MarkedActor()
        addAndAwait(PlainActor(), marked)

        assertEquals(listOf<Marked>(marked), actorManager.actorsOfType<Marked>().value)
    }

    @Test
    fun aTypeAskedForWhileABatchIsAppliedCatchesUp() {
        start()
        val first = MarkedActor()
        val second = MarkedActor()
        addAndAwait(first)

        inOneBatch {
            actorManager.add(second)
            assertEquals(listOf<Marked>(first), actorManager.actorsOfType<Marked>().value)
            actorManager.remove(first)
        }

        assertEquals(listOf<Marked>(second), actorManager.actorsOfType<Marked>().value)
    }

    @Test
    fun changesOfOtherTypesDoNotEmit() {
        start()
        val plain = PlainActor()
        addAndAwait(MarkedActor(), plain)
        val before = actorManager.actorsOfType<Marked>().value

        addAndAwait(PlainActor())
        actorManager.remove(plain)
        actorManager.awaitProcessed()

        assertSame(before, actorManager.actorsOfType<Marked>().value)
    }

    @Test
    fun anActorRemovedAndAddedBackInOneBatchMovesToTheEnd() {
        start()
        val moved = MarkedActor()
        val other = MarkedActor()
        addAndAwait(moved, other)
        val flow = actorManager.actorsOfType<Marked>()

        inOneBatch {
            actorManager.remove(moved)
            actorManager.add(moved)
        }

        assertEquals(listOf<Marked>(other, moved), flow.value)
    }

    @Test
    fun anActorAddedAndRemovedInOneBatchIsNotListed() {
        start()
        val flow = actorManager.actorsOfType<Marked>()
        val marked = MarkedActor()

        inOneBatch {
            actorManager.add(marked)
            actorManager.remove(marked)
        }

        assertTrue(flow.value.isEmpty())
    }

    @Test
    fun anActorAddedRemovedAndAddedAgainInOneBatchComesLast() {
        start()
        val flow = actorManager.actorsOfType<Marked>()
        val first = MarkedActor()
        val second = MarkedActor()

        inOneBatch {
            actorManager.add(first, second)
            actorManager.remove(first)
            actorManager.add(first)
        }

        assertEquals(listOf<Marked>(second, first), flow.value)
    }

    @Test
    fun groupMembersAndEvictedUniquesAreFollowed() {
        start()
        val flow = actorManager.actorsOfType<Marked>()
        val member = MarkedActor()
        val firstUnique = MarkedUnique()
        val secondUnique = MarkedUnique()

        addAndAwait(ActorGroup(listOf(member, PlainActor())), firstUnique)
        assertEquals(listOf<Marked>(member, firstUnique), flow.value)
        addAndAwait(secondUnique)

        assertEquals(listOf<Marked>(member, secondUnique), flow.value)
    }

    @Test
    fun theListMatchesAFilterThroughRandomChurn() {
        start()
        val random = Random(1)
        val pool = List(60) { if (it % 3 == 0) PlainActor() else MarkedActor() } + List(4) { MarkedUnique() }
        actorManager.actorsOfType<Marked>()
        repeat(200) {
            inOneBatch {
                repeat(1 + random.nextInt(8)) {
                    val actors = List(1 + random.nextInt(4)) { pool.random(random) }
                    when (random.nextInt(20)) {
                        0 -> actorManager.removeAll()
                        in 1..10 -> actorManager.add(actors)
                        else -> actorManager.remove(actors)
                    }
                }
            }
            assertMatchesAFilter()
        }
    }
}
