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
import com.pandulapeter.kubriko.actor.traits.Identifiable
import com.pandulapeter.kubriko.actor.traits.Unique
import com.pandulapeter.kubriko.testFixtures.CountingActor
import com.pandulapeter.kubriko.testFixtures.applyAsOneBatch
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.testFixtures.recordingUncaughtExceptions
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ActorManagerGroupTest {

    private val instance = newManualKubriko()
    private val actorManager = instance.actorManager

    @AfterTest
    fun disposeInstance() = instance.dispose()

    private class TestGroup(vararg actors: Actor) : Actor, Group {
        override var actors: List<Actor> = actors.toList()
    }

    @Test
    fun addingAGroupAddsItAndItsNestedChildren() {
        val child = CountingActor()
        val nestedChild = CountingActor()
        val group = TestGroup(child, TestGroup(nestedChild))

        actorManager.add(group)
        actorManager.awaitProcessed()

        assertEquals(4, actorManager.allActors.value.size)
        assertTrue(group in actorManager.allActors.value)
        assertEquals(1, child.added.get())
        assertEquals(1, nestedChild.added.get())
    }

    @Test
    fun removingAGroupRemovesItsChildren() {
        val children = List(3) { CountingActor() }
        val group = TestGroup(*children.toTypedArray())
        actorManager.add(group)
        actorManager.awaitProcessed()

        actorManager.remove(group)
        actorManager.awaitProcessed()

        assertTrue(actorManager.allActors.value.isEmpty())
        children.forEach { assertEquals(1, it.removed.get()) }
    }

    @Test
    fun cyclicGroupsAreAddedOnce() {
        val first = TestGroup()
        val second = TestGroup()
        val firstChild = CountingActor()
        val secondChild = CountingActor()
        first.actors = listOf(second, firstChild)
        second.actors = listOf(first, secondChild)

        actorManager.add(first)
        actorManager.awaitProcessed()

        assertEquals(setOf<Actor>(first, second, firstChild, secondChild), actorManager.allActors.value.toSet())
        assertEquals(4, actorManager.allActors.value.size)
    }

    @Test
    fun childSharedBySeveralGroupsIsAddedOnce() {
        val shared = CountingActor()

        actorManager.add(TestGroup(shared), TestGroup(shared))
        actorManager.awaitProcessed()

        assertEquals(1, actorManager.allActors.value.count { it === shared })
        assertEquals(1, shared.added.get())
    }

    @Test
    fun removingAnyGroupRemovesASharedChild() {
        val shared = CountingActor()
        val first = TestGroup(shared)
        val second = TestGroup(shared)
        actorManager.add(first, second)
        actorManager.awaitProcessed()

        actorManager.remove(first)
        actorManager.awaitProcessed()

        assertEquals(listOf<Actor>(second), actorManager.allActors.value.toList())
        assertEquals(1, shared.removed.get())
    }

    /** Changes its list while that is being read, as another thread would. */
    private class ChangingGroup(child: Actor) : Actor, Group {
        var isChanging = true
        private val changer = object : Actor {
            override fun hashCode(): Int {
                if (isChanging) actors.add(CountingActor())
                return 1
            }

            override fun equals(other: Any?) = this === other
        }
        override val actors: MutableList<Actor> = mutableListOf(child, changer, CountingActor())
    }

    private class UnnameableActor : Actor, Identifiable {
        override var name: String?
            get() = null
            set(_) = throw IllegalStateException("No name for this one")
    }

    @Test
    fun aGroupThatChangesWhileItIsAddedCostsNoOtherOperation(): Unit = recordingUncaughtExceptions { recorded ->
        val before = CountingActor()
        val child = CountingActor()
        val after = CountingActor()

        actorManager.applyAsOneBatch {
            actorManager.add(before)
            actorManager.add(ChangingGroup(child))
            actorManager.add(after)
        }

        assertEquals(listOf<Actor>(before, after), actorManager.allActors.value.toList())
        assertEquals(0, child.added.get())
        assertEquals(emptyList(), recorded.toList())
    }

    @Test
    fun aGroupThatGivesANullChildCostsNoOtherOperation() {
        val child = CountingActor()
        val other = CountingActor()

        @Suppress("UNCHECKED_CAST")
        val group = TestGroup().apply { actors = listOf(child, null) as List<Actor> }

        actorManager.applyAsOneBatch {
            actorManager.add(group)
            actorManager.add(other)
        }

        assertEquals(listOf<Actor>(other), actorManager.allActors.value.toList())
        assertEquals(0, child.added.get())
    }

    @Test
    fun aGroupThatChangesWhileItIsRemovedStaysWholeAndCostsNoOtherOperation() {
        val child = CountingActor()
        val group = ChangingGroup(child).apply { isChanging = false }
        val other = CountingActor()
        val newcomer = CountingActor()
        actorManager.add(group, other)
        actorManager.awaitProcessed()
        group.isChanging = true

        actorManager.applyAsOneBatch {
            actorManager.remove(group)
            actorManager.remove(other)
            actorManager.add(newcomer)
        }

        val scene = actorManager.allActors.value
        assertTrue(group in scene && child in scene && newcomer in scene && other !in scene)
        assertEquals(0, child.removed.get())
        assertEquals(1, other.removed.get())
    }

    @Test
    fun anActorThatRefusesItsNameCostsNoOtherOperation() {
        val sibling = CountingActor()

        // A unique actor has its batch applied in the other way.
        listOf(CountingActor(), object : CountingActor(), Unique {}).forEachIndexed { index, other ->
            actorManager.applyAsOneBatch {
                actorManager.add(sibling, UnnameableActor())
                actorManager.add(other)
            }
            assertEquals(index + 1, actorManager.allActors.value.size)
            assertEquals(1, other.added.get())
        }

        assertEquals(0, sibling.added.get())
    }

    @Test
    fun aGroupThatFailsBeforeTheStartCostsNoOtherOperation() = newManualKubriko(shouldStart = false).use { unstarted ->
        val other = CountingActor()
        unstarted.actorManager.add(ChangingGroup(CountingActor()))
        unstarted.actorManager.add(other)

        unstarted.tickSource.start()

        assertEquals(listOf<Actor>(other), unstarted.actorManager.allActors.value.toList())
    }
}
