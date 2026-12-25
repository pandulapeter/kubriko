/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.ConditionKind
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_add_actor
import kubriko.creator.generated.resources.block_add_to_velocity
import kubriko.creator.generated.resources.block_advance_conversation
import kubriko.creator.generated.resources.block_animate
import kubriko.creator.generated.resources.block_bounce_off_edge
import kubriko.creator.generated.resources.block_bounce_off_other
import kubriko.creator.generated.resources.block_call_block
import kubriko.creator.generated.resources.block_change_number
import kubriko.creator.generated.resources.block_change_number_list
import kubriko.creator.generated.resources.block_change_opacity
import kubriko.creator.generated.resources.block_change_scale
import kubriko.creator.generated.resources.block_change_text_list
import kubriko.creator.generated.resources.block_choice
import kubriko.creator.generated.resources.block_else
import kubriko.creator.generated.resources.block_end
import kubriko.creator.generated.resources.block_end_conversation
import kubriko.creator.generated.resources.block_end_story
import kubriko.creator.generated.resources.block_follow
import kubriko.creator.generated.resources.block_follow_with_camera
import kubriko.creator.generated.resources.block_go_to_beat
import kubriko.creator.generated.resources.block_go_to_scene
import kubriko.creator.generated.resources.block_go_to_section
import kubriko.creator.generated.resources.block_highlight_choice
import kubriko.creator.generated.resources.block_if
import kubriko.creator.generated.resources.block_jump_to
import kubriko.creator.generated.resources.block_keep_away
import kubriko.creator.generated.resources.block_kotlin
import kubriko.creator.generated.resources.block_load_game
import kubriko.creator.generated.resources.block_log
import kubriko.creator.generated.resources.block_move_camera
import kubriko.creator.generated.resources.block_move_in_direction
import kubriko.creator.generated.resources.block_move_towards_nearest
import kubriko.creator.generated.resources.block_move_towards_other
import kubriko.creator.generated.resources.block_move_with_keys
import kubriko.creator.generated.resources.block_note
import kubriko.creator.generated.resources.block_offer_interaction
import kubriko.creator.generated.resources.block_patrol
import kubriko.creator.generated.resources.block_pause_game
import kubriko.creator.generated.resources.block_play_music
import kubriko.creator.generated.resources.block_play_sound
import kubriko.creator.generated.resources.block_remove_other
import kubriko.creator.generated.resources.block_remove_self
import kubriko.creator.generated.resources.block_repeat
import kubriko.creator.generated.resources.block_repeat_forever
import kubriko.creator.generated.resources.block_restart_scene
import kubriko.creator.generated.resources.block_result_number
import kubriko.creator.generated.resources.block_result_text
import kubriko.creator.generated.resources.block_result_toggle
import kubriko.creator.generated.resources.block_run_parent_event
import kubriko.creator.generated.resources.block_save_game
import kubriko.creator.generated.resources.block_say
import kubriko.creator.generated.resources.block_say_aloud
import kubriko.creator.generated.resources.block_section
import kubriko.creator.generated.resources.block_send_event
import kubriko.creator.generated.resources.block_set_animation
import kubriko.creator.generated.resources.block_set_color
import kubriko.creator.generated.resources.block_set_color_property
import kubriko.creator.generated.resources.block_set_frame
import kubriko.creator.generated.resources.block_set_number
import kubriko.creator.generated.resources.block_set_opacity
import kubriko.creator.generated.resources.block_set_scale
import kubriko.creator.generated.resources.block_set_size
import kubriko.creator.generated.resources.block_set_text
import kubriko.creator.generated.resources.block_set_toggle
import kubriko.creator.generated.resources.block_set_velocity
import kubriko.creator.generated.resources.block_shake_camera
import kubriko.creator.generated.resources.block_slow_to_stop
import kubriko.creator.generated.resources.block_start_conversation
import kubriko.creator.generated.resources.block_start_new_game
import kubriko.creator.generated.resources.block_start_routine
import kubriko.creator.generated.resources.block_start_timer
import kubriko.creator.generated.resources.block_stop
import kubriko.creator.generated.resources.block_stop_music
import kubriko.creator.generated.resources.block_stop_routine
import kubriko.creator.generated.resources.block_stop_timer
import kubriko.creator.generated.resources.block_switch_state
import kubriko.creator.generated.resources.block_turn_towards
import kubriko.creator.generated.resources.block_wait
import kubriko.creator.generated.resources.block_wait_for_event
import kubriko.creator.generated.resources.block_wait_until
import kubriko.creator.generated.resources.block_walk_to
import kubriko.creator.generated.resources.block_wander
import kubriko.creator.generated.resources.block_with_actors
import kubriko.creator.generated.resources.block_zoom_camera
import kubriko.creator.generated.resources.condition_actor_count
import kubriko.creator.generated.resources.condition_beat
import kubriko.creator.generated.resources.condition_can_see
import kubriko.creator.generated.resources.condition_cast_member
import kubriko.creator.generated.resources.condition_chance
import kubriko.creator.generated.resources.condition_combined
import kubriko.creator.generated.resources.condition_compare
import kubriko.creator.generated.resources.condition_conversation
import kubriko.creator.generated.resources.condition_distance
import kubriko.creator.generated.resources.condition_in_state
import kubriko.creator.generated.resources.condition_key_held
import kubriko.creator.generated.resources.condition_list_count
import kubriko.creator.generated.resources.condition_lost_actor
import kubriko.creator.generated.resources.condition_number
import kubriko.creator.generated.resources.condition_number_list
import kubriko.creator.generated.resources.condition_paused
import kubriko.creator.generated.resources.condition_result
import kubriko.creator.generated.resources.condition_saved_game
import kubriko.creator.generated.resources.condition_text
import kubriko.creator.generated.resources.condition_text_list
import kubriko.creator.generated.resources.condition_toggle
import kubriko.creator.generated.resources.condition_velocity
import kubriko.creator.generated.resources.property_kind_actor
import kubriko.creator.generated.resources.property_kind_actor_type
import kubriko.creator.generated.resources.property_kind_color
import kubriko.creator.generated.resources.property_kind_key
import kubriko.creator.generated.resources.property_kind_music
import kubriko.creator.generated.resources.property_kind_number
import kubriko.creator.generated.resources.property_kind_number_list
import kubriko.creator.generated.resources.property_kind_place
import kubriko.creator.generated.resources.property_kind_scene
import kubriko.creator.generated.resources.property_kind_sound
import kubriko.creator.generated.resources.property_kind_text
import kubriko.creator.generated.resources.property_kind_text_list
import kubriko.creator.generated.resources.property_kind_toggle
import org.jetbrains.compose.resources.StringResource

