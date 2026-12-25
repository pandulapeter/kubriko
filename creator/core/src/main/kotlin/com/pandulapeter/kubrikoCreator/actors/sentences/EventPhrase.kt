/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * What an Event reads as ([SentenceWriter.headingOf]).
 */
public enum class EventPhrase(override val english: String) : DomainText {
    GAME_STARTED("When the game starts"),
    ADDED_TO_SCENE("When added to the Scene"),
    EVERY_FRAME("Every frame"),
    KEY_PRESSED("When %1\$s is pressed"),
    KEY_RELEASED("When %1\$s is released"),
    KEY_HELD("While %1\$s is held"),
    EDGE_TOUCHED("When it reaches an edge of the Scene"),
    LEFT_SCENE("When it leaves the Scene"),
    REMOVED_FROM_SCENE("When it is removed from the Scene"),
    COLLISION("When it collides with %1\$s"),
    TIMER_FINISHED("When the Timer %1\$s finishes"),
    ACTOR_ADDED("When an Actor of %1\$s is added"),
    ACTOR_REMOVED("When an Actor of %1\$s is removed"),
    CUSTOM_BLOCK("Custom Block %1\$s"),
    CUSTOM_BLOCK_WITH("Custom Block %1\$s, given an Actor of %2\$s"),
    CUSTOM_EVENT("When it receives %1\$s"),
    STATE_STARTED("When the state %1\$s starts"),
    STATE_ENDED("When the state %1\$s ends"),
    DECIDE_STATE("Decide the state"),
    DECIDE_STATE_IN_GROUP("Decide the state, group %1\$s"),
    STATE_ROUTINE("While in the state %1\$s, as a routine"),
    ROUTINE("Routine %1\$s"),
    OFFER_INTERACTION("Offer an interaction"),
    IN_REACH("When it comes into reach"),
    OUT_OF_REACH("When it leaves reach"),
    INTERACTED_WITH("When it is interacted with"),
    CONVERSATION_STARTED("When a conversation with it starts"),
    CONVERSATION_ENDED("When a conversation with it ends"),
    BEAT("Beat %1\$s"),
    CONVERSATION("Conversation %1\$s"),
    CONVERSATION_WITH("Conversation %1\$s, with an Actor of %2\$s"),
    WHILE_IN_STATE("%1\$s, while %2\$s"),
}
