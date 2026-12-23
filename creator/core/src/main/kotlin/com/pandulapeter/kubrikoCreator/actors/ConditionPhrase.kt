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

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * What the sentence a condition reads as ([sentence]) is put together from: the conditions themselves, how several are
 * joined, and the values they compare.
 */
public enum class ConditionPhrase(override val english: String) : DomainText {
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
    SIGHT_BLOCKED("%1\$s, with no Actor of %2\$s in between"),
    CHANCE("a chance of %1\$s percent comes up"),
    PAUSED("the game is paused"),
    NOT_PAUSED("the game isn't paused"),
    LOST("the Actor the last moving Block went after was gone"),
    NOT_LOST("the Actor the last moving Block went after was still there"),
    IN_STATE("it is in the state %1\$s"),
    NOT_IN_STATE("it isn't in the state %1\$s"),
    OTHER_IN_STATE("the other Actor is of %1\$s, in the state %2\$s"),
    OTHER_NOT_IN_STATE("the other Actor isn't of %1\$s in the state %2\$s"),
    AND("%1\$s and %2\$s"),
    OR("%1\$s or %2\$s"),
    LISTED("%1\$s, %2\$s"),
    LAST_AND("%1\$s, and %2\$s"),
    LAST_OR("%1\$s, or %2\$s"),
    GROUPED("(%1\$s)"),
    OF_OWNER("%1\$s of %2\$s"),
    QUOTED("“%1\$s”"),
    RESULT("the result of %1\$s"),
    COUNT("the number of items of %1\$s"),
    ITEM("the item of %1\$s at %2\$s"),
    HORIZONTAL_VELOCITY("the horizontal velocity"),
    VERTICAL_VELOCITY("the vertical velocity"),
    ACTOR_COUNT("the number of Actors of %1\$s"),
    ACTORS_WITHIN("the number of Actors of %1\$s within %2\$s"),
    DISTANCE("the distance to the nearest Actor of %1\$s"),
    DISTANCE_TO_OTHER("the distance to the other Actor"),
    DIRECTION("the direction to the nearest Actor of %1\$s"),
    DIRECTION_TO_OTHER("the direction to the other Actor"),
    RANDOM("a random number from %1\$s to %2\$s"),
    RANDOM_WHOLE("a random whole number from %1\$s to %2\$s"),
    LEFT_EDGE("the left edge"),
    RIGHT_EDGE("the right edge"),
    TOP_EDGE("the top edge"),
    BOTTOM_EDGE("the bottom edge"),
    PLUS("%1\$s + %2\$s"),
    MINUS("%1\$s - %2\$s"),
    TIME_IN_STATE("its time in the state"),
    TIME_IN_STATE_OF_OTHER("the other Actor's time in the state"),
    OFFERED("what it is offered"),
}
