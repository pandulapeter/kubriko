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
 * What the sentence a condition reads as ([SentenceWriter.sentenceOf]) is put together from: the conditions themselves,
 * and how several are joined.
 */
public enum class ConditionPhrase(override val english: String) : DomainText {
    NOT_SO("it isn't so that %1\$s"),
    NOTHING("nothing is checked"),
    LESS("%1\$s is less than %2\$s"),
    AT_MOST("%1\$s is at most %2\$s"),
    SAME("%1\$s is %2\$s"),
    NOT_SAME("%1\$s isn't %2\$s"),
    AT_LEAST("%1\$s is at least %2\$s"),
    MORE("%1\$s is more than %2\$s"),
    ON("%1\$s is on"),
    OFF("%1\$s is off"),
    ALIKE("%1\$s is as %2\$s"),
    HOLDS("%1\$s holds %2\$s"),
    HOLDS_NOT("%1\$s doesn't hold %2\$s"),
    HELD("%1\$s is held"),
    NOT_HELD("%1\$s isn't held"),
    CAN_SEE("it can see an Actor of %1\$s within %2\$s"),
    CAN_SEE_ANGLE("it can see an Actor of %1\$s within %2\$s and an angle of %3\$s, facing %4\$s"),
    CAN_SEE_MEMBER("it can see %1\$s within %2\$s"),
    CAN_SEE_MEMBER_ANGLE("it can see %1\$s within %2\$s and an angle of %3\$s, facing %4\$s"),
    SIGHT_BLOCKED("%1\$s, with no Actor of %2\$s in between"),
    CHANCE("a chance of %1\$s percent comes up"),
    PAUSED("the game is paused"),
    GAME_SAVED("there is a saved game"),
    GAME_NOT_SAVED("there is no saved game"),
    NOT_PAUSED("the game isn't paused"),
    LOST("the last moving Block lost its Actor"),
    NOT_LOST("the last moving Block didn't lose its Actor"),
    IN_STATE("it is in the state %1\$s"),
    NOT_IN_STATE("it isn't in the state %1\$s"),
    OTHER_IN_STATE("the other Actor is of %1\$s, in the state %2\$s"),
    OTHER_NOT_IN_STATE("the other Actor isn't of %1\$s in the state %2\$s"),
    MEMBER_IN_STATE("%1\$s is in the state %2\$s"),
    MEMBER_NOT_IN_STATE("%1\$s is in another state than %2\$s"),
    HERE("%1\$s is here"),
    NOT_HERE("%1\$s isn't here"),
    GONE("%1\$s is gone for good"),
    NOT_GONE("%1\$s isn't gone for good"),
    IS_MEMBER("this Actor is %1\$s"),
    IS_NOT_MEMBER("this Actor isn't %1\$s"),
    OTHER_IS_MEMBER("the other Actor is %1\$s"),
    OTHER_IS_NOT_MEMBER("the other Actor isn't %1\$s"),
    AT_BEAT("the story is at %1\$s"),
    NOT_AT_BEAT("the story isn't at %1\$s"),
    BEAT_REACHED("the story has reached %1\$s"),
    BEAT_NOT_REACHED("the story hasn't reached %1\$s"),
    BEAT_FINISHED("the story is past %1\$s"),
    BEAT_NOT_FINISHED("the story isn't past %1\$s"),
    CONVERSATION_HELD("a conversation is being held"),
    NO_CONVERSATION_HELD("no conversation is being held"),
    THIS_CONVERSATION_HELD("the conversation %1\$s is being held"),
    THIS_CONVERSATION_NOT_HELD("the conversation %1\$s isn't being held"),
    CONVERSATION_INTERRUPTED("the last conversation was interrupted"),
    CONVERSATION_NOT_INTERRUPTED("the last conversation wasn't interrupted"),
    AND("%1\$s and %2\$s"),
    OR("%1\$s or %2\$s"),
    LISTED("%1\$s, %2\$s"),
    LAST_AND("%1\$s, and %2\$s"),
    LAST_OR("%1\$s, or %2\$s"),
    GROUPED("(%1\$s)"),
}
