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
 * What a cast member condition ([ConditionDefinition.CastMember]) checks about a member.
 */
@Serializable
@Description("What is checked about a member of the cast.")
public enum class CastCheck {

    @SerialName("here")
    @Description("It is in the game right now.")
    HERE,

    @SerialName("gone")
    @Description("A Block removed it, for good: other Scenes don't have it either, unless an addActor Block brings it back.")
    GONE,

    @SerialName("this")
    @Description("It is this Actor. Only in Actor types.")
    THIS_ACTOR,

    @SerialName("other")
    @Description("It is the other Actor.")
    OTHER_ACTOR,
}
