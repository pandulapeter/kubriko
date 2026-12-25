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

import com.pandulapeter.kubrikoCreator.actors.sentences.ValuePhrase
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.value_phrase_actor_count
import kubriko.creator.generated.resources.value_phrase_actors_within
import kubriko.creator.generated.resources.value_phrase_argument
import kubriko.creator.generated.resources.value_phrase_arrow_keys
import kubriko.creator.generated.resources.value_phrase_arrow_keys_and_wasd
import kubriko.creator.generated.resources.value_phrase_bottom_edge
import kubriko.creator.generated.resources.value_phrase_color
import kubriko.creator.generated.resources.value_phrase_count
import kubriko.creator.generated.resources.value_phrase_degrees
import kubriko.creator.generated.resources.value_phrase_direction
import kubriko.creator.generated.resources.value_phrase_direction_of
import kubriko.creator.generated.resources.value_phrase_direction_to
import kubriko.creator.generated.resources.value_phrase_direction_to_other
import kubriko.creator.generated.resources.value_phrase_distance
import kubriko.creator.generated.resources.value_phrase_distance_to
import kubriko.creator.generated.resources.value_phrase_distance_to_other
import kubriko.creator.generated.resources.value_phrase_ending_slowly
import kubriko.creator.generated.resources.value_phrase_evenly
import kubriko.creator.generated.resources.value_phrase_horizontal_velocity
import kubriko.creator.generated.resources.value_phrase_item
import kubriko.creator.generated.resources.value_phrase_left_edge
import kubriko.creator.generated.resources.value_phrase_marker
import kubriko.creator.generated.resources.value_phrase_milliseconds
import kubriko.creator.generated.resources.value_phrase_minus
import kubriko.creator.generated.resources.value_phrase_no_place
import kubriko.creator.generated.resources.value_phrase_of_nearest
import kubriko.creator.generated.resources.value_phrase_of_owner
import kubriko.creator.generated.resources.value_phrase_off
import kubriko.creator.generated.resources.value_phrase_offered
import kubriko.creator.generated.resources.value_phrase_on
import kubriko.creator.generated.resources.value_phrase_one_degree
import kubriko.creator.generated.resources.value_phrase_one_millisecond
import kubriko.creator.generated.resources.value_phrase_one_second
import kubriko.creator.generated.resources.value_phrase_one_time
import kubriko.creator.generated.resources.value_phrase_one_unit
import kubriko.creator.generated.resources.value_phrase_opacity
import kubriko.creator.generated.resources.value_phrase_plus
import kubriko.creator.generated.resources.value_phrase_point
import kubriko.creator.generated.resources.value_phrase_position_by
import kubriko.creator.generated.resources.value_phrase_position_to
import kubriko.creator.generated.resources.value_phrase_quoted
import kubriko.creator.generated.resources.value_phrase_random
import kubriko.creator.generated.resources.value_phrase_random_whole
import kubriko.creator.generated.resources.value_phrase_result
import kubriko.creator.generated.resources.value_phrase_right_edge
import kubriko.creator.generated.resources.value_phrase_scale
import kubriko.creator.generated.resources.value_phrase_seconds
import kubriko.creator.generated.resources.value_phrase_starting_and_ending_slowly
import kubriko.creator.generated.resources.value_phrase_starting_slowly
import kubriko.creator.generated.resources.value_phrase_the_other_actor
import kubriko.creator.generated.resources.value_phrase_this_actor
import kubriko.creator.generated.resources.value_phrase_time_in_state
import kubriko.creator.generated.resources.value_phrase_time_in_state_of
import kubriko.creator.generated.resources.value_phrase_time_in_state_of_other
import kubriko.creator.generated.resources.value_phrase_times
import kubriko.creator.generated.resources.value_phrase_top_edge
import kubriko.creator.generated.resources.value_phrase_units
import kubriko.creator.generated.resources.value_phrase_usual
import kubriko.creator.generated.resources.value_phrase_vertical_velocity
import kubriko.creator.generated.resources.value_phrase_wasd
import kubriko.creator.generated.resources.value_phrase_where_it_started
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [ValuePhrase].
 */
