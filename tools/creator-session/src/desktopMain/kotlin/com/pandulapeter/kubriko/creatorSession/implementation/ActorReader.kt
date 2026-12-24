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
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.creatorSession.implementation.RunningGame.Companion.actors
import com.pandulapeter.kubriko.creatorSession.protocol.ActorReading
import java.util.IdentityHashMap

/**
 * Reads what the Actors of [game] are doing, at most every [INTERVAL_IN_MILLISECONDS], so that asking for it often doesn't
 * slow the game down. Used on the thread the game ticks on only.
 */
internal class ActorReader(
    private val game: RunningGame,
    private val currentTimeInMilliseconds: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    /**
     * The IDs of the Actors read last, by identity, since Actors of two instances may equal each other.
     */
    private var ids = IdentityHashMap<Actor, Int>()
    private var nextId = 1
    private var lastReading: List<ActorReading>? = null
    private var lastReadAt = 0L

    /**
     * Every Actor of the game but Kubriko Creator's own, or null if the game doesn't report its instances.
     */
    fun read(): List<ActorReading>? {
        val now = currentTimeInMilliseconds()
        lastReading?.takeIf { now - lastReadAt < INTERVAL_IN_MILLISECONDS }?.let { return it }
        val instances = game.instances ?: return null
        val currentIds = IdentityHashMap<Actor, Int>()
        val reading = instances.flatMapIndexed { index, instance ->
            instance.actors().filter { it !is StateOverlay }.map { actor ->
                readingOf(actor, id = currentIds.getOrPut(actor) { ids[actor] ?: nextId++ }, instance = index)
            }
        }
        ids = currentIds
        lastReading = reading
        lastReadAt = now
        return reading
    }

    private fun readingOf(actor: Actor, id: Int, instance: Int): ActorReading {
        val position = (actor as? Positionable)?.body?.position
        val description = game.describe(actor)
        return ActorReading(
            id = id,
            instance = instance,
            type = actor::class.simpleName ?: actor.javaClass.name,
            // JSON has no way to write a number that isn't finite.
            x = position?.x?.raw?.takeIf { it.isFinite() },
            y = position?.y?.raw?.takeIf { it.isFinite() },
            state = description?.get(CreatorEntryPoint.ACTOR_STATE),
            rule = description?.get(CreatorEntryPoint.ACTOR_RULE)?.toIntOrNull(),
        )
    }

    companion object {
        const val INTERVAL_IN_MILLISECONDS = 100L
    }
}
