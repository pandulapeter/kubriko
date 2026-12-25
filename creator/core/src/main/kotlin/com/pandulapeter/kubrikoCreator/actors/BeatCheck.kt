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
 * What a beat condition ([ConditionDefinition.Beat]) checks.
 */
@Serializable
@Description("What is checked about a beat of a storyline.")
public enum class BeatCheck {

    @SerialName("at")
    @Description("The story is at it right now: it started and isn't over.")
    AT,

    @SerialName("reached")
    @Description("The story has reached it: it started, whether or not it is over.")
    REACHED,

    @SerialName("finished")
    @Description("The story is past it: it is over.")
    FINISHED,
}
