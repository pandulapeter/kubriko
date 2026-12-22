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

/**
 * What an Actor that interacts is offered: of the Actors offering it an interaction within their reach, the nearest, which
 * is told when it comes into reach and leaves it, and when the Actor interacts with it. Nothing here allocates.
 */
class GeneratedInteraction {

    /**
     * An Actor that may offer an interaction.
     */
    interface Interactable : com.pandulapeter.kubriko.actor.traits.Positionable {

        /**
         * What it offers on this frame, set by [offer]: what the interaction is called, and how near the Actor that
         * interacts has to be.
         */
        val _offeredPrompt: String
        val _offeredReach: Float

        /**
         * Whether it offers [interactor] an interaction on this frame, which sets [_offeredPrompt] and [_offeredReach].
         */
        fun _offer(interactor: com.pandulapeter.kubriko.actor.Actor): Boolean

        fun _onInReach(interactor: com.pandulapeter.kubriko.actor.Actor)

        fun _onOutOfReach(interactor: com.pandulapeter.kubriko.actor.Actor)

        fun _onInteractedWith(interactor: com.pandulapeter.kubriko.actor.Actor)
    }

    /**
     * The Actor offered now, or null.
     */
    var offered: Interactable? = null
        private set

    /**
     * What the interaction offered now is called, or an empty text while none is.
     */
    var prompt: String = ""
        private set

    /**
     * How many times [end] ran, so an [update] whose Blocks removed the Actor that interacts stops there.
     */
    private var ends = 0

    /**
     * Works out which of [actors] is offered to [interactor] on this frame, telling the one offered before that it left
     * reach and the one offered now that it came into reach, in that order, when they differ.
     */
    fun update(interactor: com.pandulapeter.kubriko.actor.traits.Positionable, actors: List<Interactable>) {
        // The Blocks run here may remove the Actor that interacts, which ends this ([end]) for good.
        val endsBefore = ends
        var nearest: Interactable? = null
        var nearestDistance = Float.MAX_VALUE
        var nearestPrompt = ""
        for (index in actors.indices) {
            val actor = actors[index]
            if (actor === interactor || !actor._offer(interactor)) continue
            val reach = actor._offeredReach
            if (!(reach >= 0f)) continue
            val offset = actor.body.position - interactor.body.position
            val x = offset.x.raw
            val y = offset.y.raw
            val distance = x * x + y * y
            if (distance <= reach * reach && distance < nearestDistance) {
                nearest = actor
                nearestDistance = distance
                nearestPrompt = actor._offeredPrompt
            }
        }
        if (ends != endsBefore) return
        val previous = offered
        if (previous !== nearest) {
            offered = null
            prompt = ""
            previous?._onOutOfReach(interactor)
            // What it did may have ended the new one's offer, or changed it.
            if (ends != endsBefore || nearest?._offer(interactor) == false || ends != endsBefore) return
            offered = nearest
            nearestPrompt = nearest?._offeredPrompt.orEmpty()
        }
        prompt = nearestPrompt
        if (previous !== nearest) nearest?._onInReach(interactor)
    }

    /**
     * Interacts with the Actor offered now, if any.
     */
    fun interact(interactor: com.pandulapeter.kubriko.actor.Actor) {
        offered?._onInteractedWith(interactor)
    }

    /**
     * Offers nothing any more, telling the Actor offered so far that it left reach: [interactor] is going.
     */
    fun end(interactor: com.pandulapeter.kubriko.actor.Actor) {
        ends++
        val previous = offered ?: return
        offered = null
        prompt = ""
        previous._onOutOfReach(interactor)
    }

    companion object {
        /**
         * What the Actors that may offer an interaction are listed under in `GeneratedActorLists`.
         */
        const val KEY = "_interactable"
    }
}
