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
 * The Actor a state carries while its Actor is in it ("fleeing from a scarer"), which the Events about or limited to the
 * state reach as their other Actor.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Description("The Actor a state carries while its Actor is in it, like the scarer of a fleeing state: the Events about or limited to that state reach it as their other Actor (a collision Event keeps the one it hit), a switchState Block to the state hands it the other Actor where it is, and the state ends, back to the first of the Actor's states, once the carried Actor is removed.")
public data class CarriedActor(
    @Description("The state that carries it, one of the Actor type's states (its parent's too), but never one its Actors start in.")
    @SerialName("state") val state: String,
    @Description("What the Blocks call it, like scarer: a letter, then letters and digits, starting lowercase. Without one, target.")
    @EncodeDefault
    @SerialName("name") val name: String = DEFAULT_NAME,
    @Description("The Actor type it is of (or one inheriting from it), whose Properties the Blocks then reach.")
    @SerialName("actorType") val actorType: String,
) {
    public companion object {
        /**
         * What a state calls the Actor it carries when nothing else is asked for.
         */
        public const val DEFAULT_NAME: String = "target"
    }
}
