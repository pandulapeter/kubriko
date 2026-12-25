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
 * Whom a conversation is started with ([ConversationBlock.StartConversation]).
 */
@Serializable
@Description("Who a conversation is held with.")
public enum class ConversationPartner {

    @SerialName("none")
    @Description("Nobody in particular: it has no other Actor.")
    NONE,

    @SerialName("this")
    @Description("This Actor. Only in Actor types.")
    THIS,

    @SerialName("other")
    @Description("The other Actor, where there is one.")
    OTHER,
}
