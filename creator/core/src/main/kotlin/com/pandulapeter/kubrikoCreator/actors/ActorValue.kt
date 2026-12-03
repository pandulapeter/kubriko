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
 * One particular Actor a Block works with, rather than a type of them ([ActorTypeValue]).
 */
@Serializable
public enum class ActorValue {

    @SerialName("this")
    @Description("The Actor whose Block it is.")
    THIS,

    @SerialName("other")
    @Description("The other Actor, where there is one.")
    OTHER,
}
