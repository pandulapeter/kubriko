/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.texts

import com.pandulapeter.kubrikoCreator.actors.ConditionPhrase
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.condition_phrase_actor_count
import kubriko.creator.generated.resources.condition_phrase_actors_within
import kubriko.creator.generated.resources.condition_phrase_alike
import kubriko.creator.generated.resources.condition_phrase_and
import kubriko.creator.generated.resources.condition_phrase_at_least
import kubriko.creator.generated.resources.condition_phrase_at_most
import kubriko.creator.generated.resources.condition_phrase_bottom_edge
import kubriko.creator.generated.resources.condition_phrase_can_see
import kubriko.creator.generated.resources.condition_phrase_can_see_angle
import kubriko.creator.generated.resources.condition_phrase_chance
import kubriko.creator.generated.resources.condition_phrase_count
import kubriko.creator.generated.resources.condition_phrase_direction
import kubriko.creator.generated.resources.condition_phrase_direction_to_other
import kubriko.creator.generated.resources.condition_phrase_distance
import kubriko.creator.generated.resources.condition_phrase_distance_to_other
import kubriko.creator.generated.resources.condition_phrase_grouped
import kubriko.creator.generated.resources.condition_phrase_held
import kubriko.creator.generated.resources.condition_phrase_holds
import kubriko.creator.generated.resources.condition_phrase_holds_not
import kubriko.creator.generated.resources.condition_phrase_horizontal_velocity
import kubriko.creator.generated.resources.condition_phrase_in_state
import kubriko.creator.generated.resources.condition_phrase_item
import kubriko.creator.generated.resources.condition_phrase_last_and
import kubriko.creator.generated.resources.condition_phrase_last_or
import kubriko.creator.generated.resources.condition_phrase_left_edge
import kubriko.creator.generated.resources.condition_phrase_less
import kubriko.creator.generated.resources.condition_phrase_listed
import kubriko.creator.generated.resources.condition_phrase_lost
import kubriko.creator.generated.resources.condition_phrase_minus
import kubriko.creator.generated.resources.condition_phrase_more
import kubriko.creator.generated.resources.condition_phrase_not_held
import kubriko.creator.generated.resources.condition_phrase_not_in_state
import kubriko.creator.generated.resources.condition_phrase_not_lost
import kubriko.creator.generated.resources.condition_phrase_not_paused
import kubriko.creator.generated.resources.condition_phrase_not_same
import kubriko.creator.generated.resources.condition_phrase_nothing
import kubriko.creator.generated.resources.condition_phrase_of_owner
import kubriko.creator.generated.resources.condition_phrase_off
import kubriko.creator.generated.resources.condition_phrase_offered
import kubriko.creator.generated.resources.condition_phrase_on
import kubriko.creator.generated.resources.condition_phrase_or
import kubriko.creator.generated.resources.condition_phrase_other_in_state
import kubriko.creator.generated.resources.condition_phrase_other_not_in_state
import kubriko.creator.generated.resources.condition_phrase_paused
import kubriko.creator.generated.resources.condition_phrase_plus
import kubriko.creator.generated.resources.condition_phrase_quoted
import kubriko.creator.generated.resources.condition_phrase_random
import kubriko.creator.generated.resources.condition_phrase_random_whole
import kubriko.creator.generated.resources.condition_phrase_result
import kubriko.creator.generated.resources.condition_phrase_right_edge
import kubriko.creator.generated.resources.condition_phrase_same
import kubriko.creator.generated.resources.condition_phrase_sight_blocked
import kubriko.creator.generated.resources.condition_phrase_time_in_state
import kubriko.creator.generated.resources.condition_phrase_time_in_state_of_other
import kubriko.creator.generated.resources.condition_phrase_top_edge
import kubriko.creator.generated.resources.condition_phrase_vertical_velocity
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [ConditionPhrase].
 */