internal val BlockKind.title: StringResource
    get() = when (this) {
        BlockKind.SET_VELOCITY -> Res.string.block_set_velocity
        BlockKind.ADD_TO_VELOCITY -> Res.string.block_add_to_velocity
        BlockKind.MOVE_IN_DIRECTION -> Res.string.block_move_in_direction
        BlockKind.MOVE_WITH_KEYS -> Res.string.block_move_with_keys
        BlockKind.SET_COLOR -> Res.string.block_set_color
        BlockKind.SET_OPACITY -> Res.string.block_set_opacity
        BlockKind.CHANGE_OPACITY -> Res.string.block_change_opacity
        BlockKind.SET_SIZE -> Res.string.block_set_size
        BlockKind.SET_SCALE -> Res.string.block_set_scale
        BlockKind.CHANGE_SCALE -> Res.string.block_change_scale
        BlockKind.ANIMATE -> Res.string.block_animate
        BlockKind.STOP -> Res.string.block_stop
        BlockKind.RUN_PARENT_EVENT -> Res.string.block_run_parent_event
        BlockKind.JUMP_TO -> Res.string.block_jump_to
        BlockKind.BOUNCE_OFF_EDGE -> Res.string.block_bounce_off_edge
        BlockKind.REMOVE_SELF -> Res.string.block_remove_self
        BlockKind.BOUNCE_OFF_OTHER -> Res.string.block_bounce_off_other
        BlockKind.REMOVE_OTHER -> Res.string.block_remove_other
        BlockKind.SET_NUMBER -> Res.string.block_set_number
        BlockKind.CHANGE_NUMBER -> Res.string.block_change_number
        BlockKind.SET_TEXT -> Res.string.block_set_text
        BlockKind.SET_TOGGLE -> Res.string.block_set_toggle
        BlockKind.CHANGE_NUMBER_LIST -> Res.string.block_change_number_list
        BlockKind.CHANGE_TEXT_LIST -> Res.string.block_change_text_list
        BlockKind.SET_COLOR_PROPERTY -> Res.string.block_set_color_property
        BlockKind.ADD_ACTOR -> Res.string.block_add_actor
        BlockKind.MOVE_TOWARDS_OTHER -> Res.string.block_move_towards_other
        BlockKind.MOVE_TOWARDS_NEAREST -> Res.string.block_move_towards_nearest
        BlockKind.START_TIMER -> Res.string.block_start_timer
        BlockKind.STOP_TIMER -> Res.string.block_stop_timer
        BlockKind.SWITCH_STATE -> Res.string.block_switch_state
        BlockKind.START_ROUTINE -> Res.string.block_start_routine
        BlockKind.OFFER_INTERACTION -> Res.string.block_offer_interaction
        BlockKind.STOP_ROUTINE -> Res.string.block_stop_routine
        BlockKind.GO_TO_SCENE -> Res.string.block_go_to_scene
        BlockKind.RESTART_SCENE -> Res.string.block_restart_scene
        BlockKind.PAUSE_GAME -> Res.string.block_pause_game
        BlockKind.SAVE_GAME -> Res.string.block_save_game
        BlockKind.LOAD_GAME -> Res.string.block_load_game
        BlockKind.START_NEW_GAME -> Res.string.block_start_new_game
        BlockKind.PLAY_SOUND -> Res.string.block_play_sound
        BlockKind.PLAY_MUSIC -> Res.string.block_play_music
        BlockKind.STOP_MUSIC -> Res.string.block_stop_music
        BlockKind.FOLLOW_WITH_CAMERA -> Res.string.block_follow_with_camera
        BlockKind.MOVE_CAMERA -> Res.string.block_move_camera
        BlockKind.SHAKE_CAMERA -> Res.string.block_shake_camera
        BlockKind.ZOOM_CAMERA -> Res.string.block_zoom_camera
        BlockKind.SET_FRAME -> Res.string.block_set_frame
        BlockKind.SET_ANIMATION -> Res.string.block_set_animation
        BlockKind.IF -> Res.string.block_if
        BlockKind.ELSE -> Res.string.block_else
        BlockKind.REPEAT -> Res.string.block_repeat
        BlockKind.REPEAT_FOREVER -> Res.string.block_repeat_forever
        BlockKind.WAIT -> Res.string.block_wait
        BlockKind.WALK_TO -> Res.string.block_walk_to
        BlockKind.FOLLOW -> Res.string.block_follow
        BlockKind.KEEP_AWAY -> Res.string.block_keep_away
        BlockKind.WANDER -> Res.string.block_wander
        BlockKind.PATROL -> Res.string.block_patrol
        BlockKind.SLOW_TO_STOP -> Res.string.block_slow_to_stop
        BlockKind.TURN_TOWARDS -> Res.string.block_turn_towards
        BlockKind.WAIT_UNTIL -> Res.string.block_wait_until
        BlockKind.WAIT_FOR_EVENT -> Res.string.block_wait_for_event
        BlockKind.GO_TO_BEAT -> Res.string.block_go_to_beat
        BlockKind.END_STORY -> Res.string.block_end_story
        BlockKind.WITH_ACTORS -> Res.string.block_with_actors
        BlockKind.END -> Res.string.block_end
        BlockKind.CALL_BLOCK -> Res.string.block_call_block
        BlockKind.SEND_EVENT -> Res.string.block_send_event
        BlockKind.RESULT_NUMBER -> Res.string.block_result_number
        BlockKind.RESULT_TEXT -> Res.string.block_result_text
        BlockKind.RESULT_TOGGLE -> Res.string.block_result_toggle
        BlockKind.SAY -> Res.string.block_say
        BlockKind.CHOICE -> Res.string.block_choice
        BlockKind.SECTION -> Res.string.block_section
        BlockKind.GO_TO_SECTION -> Res.string.block_go_to_section
        BlockKind.SAY_ALOUD -> Res.string.block_say_aloud
        BlockKind.START_CONVERSATION -> Res.string.block_start_conversation
        BlockKind.END_CONVERSATION -> Res.string.block_end_conversation
        BlockKind.ADVANCE_CONVERSATION -> Res.string.block_advance_conversation
        BlockKind.HIGHLIGHT_CHOICE -> Res.string.block_highlight_choice
        BlockKind.NOTE -> Res.string.block_note
        BlockKind.LOG -> Res.string.block_log
        BlockKind.KOTLIN -> Res.string.block_kotlin
    }

