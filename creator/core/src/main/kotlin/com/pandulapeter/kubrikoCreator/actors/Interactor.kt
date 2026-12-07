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
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What makes an Actor type the one that interacts: its Actors are offered the nearest Actor offering them an interaction
 * within reach ([EventType.OFFER_INTERACTION]), and interact with it by a key, and a gamepad [button] if it has one. A project has one such type, which its
 * children inherit, so the Actors of interaction Events are of a known type.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Description("Makes the Actor type the one that interacts, like the player: of the Actors offering its Actors an interaction (offerInteraction) within reach, each is offered the nearest, which its inReach and outOfReach Events hear about, and pressing the key, or the gamepad button, interacts with it (its interactedWith Event). A project has one such Actor type; its children inherit it.")
public data class Interactor(
    @Description("The key that interacts, ${KeyChoice.DESCRIPTION}.")
    @EncodeDefault
    @SerialName("key") val key: KeyChoice = DEFAULT_KEY,
    @Description("The gamepad button that interacts too, ${GamepadButtonChoice.DESCRIPTION}; none if left out, so the game needs no gamepad.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("button") val button: GamepadButtonChoice? = null,
) {
    public companion object {
        /**
         * The key a new interactor interacts with.
         */
        public val DEFAULT_KEY: KeyChoice = KeyChoice("E")
    }
}
