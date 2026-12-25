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
 * What the values Blocks and conditions take read as in their sentences ([SentenceWriter]).
 */
public enum class ValuePhrase(override val english: String) : DomainText {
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
    DISTANCE_TO("the distance to %1\$s"),
    DISTANCE_TO_OTHER("the distance to the other Actor"),
    DIRECTION("the direction to the nearest Actor of %1\$s"),
    DIRECTION_TO("the direction to %1\$s"),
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
    TIME_IN_STATE_OF("the time in the state of %1\$s"),
    TIME_IN_STATE_OF_OTHER("the time in the state of the other Actor of %1\$s"),
    OFFERED("what it is offered"),
    OF_NEAREST("the nearest Actor of %1\$s"),
    THE_OTHER_ACTOR("the other Actor"),
    THIS_ACTOR("this Actor"),
    POINT("the point x %1\$s, y %2\$s"),
    WHERE_IT_STARTED("where it started"),
    MARKER("the Marker named %1\$s"),
    NO_PLACE("no place"),
    ON("on"),
    OFF("off"),
    ARGUMENT("%1\$s set to %2\$s"),
    USUAL("its usual %1\$s"),
    ARROW_KEYS("the arrow keys"),
    WASD("WASD"),
    ARROW_KEYS_AND_WASD("the arrow keys or WASD"),
    SCALE("the scale from %1\$s to %2\$s"),
    OPACITY("the opacity from %1\$s to %2\$s percent"),
    COLOR("the color from %1\$s to %2\$s"),
    POSITION_BY("the position by x %1\$s, y %2\$s"),
    POSITION_TO("the position to x %1\$s, y %2\$s"),
    DIRECTION_OF("the direction %1\$s"),
    ONE_SECOND("%1\$s second"),
    SECONDS("%1\$s seconds"),
    ONE_UNIT("%1\$s unit"),
    UNITS("%1\$s units"),
    ONE_MILLISECOND("%1\$s millisecond"),
    MILLISECONDS("%1\$s milliseconds"),
    ONE_TIME("%1\$s time"),
    TIMES("%1\$s times"),
    ONE_DEGREE("%1\$s degree"),
    DEGREES("%1\$s degrees"),
    EVENLY("evenly"),
    STARTING_SLOWLY("starting slowly"),
    ENDING_SLOWLY("ending slowly"),
    STARTING_AND_ENDING_SLOWLY("starting and ending slowly"),
}
