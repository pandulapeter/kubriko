/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.lifecycle

import com.pandulapeter.kubriko.KubrikoImpl
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.helpers.TickSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlin.test.Test
import kotlin.test.assertEquals

/** Actors told apart whatever they equal, on every platform, as each has a way of its own to do so. */
@OptIn(ExperimentalCoroutinesApi::class)
class ActorIdentityTest {

    private val scheduler = TestCoroutineScheduler()
    private val tickSource = TickSource.manual()
    private val kubriko = KubrikoImpl(
        tickSource = tickSource,
        isLoggingEnabled = false,
        instanceNameForLogging = null,
        dispatcher = StandardTestDispatcher(scheduler),
    ).also { tickSource.start() }
    private val actorManager = kubriko.actorManager

    private fun applyAsOneBatch(operations: () -> Unit) {
        operations()
        scheduler.runCurrent()
    }

    @Test
    fun everyBatchDoesWhatTheRulesSay() = repeat(20) { seed ->
        ActorIdentityTest().run {
            ActorBatchModelCheck(
                actorManager = actorManager,
                isThrowing = false,
                tick = { tickSource.tick(16) },
                applyAsOneBatch = { _, operations -> applyAsOneBatch(operations) },
                dispose = { kubriko.dispose() },
            ).run(seed)
        }
    }

    @Test
    fun anActorWhoseHashCodeAnotherOneChangesWithinTheBatchIsRemoved() {
        val journal = Journal()
        val rehashed = List(2) { RehashedActor("rehashed$it", journal) }
        val group = RehashingGroup("group", journal, rehashed.take(1))
        applyAsOneBatch { actorManager.add(rehashed + group) }
        rehashed[1].hash = 5

        applyAsOneBatch {
            actorManager.remove(RehashingGroup("absent", journal, rehashed.drop(1)))
            actorManager.add(rehashed)
            actorManager.remove(rehashed)
            actorManager.remove(group)
        }

        assertEquals(emptyList<Actor>(), actorManager.allActors.value.toList())
        kubriko.dispose()
    }

    @Test
    fun actorsWhoseHashCodesChangeWhileABatchIsReadAreAllAddedAndRemoved() {
        val journal = Journal()
        val actors = List(20) { RehashedActor("rehashed$it", journal) }
        val group = object : TestActor("group", journal), Group {
            override val actors get() = actors.onEach { it.hash = 0 }
        }

        fun spreadHashCodes() = actors.forEachIndexed { index, actor -> actor.hash = index }
        spreadHashCodes()
        applyAsOneBatch { actorManager.add(actors.take(8) + group) }
        assertEquals((actors.take(8) + group + actors.drop(8)).map { it.id }, actorManager.allActors.value.map { it.toString() })

        spreadHashCodes()
        applyAsOneBatch { actorManager.remove(actors.take(8) + group) }
        assertEquals(emptyList<Actor>(), actorManager.allActors.value.toList())
        kubriko.dispose()
    }

    @Test
    fun equalActorsAreAllAddedIfAskedFor() {
        val journal = Journal()
        val actors = List(3) { KeyedActor("equal$it", journal, key = 1) }

        applyAsOneBatch { actorManager.addAllowingEquals(actors + actors) }
        applyAsOneBatch { actorManager.add(KeyedActor("refused", journal, key = 1)) }
        applyAsOneBatch { actorManager.remove(actors[1]) }

        assertEquals(listOf("equal0", "equal2"), actorManager.allActors.value.map { it.toString() })
        kubriko.dispose()
    }

    @Test
    fun anActorThatFailsToTellItsHashCodeCostsOnlyItsOwnAddition() {
        val journal = Journal()
        val kept = TestActor("kept", journal)
        val broken = object : Actor {
            override fun hashCode(): Int = error("No hash code.")
        }

        listOf<(List<Actor>) -> Unit>(actorManager::add, actorManager::addAllowingEquals).forEach { add ->
            applyAsOneBatch {
                add(listOf(broken))
                actorManager.add(kept)
            }
            assertEquals(listOf<Actor>(kept), actorManager.allActors.value.toList())
            applyAsOneBatch { actorManager.remove(kept) }
        }
        kubriko.dispose()
    }
}
