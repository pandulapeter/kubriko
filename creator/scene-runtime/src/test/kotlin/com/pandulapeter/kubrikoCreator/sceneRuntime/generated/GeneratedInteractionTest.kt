/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Runs what every generated game works out what the Actor that interacts is offered through, as
 * `codegen/GeneratedInteraction.kt` among core's resources has it.
 */
class GeneratedInteractionTest {
    private val heard = mutableListOf<String>()

    private class Player(x: Float = 0f) : Positionable {
        override val body = BoxBody(initialPosition = SceneOffset(x.sceneUnit, 0f.sceneUnit))
    }

    private inner class Door(
        private val name: String,
        x: Float,
        var reach: Float = 100f,
        var prompt: String = "Open the $name",
        var isOffering: Boolean = true,
        val whenOffered: () -> Unit = {},
        val whenOutOfReach: () -> Unit = {},
    ) : GeneratedInteraction.Interactable {
        override val body = BoxBody(initialPosition = SceneOffset(x.sceneUnit, 0f.sceneUnit))
        override var _offeredPrompt = ""
        override var _offeredReach = 0f

        override fun _offer(interactor: Actor): Boolean {
            if (!isOffering) return false
            whenOffered()
            _offeredPrompt = prompt
            _offeredReach = reach
            return true
        }

        override fun _onInReach(interactor: Actor) {
            heard += "$name in reach"
        }

        override fun _onOutOfReach(interactor: Actor) {
            heard += "$name out of reach"
            whenOutOfReach()
        }

        override fun _onInteractedWith(interactor: Actor) {
            heard += "$name interacted with"
        }
    }

    private val player = Player()
    private val interaction = GeneratedInteraction()

    @Test
    fun theNearestOfferingWithinItsReachIsOffered() {
        val far = Door("far", 80f)
        val near = Door("near", -50f)
        val outOfReach = Door("outOfReach", 30f, reach = 20f)
        val notOffering = Door("notOffering", 10f, isOffering = false)
        interaction.update(player, listOf(far, near, outOfReach, notOffering))
        assertSame(near, interaction.offered)
        assertEquals("Open the near", interaction.prompt)
        assertEquals(listOf("near in reach"), heard)
        interaction.update(player, listOf(Door("edge", 100f)))
        assertEquals("Open the edge", interaction.prompt, "At its reach itself.")
        interaction.update(player, listOf(Door("negative", 0f, reach = -1f), Door("nan", 0f, reach = Float.NaN)))
        assertNull(interaction.offered)
        assertEquals("", interaction.prompt)
    }

    @Test
    fun anActorThatInteractsRemovedByTheOneLeavingReachLeavesTheNewOneUntold() {
        val first = Door("first", 50f, whenOutOfReach = { interaction.end(player) })
        interaction.update(player, listOf(first))
        val second = Door("second", 10f)
        interaction.update(player, listOf(first, second))
        assertEquals(listOf("first in reach", "first out of reach"), heard)
        assertNull(interaction.offered)
        assertEquals("", interaction.prompt)
    }

    @Test
    fun anActorThatInteractsRemovedWhileBeingOfferedIsOfferedNothing() {
        val trap = Door("trap", 10f, whenOffered = { interaction.end(player) })
        interaction.update(player, listOf(trap))
        assertNull(interaction.offered)
        assertEquals("", interaction.prompt)
        assertEquals(emptyList(), heard)
    }

    @Test
    fun theOneLeavingReachHearsSoBeforeTheOneComingIntoIt() {
        val first = Door("first", 50f)
        val second = Door("second", 80f)
        interaction.update(player, listOf(first, second))
        interaction.update(player, listOf(first, second))
        assertEquals(listOf("first in reach"), heard, "Nothing changed.")
        first.isOffering = false
        interaction.update(player, listOf(first, second))
        assertEquals(listOf("first in reach", "first out of reach", "second in reach"), heard)
        second.prompt = "Knock"
        interaction.update(player, listOf(first, second))
        assertEquals("Knock", interaction.prompt, "The prompt follows what it offers.")
        assertEquals(3, heard.size, "The same one is still offered.")
    }

    @Test
    fun oneThatStopsOfferingAsTheLastLeavesReachNeverComesIntoIt() {
        val second = Door("second", 80f)
        val first = Door("first", 50f, whenOutOfReach = { second.isOffering = false })
        interaction.update(player, listOf(first, second))
        first.isOffering = false
        interaction.update(player, listOf(first, second))
        interaction.update(player, listOf(first, second))
        assertEquals(listOf("first in reach", "first out of reach"), heard)
        assertNull(interaction.offered)
        assertEquals("", interaction.prompt)
    }

    @Test
    fun oneTakenOutOfReachAsTheLastLeavesItNeverComesIntoIt() {
        val shortened = Door("shortened", 80f)
        val movedAway = Door("moved", 80f)
        listOf<Pair<Door, () -> Unit>>(
            shortened to { shortened.reach = 10f },
            movedAway to { movedAway.body.position = SceneOffset(500f.sceneUnit, 0f.sceneUnit) },
        ).forEach { (second, takeAway) ->
            heard.clear()
            val first = Door("first", 50f, whenOutOfReach = takeAway)
            interaction.update(player, listOf(first, second))
            first.isOffering = false
            interaction.update(player, listOf(first, second))
            assertEquals(listOf("first in reach", "first out of reach"), heard)
            assertNull(interaction.offered)
            assertEquals("", interaction.prompt)
        }
    }

    @Test
    fun oneRemovingTheActorThatInteractsAsItIsAskedAgainNeverComesIntoReach() {
        var isTrap = false
        val second = Door("second", 80f, whenOffered = { if (isTrap) interaction.end(player) })
        val first = Door("first", 50f, whenOutOfReach = { isTrap = true })
        interaction.update(player, listOf(first, second))
        first.isOffering = false
        interaction.update(player, listOf(first, second))
        assertEquals(listOf("first in reach", "first out of reach"), heard)
        assertNull(interaction.offered)
        assertEquals("", interaction.prompt)
    }

    @Test
    fun theActorThatInteractsNeverOffersItselfAnything() {
        val both = object : GeneratedInteraction.Interactable {
            override val body = BoxBody()
            override val _offeredPrompt = "Talk"
            override val _offeredReach = 100f
            override fun _offer(interactor: Actor) = true
            override fun _onInReach(interactor: Actor) = Unit
            override fun _onOutOfReach(interactor: Actor) = Unit
            override fun _onInteractedWith(interactor: Actor) = Unit
        }
        interaction.update(both, listOf(both))
        assertNull(interaction.offered)
    }

    @Test
    fun interactingReachesOnlyTheOneOffered() {
        val door = Door("door", 50f)
        interaction.interact(DummyActor)
        assertTrue(heard.isEmpty())
        interaction.update(player, listOf(door, Door("far", 90f)))
        interaction.interact(DummyActor)
        assertEquals(listOf("door in reach", "door interacted with"), heard)
    }

    @Test
    fun endingTellsTheOneOfferedItLeftReachOnce() {
        interaction.update(player, listOf(Door("door", 50f)))
        interaction.end(DummyActor)
        interaction.end(DummyActor)
        assertEquals(listOf("door in reach", "door out of reach"), heard)
        assertNull(interaction.offered)
        assertEquals("", interaction.prompt)
    }

    @Test
    fun workingOutWhatIsOfferedAllocatesNothing() {
        val doors = listOf(Door("first", 50f), Door("second", 80f), Door("third", 300f))
        assertTrue(measureAllocatedBytesPerRun { interaction.update(player, doors) } < 1.0)
    }

    private object DummyActor : Actor
}
