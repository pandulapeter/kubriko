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

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoImpl
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.actor.traits.Identifiable
import com.pandulapeter.kubriko.actor.traits.Unique
import com.pandulapeter.kubriko.testFixtures.Blocker
import com.pandulapeter.kubriko.testFixtures.CountingActor
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ActorManagerMembershipTest {

    private val instance = newManualKubriko()
    private val actorManager = instance.actorManager

    @AfterTest
    fun disposeInstance() = instance.dispose()

    private class UniqueActor : CountingActor(), Unique

    private class OtherUniqueActor : CountingActor(), Unique

    private class NamedActor(override var name: String?) : CountingActor(), Identifiable

    private class EqualUniqueActor : CountingActor(), Unique {
        override fun equals(other: Any?) = other is EqualUniqueActor

        override fun hashCode() = 1
    }

    private class EqualActor(val key: Int) : CountingActor() {
        override fun equals(other: Any?) = other is EqualActor && other.key == key

        override fun hashCode() = key
    }

    private fun addAndAwait(vararg actors: Actor) {
        actorManager.add(*actors)
        actorManager.awaitProcessed()
    }

    @Test
    fun addingAnActorAlreadyInTheSceneHasNoEffect() {
        val actor = CountingActor()
        addAndAwait(actor)

        actorManager.add(actor)
        addAndAwait(actor, actor)
        instance.tick()

        assertEquals(1, actorManager.allActors.value.count { it === actor })
        assertEquals(1, actor.added.get())
        assertEquals(1, actor.updates.get())
    }

    @Test
    fun membershipCarriesOverFromOneBatchToTheNext() {
        val kept = CountingActor()
        val removed = CountingActor()
        addAndAwait(kept, removed)

        actorManager.remove(removed)
        actorManager.awaitProcessed()
        addAndAwait(kept)
        addAndAwait(removed)
        addAndAwait(removed)
        actorManager.remove(kept)
        actorManager.awaitProcessed()
        actorManager.remove(kept)
        actorManager.awaitProcessed()

        assertEquals(listOf<Actor>(removed), actorManager.allActors.value)
        assertEquals(1, kept.added.get())
        assertEquals(1, kept.removed.get())
        assertEquals(2, removed.added.get())
        assertEquals(1, removed.removed.get())
    }

    @Test
    fun actorAddedSeveralTimesIsRemovedWithOneCall() {
        val actor = CountingActor()
        addAndAwait(actor, actor)

        actorManager.remove(actor)
        actorManager.awaitProcessed()

        assertFalse(actor in actorManager.allActors.value)
        assertEquals(1, actor.removed.get())
    }

    @Test
    fun actorEqualToOneInTheSceneIsTreatedAsAlreadyPresent() {
        val original = EqualActor(key = 1)
        val equal = EqualActor(key = 1)
        addAndAwait(original)

        addAndAwait(equal)

        assertEquals(1, actorManager.allActors.value.size)
        assertEquals(0, equal.added.get())
    }

    @Test
    fun removingAnEqualActorIsTheRemovalOfTheOneInTheScene() {
        val original = EqualActor(key = 1)
        val equal = EqualActor(key = 1)
        addAndAwait(original)

        actorManager.remove(equal)
        actorManager.awaitProcessed()

        assertTrue(actorManager.allActors.value.isEmpty())
        assertEquals(1, original.removed.get())
        assertEquals(0, equal.removed.get())
    }

    @Test
    fun removeAllRemovesEveryActorWithItsCallbacks() {
        val actors = List(3) { CountingActor() }
        addAndAwait(*actors.toTypedArray())

        actorManager.removeAll()
        actorManager.awaitProcessed()

        assertTrue(actorManager.allActors.value.isEmpty())
        actors.forEach {
            assertEquals(1, it.disposed.get())
            assertEquals(1, it.removed.get())
        }
    }

    @Test
    fun addingASecondUniqueOfTheSameTypeReplacesTheFirst() {
        val first = UniqueActor()
        val second = UniqueActor()
        addAndAwait(first)

        addAndAwait(second)

        assertTrue(second in actorManager.allActors.value)
        assertFalse(first in actorManager.allActors.value)
        assertEquals(1, first.removed.get())
        assertEquals(1, second.added.get())
    }

    @Test
    fun reAddingTheUniqueAlreadyInTheSceneHasNoEffect() {
        val unique = UniqueActor()
        addAndAwait(unique)

        addAndAwait(unique)

        assertTrue(unique in actorManager.allActors.value)
        assertEquals(1, unique.added.get())
        assertEquals(0, unique.removed.get())
    }

    @Test
    fun uniquesOfDifferentTypesCoexist() {
        val unique = UniqueActor()
        val otherUnique = OtherUniqueActor()

        addAndAwait(unique, otherUnique)

        assertTrue(unique in actorManager.allActors.value)
        assertTrue(otherUnique in actorManager.allActors.value)
    }

    @Test
    fun unnamedIdentifiableActorsGetDistinctNamesWhenAdded() {
        val first = NamedActor(name = null)
        val second = NamedActor(name = null)

        addAndAwait(first, second)

        assertNotNull(first.name)
        assertNotNull(second.name)
        assertNotEquals(first.name, second.name)
    }

    @Test
    fun namedIdentifiableActorsKeepTheirNamesEvenWhenTheyClash() {
        val first = NamedActor(name = "player")
        val second = NamedActor(name = "player")

        addAndAwait(first, second)

        assertEquals("player", first.name)
        assertEquals("player", second.name)
        assertTrue(first in actorManager.allActors.value)
        assertTrue(second in actorManager.allActors.value)
    }

    /** Holds the processor back while [issue] runs, so that everything it issues is applied as one batch. */
    private fun inOneBatch(issue: () -> Unit) {
        val blocker = Blocker()
        actorManager.add(blocker)
        assertTrue(blocker.entered.await(5, TimeUnit.SECONDS), "The blocker never ran.")
        issue()
        actorManager.remove(blocker)
        blocker.release.countDown()
        actorManager.awaitProcessed()
    }

    @Test
    fun singleRemovalsInOneBatchMatchABulkRemoval() {
        fun removedOrder(remove: (List<Actor>) -> Unit): Pair<List<Int>, List<Int>> {
            val removedIndices = mutableListOf<Int>()
            val actors = List(20) { index -> CountingActor(onRemovedAction = { removedIndices += index }) }
            addAndAwait(*actors.toTypedArray())
            inOneBatch { remove(actors.filterIndexed { index, _ -> index % 3 == 0 }) }
            val remaining = actorManager.allActors.value.map { actors.indexOf(it) }
            val order = removedIndices.toList()
            actorManager.removeAll()
            actorManager.awaitProcessed()
            return remaining to order
        }

        val (remainingAfterSingle, singleOrder) = removedOrder { actors -> actors.forEach { actorManager.remove(it) } }
        val (remainingAfterBulk, bulkOrder) = removedOrder { actors -> actorManager.remove(actors.asReversed()) }

        assertEquals((0 until 20).filter { it % 3 != 0 }, remainingAfterSingle)
        assertEquals(remainingAfterBulk, remainingAfterSingle)
        assertEquals(bulkOrder, singleOrder)
    }

    @Test
    fun removalsAndAdditionsCanAlternateInOneBatch() {
        val old = List(3) { CountingActor() }
        val new = List(2) { CountingActor() }
        addAndAwait(*old.toTypedArray())

        inOneBatch {
            actorManager.remove(old[0])
            actorManager.add(new[0])
            actorManager.remove(old[1])
            actorManager.add(new[1])
        }

        assertEquals(listOf<Actor>(old[2], new[0], new[1]), actorManager.allActors.value)
        assertEquals(listOf(1, 1, 0), old.map { it.removed.get() })
        assertEquals(listOf(1, 1), new.map { it.added.get() })
    }

    @Test
    fun anActorRemovedAndAddedBackInOneBatchMovesToTheEndWithoutCallbacks() {
        val moved = CountingActor()
        val other = CountingActor()
        addAndAwait(moved, other)

        inOneBatch {
            actorManager.remove(moved)
            actorManager.add(moved)
        }

        assertEquals(listOf<Actor>(other, moved), actorManager.allActors.value)
        assertEquals(1, moved.added.get())
        assertEquals(0, moved.removed.get())
    }

    @Test
    fun anActorReplacedByAnEqualOneInOneBatchIsRemovedAndTheOtherAdded() {
        val original = EqualActor(key = 1)
        val equal = EqualActor(key = 1)
        val other = CountingActor()
        addAndAwait(original, other)

        inOneBatch {
            actorManager.remove(original)
            actorManager.add(equal)
        }

        assertEquals(2, actorManager.allActors.value.size)
        assertSame(other, actorManager.allActors.value[0])
        assertSame(equal, actorManager.allActors.value[1])
        assertEquals(1, original.removed.get())
        assertEquals(1, equal.added.get())
        assertEquals(0, equal.removed.get())
    }

    @Test
    fun aUniqueActorReplacedByAnEqualOneIsRemovedAndTheOtherAdded() {
        val original = EqualUniqueActor()
        val equal = EqualUniqueActor()
        addAndAwait(original)

        addAndAwait(equal)

        assertSame<Any>(equal, actorManager.allActors.value.single())
        assertEquals(1, original.removed.get())
        assertEquals(1, equal.added.get())
    }

    @Test
    fun removeAllAfterARemovalRemovesEachActorOnce() {
        val actors = List(3) { CountingActor() }
        addAndAwait(*actors.toTypedArray())

        inOneBatch {
            actorManager.remove(actors[1])
            actorManager.removeAll()
        }

        assertTrue(actorManager.allActors.value.isEmpty())
        assertEquals(listOf(1, 1, 1), actors.map { it.removed.get() })
    }

    @Test
    fun aUniqueAddedAfterItsPredecessorWasRemovedInTheSameBatchEvictsNothingTwice() {
        val first = UniqueActor()
        val second = UniqueActor()
        addAndAwait(first)

        inOneBatch {
            actorManager.remove(first)
            actorManager.add(second)
        }

        assertEquals(listOf<Actor>(second), actorManager.allActors.value)
        assertEquals(1, first.removed.get())
        assertEquals(1, second.added.get())
    }

    /** Builds new children on every read of [actors]. */
    private class SpawningGroup : Actor, Group {
        var reads = 0
        override val actors: List<Actor> get() = List(2) { CountingActor() }.also { reads++ }
    }

    @Test
    fun aGroupIsReadOncePerAdditionOnEitherPath() {
        val appended = SpawningGroup()
        val rebuilt = SpawningGroup()

        inOneBatch { actorManager.add(appended) }
        actorManager.add(rebuilt, UniqueActor())
        actorManager.awaitProcessed()

        assertEquals(1, appended.reads)
        assertEquals(1, rebuilt.reads)
        assertEquals(4, actorManager.allActors.value.count { it::class == CountingActor::class })
    }

    @Test
    fun aBatchOfAdditionsAppendsInOrderAndSkipsWhatIsAlreadyThere() {
        val present = List(40) { CountingActor() }
        val new = List(40) { CountingActor() }
        actorManager.add(present)
        awaitActorCount(40)

        actorManager.add(listOf(present[3], new[0], new[0]) + new.drop(1))
        awaitActorCount(80)

        assertEquals<List<Actor>>(present + new, actorManager.allActors.value)
        assertEquals(List(80) { 1 }, (present + new).map { it.added.get() })
        instance.tick()
        assertEquals(List(80) { 1 }, (present + new).map { it.updates.get() })
    }

    @Test
    fun additionsLeaveADerivedListTheyDoNotBelongInAlone() {
        val processor = ActorBatchProcessor(shouldComposeLayers = true) { _, _ -> }
        val kubrikoImpl = instance.kubriko as KubrikoImpl
        processor.add(listOf(CountingActor()))
        processor.start(kubrikoImpl, kubrikoImpl, Dispatchers.Default)
        val dynamicActors = processor.dynamicActors.value
        val added = CountDownLatch(1)

        processor.add(
            listOf(
                object : Actor {
                    override fun onAdded(kubriko: Kubriko) = added.countDown()
                },
            ),
        )
        assertTrue(added.await(5, TimeUnit.SECONDS))
        awaitCondition { processor.allActors.value.size == 2 }
        processor.dispose()

        assertEquals(1, dynamicActors.size)
        assertSame(dynamicActors, processor.dynamicActors.value)
    }

    /** Waits without the marker actor [awaitProcessed] adds and removes, which would make every batch a rebuild. */
    private fun awaitActorCount(count: Int) = awaitCondition { actorManager.allActors.value.size == count }

    /** Equal by a [key] that can change while it is in the scene, as a data class with a mutable property is. */
    private class MutableKeyActor(var key: Int) : CountingActor() {
        override fun equals(other: Any?) = other is MutableKeyActor && other.key == key

        override fun hashCode() = key
    }

    @Test
    fun anActorWhoseHashCodeChangedInTheSceneCanStillBeRemoved() {
        val actor = MutableKeyActor(key = 1)
        addAndAwait(actor)

        actor.key = 2
        actorManager.remove(actor)
        actorManager.awaitProcessed()

        assertTrue(actorManager.allActors.value.isEmpty())
        assertEquals(1, actor.removed.get())
    }

    @Test
    fun anActorWhoseHashCodeChangedInTheSceneIsStillKnownToBePresent() {
        val actor = MutableKeyActor(key = 1)
        val other = CountingActor()
        actorManager.add(actor)
        awaitActorCount(1)

        actor.key = 2
        actorManager.add(actor)
        actorManager.add(other)
        awaitCondition { other in actorManager.allActors.value }

        assertEquals(listOf<Actor>(actor, other), actorManager.allActors.value)
        assertEquals(1, actor.added.get())
    }

    @Test
    fun anActorWhoseHashCodeChangesWhileABatchIsAppliedCanStillBeRemoved() {
        val actor = MutableKeyActor(key = 1)
        val group = object : Actor, Group {
            // Read while the batch removing the group is applied.
            var onRead = {}
            override val actors: List<Actor> get() = emptyList<Actor>().also { onRead() }
        }
        addAndAwait(actor, group)

        group.onRead = { actor.key = 2 }
        actorManager.remove(group)
        actorManager.awaitProcessed()
        actorManager.remove(actor)
        actorManager.awaitProcessed()

        assertTrue(actorManager.allActors.value.isEmpty())
    }

    @Test
    fun twoActorsThatSwappedTheirHashCodesCanStillBeRemoved() {
        val first = MutableKeyActor(key = 1)
        val second = MutableKeyActor(key = 2)
        addAndAwait(first, second)

        first.key = 2
        second.key = 1
        actorManager.remove(first)
        actorManager.awaitProcessed()

        assertSame<Any>(second, actorManager.allActors.value.single())
    }

    @Test
    fun everyListHoldsTheActorThatReplacedAnEqualOne() {
        val original = EqualActor(key = 1)
        val equal = EqualActor(key = 1)
        val typed = actorManager.actorsOfType(EqualActor::class)
        addAndAwait(original)

        inOneBatch {
            actorManager.removeAll()
            actorManager.add(equal)
        }
        instance.tick()

        assertSame<Any>(equal, actorManager.allActors.value.single())
        assertSame<Any>(equal, typed.value.single())
        assertSame<Any>(equal, actorManager.activeDynamicActors.value.single())
    }
}
