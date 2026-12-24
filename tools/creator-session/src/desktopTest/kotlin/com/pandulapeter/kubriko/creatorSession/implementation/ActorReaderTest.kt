/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creatorSession.implementation

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.creatorSession.protocol.ActorReading
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActorReaderTest {
    private var time = 1_000L
    private val entryPoint = TestEntryPoint()
    private val reader = ActorReader(RunningGame { entryPoint }) { time }

    private class Score : Actor

    private fun play(vararg actors: Actor) = newManualKubriko(ActorManager.newInstance(initialActors = actors.toList()))

    @Test
    fun everyActorOfEveryInstanceIsReadWithWhatTheGameTells() = play(Guard(x = 5f, state = "alert", rule = 1), Score()).use { first ->
        play(Guard(x = 5f), StateOverlay()).use { second ->
            entryPoint.instances = listOf(first.kubriko, second.kubriko)
            assertEquals(
                listOf(
                    ActorReading(id = 1, instance = 0, type = "Guard", x = 5f, y = 0f, state = "alert", rule = 1),
                    ActorReading(id = 2, instance = 0, type = "Score"),
                    ActorReading(id = 3, instance = 1, type = "Guard", x = 5f, y = 0f, state = "idle"),
                ),
                reader.read(),
            )
        }
    }

    @Test
    fun actorsAreReadAtMostTenTimesASecondAndKeepTheirIds() {
        val guard = Guard(state = "idle")
        play(guard).use { game ->
            entryPoint.instances = listOf(game.kubriko)
            val first = assertNotNull(reader.read()).single()
            guard.state = "alert"
            time += 99
            assertEquals(first, reader.read()?.single())
            assertEquals(1, entryPoint.descriptionCount)
            time += 1
            assertEquals(first.copy(state = "alert"), reader.read()?.single())
        }
    }

    @Test
    fun anActorAsGoodAsAnotherThatLeftIsAnotherOne() {
        val first = play(Guard()).use { game ->
            entryPoint.instances = listOf(game.kubriko)
            assertNotNull(reader.read()).single()
        }
        time += 100
        play(Guard()).use { game ->
            entryPoint.instances = listOf(game.kubriko)
            assertNotEquals(first.id, assertNotNull(reader.read()).single().id)
        }
    }

    @Test
    fun aPlaceThatIsNoNumberIsLeftOut() = play(Guard(x = Float.NaN)).use { game ->
        entryPoint.instances = listOf(game.kubriko)
        assertNull(assertNotNull(reader.read()).single().x)
    }

    @Test
    fun aGameThatFailsToTellStillHasItsActorsRead() = play(Guard()).use { game ->
        val failing = object : CreatorEntryPoint by entryPoint {
            override fun getRunningInstances() = listOf(game.kubriko)

            override fun describeActor(actor: Actor) = error("boom")
        }
        assertEquals("Guard", assertNotNull(ActorReader(RunningGame { failing }).read()).single().type)
    }

    @Test
    fun anInstanceDisposedMeanwhileHasNoActorsAndAGameThatDoesNotReportItsInstancesTellsSo() {
        entryPoint.instances = listOf(play(Guard()).also { it.dispose() }.kubriko)
        assertTrue(assertNotNull(reader.read()).isEmpty())
        time += 100
        entryPoint.instances = null
        assertNull(reader.read())
        assertNull(ActorReader(RunningGame { null }).read())
    }
}
