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
 * Which of an Actor type's Actors a With Actors section runs for: never the Actor whose Blocks they are, nor one a Block
 * removed.
 */
@Serializable
@Description("Which of the Actor type's Actors.")
public enum class WhichActors {

    @Description("Each of them, one after another.")
    @SerialName("every")
    EVERY,

    @Description("The one nearest to this Actor. Not in Manager types.")
    @SerialName("nearest")
    NEAREST,

    @Description("One picked at random.")
    @SerialName("random")
    RANDOM,

    @Description("Those with the name given, which Scenes give their Actors.")
    @SerialName("named")
    NAMED,
}
