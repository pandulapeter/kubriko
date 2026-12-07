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
 * What an Actor offers the Actor that interacts ([Interactor]) while an Offer an interaction Event reaches it
 * ([EventType.OFFER_INTERACTION]): the first one reached decides, as a rule does among Decide the state's.
 */
@Serializable
@SerialName("offerInteraction")
@Description("Offers the Actor that interacts an interaction with this Actor, and ends the Event: the first one an offerInteraction Event reaches is what the Actor offers on that frame. Only in an offerInteraction Event.")
public data class OfferInteraction(
    @Description("What the interaction is called where it is shown (\"Open the door\"), worked out on every frame it is offered.")
    @SerialName("prompt") val prompt: TextValue = TextValue.Fixed(DEFAULT_PROMPT),
    @Description("How near the Actor that interacts has to be, from this Actor's position to its own, in scene units. Not an edge.")
    @SerialName("reach") val reach: NumberValue = NumberValue.Fixed(DEFAULT_REACH),
) : BlockDefinition {
    public companion object {
        /**
         * The prompt a new Offer Block has.
         */
        public const val DEFAULT_PROMPT: String = "Interact"

        /**
         * The reach a new Offer Block has, in scene units.
         */
        public const val DEFAULT_REACH: Float = 100f
    }
}