internal fun ConditionPhrase.toResource(): StringResource = when (this) {
    ConditionPhrase.NOTHING -> Res.string.condition_phrase_nothing
    ConditionPhrase.LESS -> Res.string.condition_phrase_less
    ConditionPhrase.AT_MOST -> Res.string.condition_phrase_at_most
    ConditionPhrase.SAME -> Res.string.condition_phrase_same
    ConditionPhrase.NOT_SAME -> Res.string.condition_phrase_not_same
    ConditionPhrase.AT_LEAST -> Res.string.condition_phrase_at_least
    ConditionPhrase.MORE -> Res.string.condition_phrase_more
    ConditionPhrase.ON -> Res.string.condition_phrase_on
    ConditionPhrase.OFF -> Res.string.condition_phrase_off
    ConditionPhrase.ALIKE -> Res.string.condition_phrase_alike
    ConditionPhrase.HOLDS -> Res.string.condition_phrase_holds
    ConditionPhrase.HOLDS_NOT -> Res.string.condition_phrase_holds_not
    ConditionPhrase.HELD -> Res.string.condition_phrase_held
    ConditionPhrase.NOT_HELD -> Res.string.condition_phrase_not_held
    ConditionPhrase.CAN_SEE -> Res.string.condition_phrase_can_see
    ConditionPhrase.CAN_SEE_ANGLE -> Res.string.condition_phrase_can_see_angle
    ConditionPhrase.SIGHT_BLOCKED -> Res.string.condition_phrase_sight_blocked
    ConditionPhrase.CHANCE -> Res.string.condition_phrase_chance
    ConditionPhrase.PAUSED -> Res.string.condition_phrase_paused
    ConditionPhrase.NOT_PAUSED -> Res.string.condition_phrase_not_paused
    ConditionPhrase.LOST -> Res.string.condition_phrase_lost
    ConditionPhrase.NOT_LOST -> Res.string.condition_phrase_not_lost
    ConditionPhrase.IN_STATE -> Res.string.condition_phrase_in_state
    ConditionPhrase.NOT_IN_STATE -> Res.string.condition_phrase_not_in_state
    ConditionPhrase.OTHER_IN_STATE -> Res.string.condition_phrase_other_in_state
    ConditionPhrase.OTHER_NOT_IN_STATE -> Res.string.condition_phrase_other_not_in_state
    ConditionPhrase.AND -> Res.string.condition_phrase_and
    ConditionPhrase.OR -> Res.string.condition_phrase_or
    ConditionPhrase.LISTED -> Res.string.condition_phrase_listed
    ConditionPhrase.LAST_AND -> Res.string.condition_phrase_last_and
    ConditionPhrase.LAST_OR -> Res.string.condition_phrase_last_or
    ConditionPhrase.GROUPED -> Res.string.condition_phrase_grouped
    ConditionPhrase.OF_OWNER -> Res.string.condition_phrase_of_owner
    ConditionPhrase.QUOTED -> Res.string.condition_phrase_quoted
    ConditionPhrase.RESULT -> Res.string.condition_phrase_result
    ConditionPhrase.COUNT -> Res.string.condition_phrase_count
    ConditionPhrase.ITEM -> Res.string.condition_phrase_item
    ConditionPhrase.HORIZONTAL_VELOCITY -> Res.string.condition_phrase_horizontal_velocity
    ConditionPhrase.VERTICAL_VELOCITY -> Res.string.condition_phrase_vertical_velocity
    ConditionPhrase.ACTOR_COUNT -> Res.string.condition_phrase_actor_count
    ConditionPhrase.ACTORS_WITHIN -> Res.string.condition_phrase_actors_within
    ConditionPhrase.DISTANCE -> Res.string.condition_phrase_distance
    ConditionPhrase.DISTANCE_TO_OTHER -> Res.string.condition_phrase_distance_to_other
    ConditionPhrase.DIRECTION -> Res.string.condition_phrase_direction
    ConditionPhrase.DIRECTION_TO_OTHER -> Res.string.condition_phrase_direction_to_other
    ConditionPhrase.RANDOM -> Res.string.condition_phrase_random
    ConditionPhrase.RANDOM_WHOLE -> Res.string.condition_phrase_random_whole
    ConditionPhrase.LEFT_EDGE -> Res.string.condition_phrase_left_edge
    ConditionPhrase.RIGHT_EDGE -> Res.string.condition_phrase_right_edge
    ConditionPhrase.TOP_EDGE -> Res.string.condition_phrase_top_edge
    ConditionPhrase.BOTTOM_EDGE -> Res.string.condition_phrase_bottom_edge
    ConditionPhrase.PLUS -> Res.string.condition_phrase_plus
    ConditionPhrase.MINUS -> Res.string.condition_phrase_minus
    ConditionPhrase.TIME_IN_STATE -> Res.string.condition_phrase_time_in_state
    ConditionPhrase.TIME_IN_STATE_OF_OTHER -> Res.string.condition_phrase_time_in_state_of_other
    ConditionPhrase.OFFERED -> Res.string.condition_phrase_offered
}
