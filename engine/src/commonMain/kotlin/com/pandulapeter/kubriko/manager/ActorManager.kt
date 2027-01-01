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
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.types.SceneUnit
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow
import kotlin.reflect.KClass

/**
 * Responsible for managing the lifecycle of [Actor]s in the game world.
 * This includes adding, removing, and providing access to actors based on their traits (e.g., visibility, dynamics).
 */
sealed class ActorManager(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : Manager(
    isLoggingEnabled = isLoggingEnabled,
    instanceNameForLogging = instanceNameForLogging,
    classNameForLogging = "ActorManager",
) {
    /**
     * All [Actor]s currently registered in the engine.
     */
    abstract val allActors: StateFlow<ImmutableList<Actor>>

    /**
     * All [Visible] actors that are currently within the viewport's boundaries. Empty while the viewport has no size.
     */
    abstract val visibleActorsWithinViewport: StateFlow<ImmutableList<Visible>>

    /**
     * All [Dynamic] actors that are currently active and should receive updates. While the viewport has no size (e.g. no
     * `KubrikoViewport` is mounted), every [Dynamic] actor is active.
     */
    abstract val activeDynamicActors: StateFlow<ImmutableList<Dynamic>>

    /**
     * All registered [Actor]s that are of [type], a class or an interface, in the order [allActors] has them. Costs nothing
     * per change of the scene that doesn't concern the type, unlike filtering [allActors] on each of them.
     * Every call with the same type returns the same flow. It emits only when an actor of that type is added, removed, or
     * changes place, on the thread the change is applied on, shortly before [allActors] does.
     * A type stays tracked for as long as the instance lives, so ask for a fixed handful of them.
     */
    abstract fun <T : Any> actorsOfType(type: KClass<T>): StateFlow<ImmutableList<T>>

    /**
     * Adds one or more [Actor]s to the game.
     * The actual addition logic will happen in a background thread so the result might not be instantaneous.
     * Multiple calls invoked in the same frame will be batched, and are applied in the order they were made.
     * Each actor's onAdded() callback function will get invoked just before the actual addition, on that same background thread.
     * Adding an actor that is already in the scene has no effect. (Membership uses `equals`: an actor equal to one in the
     * scene is treated as already present.)
     * An actor added and removed before the batch is applied still receives `onAdded()` followed by `onRemoved()`; an actor
     * removed and re-added in one batch stays in the scene without either callback (another one that equals it replaces it, with both).
     * Operations issued before the instance is started are queued and applied synchronously during `start()`, on the thread
     * that calls it. Later operations are applied asynchronously on a background thread.
     */
    abstract fun add(vararg actors: Actor)

    /**
     * Adds a collection of [Actor]s to the game.
     * The actual addition logic will happen in a background thread so the result might not be instantaneous.
     * Multiple calls invoked in the same frame will be batched, and are applied in the order they were made.
     * Each actor's onAdded() callback function will get invoked just before the actual addition, on that same background thread.
     * Adding an actor that is already in the scene has no effect. (Membership uses `equals`: an actor equal to one in the
     * scene is treated as already present.)
     * An actor added and removed before the batch is applied still receives `onAdded()` followed by `onRemoved()`; an actor
     * removed and re-added in one batch stays in the scene without either callback (another one that equals it replaces it, with both).
     * Operations issued before the instance is started are queued and applied synchronously during `start()`, on the thread
     * that calls it. Later operations are applied asynchronously on a background thread.
     */
    abstract fun add(actors: Collection<Actor>)

    /**
     * Adds a collection of [Actor]s to the game as [add] does, but also those that equal one in the scene or each other: only an
     * actor that is itself in the scene already is left out. For tools that have to show every actor of a scene, such as an editor,
     * where two may well be equal for a while. A game shows such a scene whole only if it adds it with this function too.
     * A `Unique` actor still replaces the earlier one of its class.
     * Removal finds each of them by itself. A `Group` whose children equal each other therefore has to return the same children on
     * every read of `actors`: of equal ones built anew for the removal only one leaves.
     */
    abstract fun addAllowingEquals(actors: Collection<Actor>)

    /**
     * Removes one or more [Actor]s from the game.
     * The actual removal logic will happen in a background thread so the result might not be instantaneous.
     * Multiple calls invoked in the same frame will be batched, and are applied in the order they were made.
     * Each actor's onRemoved() callback function will get invoked just after the actual removal, on that same background thread.
     * An actor added and removed before the batch is applied still receives `onAdded()` followed by `onRemoved()`; an actor
     * removed and re-added in one batch stays in the scene without either callback (another one that equals it replaces it, with both).
     * Operations issued before the instance is started are queued and applied synchronously during `start()`, on the thread
     * that calls it. Later operations are applied asynchronously on a background thread.
     */
    abstract fun remove(vararg actors: Actor)

    /**
     * Removes a collection of [Actor]s from the game.
     * The actual removal logic will happen in a background thread so the result might not be instantaneous.
     * Multiple calls invoked in the same frame will be batched, and are applied in the order they were made.
     * Each actor's onRemoved() callback function will get invoked just after the actual removal, on that same background thread.
     * An actor added and removed before the batch is applied still receives `onAdded()` followed by `onRemoved()`; an actor
     * removed and re-added in one batch stays in the scene without either callback (another one that equals it replaces it, with both).
     * Operations issued before the instance is started are queued and applied synchronously during `start()`, on the thread
     * that calls it. Later operations are applied asynchronously on a background thread.
     */
    abstract fun remove(actors: Collection<Actor>)

    /**
     * Removes all [Actor]s from the game.
     * The actual removal logic will happen in a background thread so the result might not be instantaneous.
     * Each actor's onRemoved() callback function will get invoked just after the actual removal, on that same background thread.
     * An actor added and removed before the batch is applied still receives `onAdded()` followed by `onRemoved()`; an actor
     * removed and re-added in one batch stays in the scene without either callback (another one that equals it replaces it, with both).
     * Operations issued before the instance is started are queued and applied synchronously during `start()`, on the thread
     * that calls it. Later operations are applied asynchronously on a background thread.
     */
    abstract fun removeAll()

    companion object {
        /**
         * Creates a new [ActorManager] instance.
         *
         * @param initialActors The actors to start the game with. Added when the [Kubriko] instance is started (the first
         * `TickSource.start()`), after every Manager has been initialized; they are in [allActors] by the time `start()` returns.
         * @param shouldUpdateActorsWhileNotRunning Whether [Dynamic] actors should receive updates even when the game is paused.
         * The game also counts as paused while it is unfocused (see `StateManager.isRunning`), so a game that keeps running in the
         * background needs this together with `shouldPauseOnFocusLoss = false` on `TickSource.viewportFrames`. When enabled, the
         * actors also keep updating after `StateManager.updateIsRunning(false)`.
         * @param shouldPutFarAwayActorsToSleep Whether [Dynamic] actors far outside the viewport should stop receiving updates.
         * Has no effect while the viewport has no size (e.g. no `KubrikoViewport` is mounted): every Dynamic actor is updated then.
         * An actor whose bounds are NaN is never put to sleep.
         * @param farAwayActorSleepMargin How far outside the viewport's scene-space bounds a [Dynamic] actor may stray before it is
         * put to sleep. `null` falls back to half the viewport's smaller scaled dimension. Only relevant when
         * [shouldPutFarAwayActorsToSleep] is enabled. Size it to comfortably cover the distance the camera and the actors can travel
         * between two checks (see [invisibleActorMinimumRefreshTimeInMillis]) so actors always wake before they scroll into view.
         * @param invisibleActorMinimumRefreshTimeInMillis Controls the frequency of the automatic visibility check for [Visible] actors.
         * A shorter interval re-culls more promptly at the cost of a more frequent full scan; correctness (an actor never being drawn
         * late after scrolling into view) relies on `ViewportManager`'s `viewportEdgeBuffer` covering the distance the camera can travel
         * during one interval, since camera movement alone does not trigger an out-of-schedule re-cull.
         * @param shouldComposeLayers Whether [Visible] actors should be drawn at all. Disable for a headless instance
         * that only needs to run ticks and cull actors (e.g. one whose [visibleActorsWithinViewport] feeds another,
         * actually-rendered [Kubriko] instance) — this skips composing the Canvas layers entirely, so the per-tick
         * draw-list walk is never paid.
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name for logging purposes.
         */
        fun newInstance(
            initialActors: List<Actor> = emptyList(),
            shouldUpdateActorsWhileNotRunning: Boolean = false,
            shouldPutFarAwayActorsToSleep: Boolean = true,
            farAwayActorSleepMargin: SceneUnit? = null,
            invisibleActorMinimumRefreshTimeInMillis: Long = 100,
            shouldComposeLayers: Boolean = true,
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): ActorManager = ActorManagerImpl(
            initialActors = initialActors,
            shouldUpdateActorsWhileNotRunning = shouldUpdateActorsWhileNotRunning,
            shouldPutFarAwayActorsToSleep = shouldPutFarAwayActorsToSleep,
            farAwayActorSleepMargin = farAwayActorSleepMargin,
            invisibleActorMinimumRefreshTimeInMillis = invisibleActorMinimumRefreshTimeInMillis,
            shouldComposeLayers = shouldComposeLayers,
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
        )
    }
}

/**
 * All registered [Actor]s that are of type [T], a class or an interface, in the order [ActorManager.allActors] has them.
 * See the function of the same name that takes the type as its parameter.
 */
inline fun <reified T : Any> ActorManager.actorsOfType(): StateFlow<ImmutableList<T>> = actorsOfType(T::class)
