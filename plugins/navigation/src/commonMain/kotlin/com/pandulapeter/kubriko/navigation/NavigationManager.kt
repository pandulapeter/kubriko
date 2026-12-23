/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation

import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit

/**
 * Finds the ways of actors around the scene's [NavigationObstacle]s, and around the places its [NavigationGround] blocks.
 *
 * Looking for them is spread over ticks, the actors that need one taking turns, so a tick's cost has a limit however many there are.
 */
sealed class NavigationManager(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : Manager(
    isLoggingEnabled = isLoggingEnabled,
    instanceNameForLogging = instanceNameForLogging,
    classNameForLogging = "NavigationManager",
) {

    /**
     * Returns a new [Navigator], which finds the way for one actor. It is kept by the actor and needs no disposal.
     *
     * @param radius How much room the actor needs around its center, in scene units: a circle's radius, or half of a box's longer
     * side. Has to be more than zero.
     * @param walker The actor, if it is a [NavigationObstacle] itself, so that it isn't in its own way.
     * @param reach How far the actor reaches from its center at most, if that is farther than [radius], as a box does to its corners.
     * It sets off for the next place on its way a little before each, since its own corners may keep it from getting there, so it has
     * to slide along what it touches, for example with the collision plugin's `slidingMovement`.
     * @param arrivalDistance How near to its destination the actor counts as having arrived, for one that doesn't stop exactly where it
     * is told, such as one moved by forces, which also passes each corner on its way within as much, but at most its [radius]. Null for
     * one that does, which goes all the way.
     */
    abstract fun newNavigator(
        radius: SceneUnit,
        walker: NavigationObstacle? = null,
        reach: SceneUnit = radius,
        arrivalDistance: SceneUnit? = null,
    ): Navigator

    /**
     * Whether an actor of [radius] fits at [position], such as before it is sent or put there.
     *
     * Only to be called on the thread the game ticks on, such as from an actor's or a manager's update, since it shares what the
     * searches work with. `Actor.onAdded` isn't: it is called on another thread while the game runs.
     *
     * @param position The place of the actor's center, in scene units.
     * @param radius How much room it needs around its center. Has to be more than zero.
     * @param walker The actor, if it is a [NavigationObstacle] itself, so that it isn't in its own way.
     */
    abstract fun isFree(position: SceneOffset, radius: SceneUnit, walker: NavigationObstacle? = null): Boolean

    /**
     * To be called when the [NavigationGround] answers differently than before about places in an area, so that ways are looked for
     * again. Only to be called on the thread the game ticks on, as [isFree].
     *
     * @param topLeft The corner of the area with the lowest coordinates, in scene units.
     * @param bottomRight The corner of the area with the highest coordinates.
     */
    abstract fun invalidateGround(topLeft: SceneOffset, bottomRight: SceneOffset)

    companion object {
        /**
         * Creates a new [NavigationManager] instance.
         *
         * @param ground What can't be walked on for reasons no collision mask shows, or null for nothing.
         * @param maximumCellsPerTick How much looking for ways a tick may do: the number of cells, each as wide as the radius of
         * the one walking, looked at before the rest waits for the next tick. Has to be more than zero.
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name to use for this instance in log messages.
         */
        fun newInstance(
            ground: NavigationGround? = null,
            maximumCellsPerTick: Int = 1_024,
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): NavigationManager = NavigationManagerImpl(
            ground = ground,
            maximumCellsPerTick = maximumCellsPerTick,
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
        )
    }
}
