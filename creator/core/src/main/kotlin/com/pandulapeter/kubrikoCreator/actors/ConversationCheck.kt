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
 * What a conversation condition ([ConditionDefinition.Conversation]) checks.
 */
@Serializable
@Description("What is checked about the game's conversations.")
public enum class ConversationCheck {

    @SerialName("held")
    @Description("One is being held right now, or the one the condition names.")
    HELD,

    @SerialName("interrupted")
    @Description("The last one that ended was cut short: someone in it was removed, the Scene changed, or an endConversation Block outside it ended it.")
    INTERRUPTED,
}