internal val ConditionKind.title: StringResource
    get() = when (this) {
        ConditionKind.NUMBER -> Res.string.condition_number
        ConditionKind.TEXT -> Res.string.condition_text
        ConditionKind.TOGGLE -> Res.string.condition_toggle
        ConditionKind.NUMBER_LIST -> Res.string.condition_number_list
        ConditionKind.TEXT_LIST -> Res.string.condition_text_list
        ConditionKind.LIST_COUNT -> Res.string.condition_list_count
        ConditionKind.KEY_HELD -> Res.string.condition_key_held
        ConditionKind.VELOCITY -> Res.string.condition_velocity
        ConditionKind.ACTOR_COUNT -> Res.string.condition_actor_count
        ConditionKind.DISTANCE -> Res.string.condition_distance
        ConditionKind.CAN_SEE -> Res.string.condition_can_see
        ConditionKind.COMPARE -> Res.string.condition_compare
        ConditionKind.CHANCE -> Res.string.condition_chance
        ConditionKind.PAUSED -> Res.string.condition_paused
        ConditionKind.LOST_ACTOR -> Res.string.condition_lost_actor
        ConditionKind.IN_STATE -> Res.string.condition_in_state
        ConditionKind.RESULT -> Res.string.condition_result
        ConditionKind.CAST_MEMBER -> Res.string.condition_cast_member
        ConditionKind.CONVERSATION -> Res.string.condition_conversation
        ConditionKind.BEAT -> Res.string.condition_beat
        ConditionKind.SAVED_GAME -> Res.string.condition_saved_game
        ConditionKind.COMBINED -> Res.string.condition_combined
    }

internal val PropertyKind.title: StringResource
    get() = when (this) {
        PropertyKind.NUMBER -> Res.string.property_kind_number
        PropertyKind.TEXT -> Res.string.property_kind_text
        PropertyKind.TOGGLE -> Res.string.property_kind_toggle
        PropertyKind.COLOR -> Res.string.property_kind_color
        PropertyKind.ACTOR_TYPE -> Res.string.property_kind_actor_type
        PropertyKind.SOUND -> Res.string.property_kind_sound
        PropertyKind.MUSIC -> Res.string.property_kind_music
        PropertyKind.NUMBER_LIST -> Res.string.property_kind_number_list
        PropertyKind.TEXT_LIST -> Res.string.property_kind_text_list
        PropertyKind.SCENE -> Res.string.property_kind_scene
        PropertyKind.KEY -> Res.string.property_kind_key
        PropertyKind.ACTOR -> Res.string.property_kind_actor
        PropertyKind.PLACE -> Res.string.property_kind_place
    }