internal fun ValuePhrase.toResource(): StringResource = when (this) {
    ValuePhrase.OF_OWNER -> Res.string.value_phrase_of_owner
    ValuePhrase.QUOTED -> Res.string.value_phrase_quoted
    ValuePhrase.RESULT -> Res.string.value_phrase_result
    ValuePhrase.COUNT -> Res.string.value_phrase_count
    ValuePhrase.ITEM -> Res.string.value_phrase_item
    ValuePhrase.HORIZONTAL_VELOCITY -> Res.string.value_phrase_horizontal_velocity
    ValuePhrase.VERTICAL_VELOCITY -> Res.string.value_phrase_vertical_velocity
    ValuePhrase.ACTOR_COUNT -> Res.string.value_phrase_actor_count
    ValuePhrase.ACTORS_WITHIN -> Res.string.value_phrase_actors_within
    ValuePhrase.DISTANCE -> Res.string.value_phrase_distance
    ValuePhrase.DISTANCE_TO -> Res.string.value_phrase_distance_to
    ValuePhrase.DIRECTION_TO -> Res.string.value_phrase_direction_to
    ValuePhrase.TIME_IN_STATE_OF -> Res.string.value_phrase_time_in_state_of
    ValuePhrase.DISTANCE_TO_OTHER -> Res.string.value_phrase_distance_to_other
    ValuePhrase.DIRECTION -> Res.string.value_phrase_direction
    ValuePhrase.DIRECTION_TO_OTHER -> Res.string.value_phrase_direction_to_other
    ValuePhrase.RANDOM -> Res.string.value_phrase_random
    ValuePhrase.RANDOM_WHOLE -> Res.string.value_phrase_random_whole
    ValuePhrase.LEFT_EDGE -> Res.string.value_phrase_left_edge
    ValuePhrase.RIGHT_EDGE -> Res.string.value_phrase_right_edge
    ValuePhrase.TOP_EDGE -> Res.string.value_phrase_top_edge
    ValuePhrase.BOTTOM_EDGE -> Res.string.value_phrase_bottom_edge
    ValuePhrase.PLUS -> Res.string.value_phrase_plus
    ValuePhrase.MINUS -> Res.string.value_phrase_minus
    ValuePhrase.TIME_IN_STATE -> Res.string.value_phrase_time_in_state
    ValuePhrase.TIME_IN_STATE_OF_OTHER -> Res.string.value_phrase_time_in_state_of_other
    ValuePhrase.OFFERED -> Res.string.value_phrase_offered
    ValuePhrase.OF_NEAREST -> Res.string.value_phrase_of_nearest
    ValuePhrase.THE_OTHER_ACTOR -> Res.string.value_phrase_the_other_actor
    ValuePhrase.THIS_ACTOR -> Res.string.value_phrase_this_actor
    ValuePhrase.POINT -> Res.string.value_phrase_point
    ValuePhrase.WHERE_IT_STARTED -> Res.string.value_phrase_where_it_started
    ValuePhrase.MARKER -> Res.string.value_phrase_marker
    ValuePhrase.NO_PLACE -> Res.string.value_phrase_no_place
    ValuePhrase.ON -> Res.string.value_phrase_on
    ValuePhrase.OFF -> Res.string.value_phrase_off
    ValuePhrase.ARGUMENT -> Res.string.value_phrase_argument
    ValuePhrase.USUAL -> Res.string.value_phrase_usual
    ValuePhrase.ARROW_KEYS -> Res.string.value_phrase_arrow_keys
    ValuePhrase.WASD -> Res.string.value_phrase_wasd
    ValuePhrase.ARROW_KEYS_AND_WASD -> Res.string.value_phrase_arrow_keys_and_wasd
    ValuePhrase.SCALE -> Res.string.value_phrase_scale
    ValuePhrase.OPACITY -> Res.string.value_phrase_opacity
    ValuePhrase.COLOR -> Res.string.value_phrase_color
    ValuePhrase.POSITION_BY -> Res.string.value_phrase_position_by
    ValuePhrase.POSITION_TO -> Res.string.value_phrase_position_to
    ValuePhrase.DIRECTION_OF -> Res.string.value_phrase_direction_of
    ValuePhrase.ONE_SECOND -> Res.string.value_phrase_one_second
    ValuePhrase.SECONDS -> Res.string.value_phrase_seconds
    ValuePhrase.ONE_UNIT -> Res.string.value_phrase_one_unit
    ValuePhrase.UNITS -> Res.string.value_phrase_units
    ValuePhrase.ONE_MILLISECOND -> Res.string.value_phrase_one_millisecond
    ValuePhrase.MILLISECONDS -> Res.string.value_phrase_milliseconds
    ValuePhrase.ONE_TIME -> Res.string.value_phrase_one_time
    ValuePhrase.TIMES -> Res.string.value_phrase_times
    ValuePhrase.ONE_DEGREE -> Res.string.value_phrase_one_degree
    ValuePhrase.DEGREES -> Res.string.value_phrase_degrees
    ValuePhrase.EVENLY -> Res.string.value_phrase_evenly
    ValuePhrase.STARTING_SLOWLY -> Res.string.value_phrase_starting_slowly
    ValuePhrase.ENDING_SLOWLY -> Res.string.value_phrase_ending_slowly
    ValuePhrase.STARTING_AND_ENDING_SLOWLY -> Res.string.value_phrase_starting_and_ending_slowly
}
