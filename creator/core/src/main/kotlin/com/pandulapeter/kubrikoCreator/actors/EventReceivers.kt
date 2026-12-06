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

import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Who a Send Block sends its custom Event to. Each Actor receives one send at most once, and Actors a Block removed
 * are skipped, as their `update` is.
 */
@Serializable
@Description("Who receives the custom Event.")
public enum class EventReceivers {

    @Description("Every Manager type reacting to it, in the order they are created, then every Actor reacting to it, in the Scene's order.")
    @SerialName("everyone")
    EVERYONE,

    @Description("The Actors of the Actor type named in actorType, its children's included.")
    @SerialName("actorsOfType")
    ACTORS_OF_TYPE,

    @Description("The other Actor: the one collided with in a collision Event, the sender in the Event receiving a custom Event that has one, the one a withActors section runs for, or the one the state an Event is about or limited to carries.")
    @SerialName("other")
    OTHER,

    @Description("This Actor itself. Only Actor types have it.")
    @SerialName("this")
    THIS,
}
