/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * The types of the behavior tests about Actors the game creates itself: one with a Property of every kind, moving while it
 * roams, and a family of which one state carries an Actor.
 */
object CreatedTypes {

    /**
     * Starts `resting`, walks to the right while `roaming`, noting how often each started.
     */
    val nomad = ActorTypeDefinition(
        name = "Nomad",
        states = listOf("resting", "roaming"),
        properties = PropertyKind.entries.filter { it.isPropertyKind }.map { it.create(it.defaultName) } + numbers("rests", "roams", "steps"),
        events = listOf(
            EventDefinition(EventType.STATE_STARTED, state = "resting", blocks = listOf(BlockDefinition.ChangeNumber("rests"))),
            EventDefinition(EventType.STATE_STARTED, state = "roaming", blocks = listOf(BlockDefinition.ChangeNumber("roams"), BlockDefinition.SetVelocity(NumberValue.Fixed(100f)))),
            EventDefinition(EventType.STATE_ROUTINE, state = "roaming", blocks = listOf(TimeBlock.RepeatForever, TimeBlock.Wait(NumberValue.Fixed(0.1f)), BlockDefinition.ChangeNumber("steps"), BlockDefinition.End)),
        ),
    )

    val porter = ActorTypeDefinition(name = "Porter", isOnlyParent = true, states = listOf("idle", "carrying"), carriedActors = listOf(CarriedActor("carrying", "load", "Nomad")), properties = numbers("trips"))
    val bearer = ActorTypeDefinition(name = "Bearer", parent = "Porter", states = listOf("tired"), properties = numbers("strength"))

    /**
     * Called as the Kotlin class a number given for a Property may be of, which the registry has to tell from it.
     */
    val number = ActorTypeDefinition(name = "Number")

    val all = listOf(nomad, porter, bearer, number)
}
