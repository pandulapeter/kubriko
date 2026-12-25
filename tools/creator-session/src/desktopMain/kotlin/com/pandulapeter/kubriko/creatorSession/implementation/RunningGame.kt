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

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import java.util.ServiceConfigurationError
import java.util.ServiceLoader

/**
 * What the game's [CreatorEntryPoint] tells about the game as it runs, which is nothing for a game without one to [findEntryPoint].
 * It is looked for once a command needs it, so that none of the game's code runs before its own `main`.
 */
internal class RunningGame(findEntryPoint: () -> CreatorEntryPoint?) {
    private val entryPoint by lazy(findEntryPoint)

    /**
     * The Kubriko instances the game is running, or null if it doesn't report them.
     */
    val instances: List<Kubriko>? get() = entryPoint?.getRunningInstances()

    /**
     * What the game tells about [actor], or null if that is nothing: one that fails to tell only has nothing shown about it.
     */
    fun describe(actor: Actor): Map<String, String>? = try {
        entryPoint?.describeActor(actor)
    } catch (_: Exception) {
        null
    }

    /**
     * What the game tells about itself as a whole, or null if it doesn't report its instances. An instance that fails to tell
     * is left out.
     */
    fun describe(): Map<String, String>? = instances?.fold(emptyMap()) { values, instance ->
        val told = try {
            entryPoint?.describeGame(instance).orEmpty()
        } catch (_: Exception) {
            emptyMap()
        }
        values + (told - values.keys)
    }

    /**
     * The state [actor] is in, or null if the game tells none.
     */
    fun stateOf(actor: Actor): String? = describe(actor)?.get(CreatorEntryPoint.ACTOR_STATE)

    companion object {

        /**
         * The game this process runs, whose entry point is registered as a service.
         */
        val ofThisProcess by lazy {
            RunningGame {
                try {
                    ServiceLoader.load(CreatorEntryPoint::class.java).toList().singleOrNull()
                } catch (_: ServiceConfigurationError) {
                    null
                }
            }
        }

        /**
         * The Actors of this instance, or none if it was disposed meanwhile.
         */
        fun Kubriko.actors(): List<Actor> = try {
            get<ActorManager>().allActors.value
        } catch (_: IllegalStateException) {
            emptyList()
        }
    }
}
