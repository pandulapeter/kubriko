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

import com.pandulapeter.kubrikoCreator.actors.sentences.BlockPhrase
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_phrase_add_actor
import kubriko.creator.generated.resources.block_phrase_add_actor_relative
import kubriko.creator.generated.resources.block_phrase_add_member
import kubriko.creator.generated.resources.block_phrase_add_member_relative
import kubriko.creator.generated.resources.block_phrase_add_to_velocity
import kubriko.creator.generated.resources.block_phrase_advance_conversation
import kubriko.creator.generated.resources.block_phrase_animate
import kubriko.creator.generated.resources.block_phrase_animate_removing
import kubriko.creator.generated.resources.block_phrase_at_volume
import kubriko.creator.generated.resources.block_phrase_bounce_off_edge
import kubriko.creator.generated.resources.block_phrase_bounce_off_other
import kubriko.creator.generated.resources.block_phrase_call
import kubriko.creator.generated.resources.block_phrase_change_number
import kubriko.creator.generated.resources.block_phrase_change_opacity
import kubriko.creator.generated.resources.block_phrase_change_scale
import kubriko.creator.generated.resources.block_phrase_checked_every
import kubriko.creator.generated.resources.block_phrase_choice
import kubriko.creator.generated.resources.block_phrase_else
import kubriko.creator.generated.resources.block_phrase_end
import kubriko.creator.generated.resources.block_phrase_end_conversation
import kubriko.creator.generated.resources.block_phrase_end_story
import kubriko.creator.generated.resources.block_phrase_follow
import kubriko.creator.generated.resources.block_phrase_follow_with_camera
import kubriko.creator.generated.resources.block_phrase_go_to_beat
import kubriko.creator.generated.resources.block_phrase_go_to_scene
import kubriko.creator.generated.resources.block_phrase_go_to_section
import kubriko.creator.generated.resources.block_phrase_highlight_choice
import kubriko.creator.generated.resources.block_phrase_if
import kubriko.creator.generated.resources.block_phrase_jump_to
import kubriko.creator.generated.resources.block_phrase_keep_away
import kubriko.creator.generated.resources.block_phrase_kotlin
import kubriko.creator.generated.resources.block_phrase_list_add
import kubriko.creator.generated.resources.block_phrase_list_clear
import kubriko.creator.generated.resources.block_phrase_list_remove
import kubriko.creator.generated.resources.block_phrase_list_remove_first
import kubriko.creator.generated.resources.block_phrase_list_remove_last
import kubriko.creator.generated.resources.block_phrase_load_game
import kubriko.creator.generated.resources.block_phrase_log
import kubriko.creator.generated.resources.block_phrase_move_camera
import kubriko.creator.generated.resources.block_phrase_move_in_direction
import kubriko.creator.generated.resources.block_phrase_move_towards
import kubriko.creator.generated.resources.block_phrase_move_towards_nearest
import kubriko.creator.generated.resources.block_phrase_move_towards_other
import kubriko.creator.generated.resources.block_phrase_move_with_keys
import kubriko.creator.generated.resources.block_phrase_move_with_keys_diagonally
import kubriko.creator.generated.resources.block_phrase_narrator
import kubriko.creator.generated.resources.block_phrase_note
import kubriko.creator.generated.resources.block_phrase_offer_interaction
import kubriko.creator.generated.resources.block_phrase_on_other
import kubriko.creator.generated.resources.block_phrase_other_speaker
import kubriko.creator.generated.resources.block_phrase_patrol
import kubriko.creator.generated.resources.block_phrase_pause_game
import kubriko.creator.generated.resources.block_phrase_pause_or_resume_game
import kubriko.creator.generated.resources.block_phrase_play_music
import kubriko.creator.generated.resources.block_phrase_play_music_once
import kubriko.creator.generated.resources.block_phrase_play_sound
import kubriko.creator.generated.resources.block_phrase_player
import kubriko.creator.generated.resources.block_phrase_remove_other
import kubriko.creator.generated.resources.block_phrase_remove_self
import kubriko.creator.generated.resources.block_phrase_repeat
import kubriko.creator.generated.resources.block_phrase_repeat_forever
import kubriko.creator.generated.resources.block_phrase_restart_scene
import kubriko.creator.generated.resources.block_phrase_resume_game
import kubriko.creator.generated.resources.block_phrase_run_parent_event
import kubriko.creator.generated.resources.block_phrase_save_game
import kubriko.creator.generated.resources.block_phrase_say
import kubriko.creator.generated.resources.block_phrase_say_aloud
import kubriko.creator.generated.resources.block_phrase_say_for
import kubriko.creator.generated.resources.block_phrase_section
import kubriko.creator.generated.resources.block_phrase_send_to_everyone
import kubriko.creator.generated.resources.block_phrase_send_to_member
import kubriko.creator.generated.resources.block_phrase_send_to_other
import kubriko.creator.generated.resources.block_phrase_send_to_this
import kubriko.creator.generated.resources.block_phrase_send_to_type
import kubriko.creator.generated.resources.block_phrase_set
import kubriko.creator.generated.resources.block_phrase_set_animation
import kubriko.creator.generated.resources.block_phrase_set_animation_once
import kubriko.creator.generated.resources.block_phrase_set_color
import kubriko.creator.generated.resources.block_phrase_set_frame
import kubriko.creator.generated.resources.block_phrase_set_opacity
import kubriko.creator.generated.resources.block_phrase_set_scale
import kubriko.creator.generated.resources.block_phrase_set_size
import kubriko.creator.generated.resources.block_phrase_set_velocity
import kubriko.creator.generated.resources.block_phrase_shake_camera
import kubriko.creator.generated.resources.block_phrase_slow_to_stop
import kubriko.creator.generated.resources.block_phrase_start_conversation
import kubriko.creator.generated.resources.block_phrase_start_conversation_with_other
import kubriko.creator.generated.resources.block_phrase_start_conversation_with_this
import kubriko.creator.generated.resources.block_phrase_start_new_game
import kubriko.creator.generated.resources.block_phrase_start_routine
import kubriko.creator.generated.resources.block_phrase_start_routine_again
import kubriko.creator.generated.resources.block_phrase_start_timer
import kubriko.creator.generated.resources.block_phrase_start_timer_repeating
import kubriko.creator.generated.resources.block_phrase_stop
import kubriko.creator.generated.resources.block_phrase_stop_music
import kubriko.creator.generated.resources.block_phrase_stop_routine
import kubriko.creator.generated.resources.block_phrase_stop_timer
import kubriko.creator.generated.resources.block_phrase_switch_state
import kubriko.creator.generated.resources.block_phrase_switch_state_kept
import kubriko.creator.generated.resources.block_phrase_turn_as
import kubriko.creator.generated.resources.block_phrase_turn_off
import kubriko.creator.generated.resources.block_phrase_turn_on
import kubriko.creator.generated.resources.block_phrase_turn_towards
import kubriko.creator.generated.resources.block_phrase_wait
import kubriko.creator.generated.resources.block_phrase_wait_for_event
import kubriko.creator.generated.resources.block_phrase_wait_until
import kubriko.creator.generated.resources.block_phrase_walk_to
import kubriko.creator.generated.resources.block_phrase_wander
import kubriko.creator.generated.resources.block_phrase_when
import kubriko.creator.generated.resources.block_phrase_with_arguments
import kubriko.creator.generated.resources.block_phrase_with_every
import kubriko.creator.generated.resources.block_phrase_with_member
import kubriko.creator.generated.resources.block_phrase_with_named
import kubriko.creator.generated.resources.block_phrase_with_nearest
import kubriko.creator.generated.resources.block_phrase_with_random
import kubriko.creator.generated.resources.block_phrase_work_out
import kubriko.creator.generated.resources.block_phrase_zoom_camera
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [BlockPhrase].
 */
internal fun BlockPhrase.toResource(): StringResource = when (this) {
    BlockPhrase.SET_VELOCITY -> Res.string.block_phrase_set_velocity
    BlockPhrase.ADD_TO_VELOCITY -> Res.string.block_phrase_add_to_velocity
    BlockPhrase.MOVE_IN_DIRECTION -> Res.string.block_phrase_move_in_direction
    BlockPhrase.MOVE_WITH_KEYS -> Res.string.block_phrase_move_with_keys
    BlockPhrase.MOVE_WITH_KEYS_DIAGONALLY -> Res.string.block_phrase_move_with_keys_diagonally
    BlockPhrase.STOP -> Res.string.block_phrase_stop
    BlockPhrase.RUN_PARENT_EVENT -> Res.string.block_phrase_run_parent_event
    BlockPhrase.JUMP_TO -> Res.string.block_phrase_jump_to
    BlockPhrase.BOUNCE_OFF_EDGE -> Res.string.block_phrase_bounce_off_edge
    BlockPhrase.REMOVE_SELF -> Res.string.block_phrase_remove_self
    BlockPhrase.BOUNCE_OFF_OTHER -> Res.string.block_phrase_bounce_off_other
    BlockPhrase.REMOVE_OTHER -> Res.string.block_phrase_remove_other
    BlockPhrase.SET -> Res.string.block_phrase_set
    BlockPhrase.CHANGE_NUMBER -> Res.string.block_phrase_change_number
    BlockPhrase.TURN_ON -> Res.string.block_phrase_turn_on
    BlockPhrase.TURN_OFF -> Res.string.block_phrase_turn_off
    BlockPhrase.TURN_AS -> Res.string.block_phrase_turn_as
    BlockPhrase.LIST_ADD -> Res.string.block_phrase_list_add
    BlockPhrase.LIST_REMOVE -> Res.string.block_phrase_list_remove
    BlockPhrase.LIST_REMOVE_FIRST -> Res.string.block_phrase_list_remove_first
    BlockPhrase.LIST_REMOVE_LAST -> Res.string.block_phrase_list_remove_last
    BlockPhrase.LIST_CLEAR -> Res.string.block_phrase_list_clear
    BlockPhrase.ADD_ACTOR -> Res.string.block_phrase_add_actor
    BlockPhrase.ADD_MEMBER -> Res.string.block_phrase_add_member
    BlockPhrase.ADD_MEMBER_RELATIVE -> Res.string.block_phrase_add_member_relative
    BlockPhrase.MOVE_TOWARDS -> Res.string.block_phrase_move_towards
    BlockPhrase.WITH_MEMBER -> Res.string.block_phrase_with_member
    BlockPhrase.SEND_TO_MEMBER -> Res.string.block_phrase_send_to_member
    BlockPhrase.ADD_ACTOR_RELATIVE -> Res.string.block_phrase_add_actor_relative
    BlockPhrase.MOVE_TOWARDS_NEAREST -> Res.string.block_phrase_move_towards_nearest
    BlockPhrase.MOVE_TOWARDS_OTHER -> Res.string.block_phrase_move_towards_other
    BlockPhrase.WALK_TO -> Res.string.block_phrase_walk_to
    BlockPhrase.FOLLOW -> Res.string.block_phrase_follow
    BlockPhrase.KEEP_AWAY -> Res.string.block_phrase_keep_away
    BlockPhrase.WANDER -> Res.string.block_phrase_wander
    BlockPhrase.PATROL -> Res.string.block_phrase_patrol
    BlockPhrase.TURN_TOWARDS -> Res.string.block_phrase_turn_towards
    BlockPhrase.SLOW_TO_STOP -> Res.string.block_phrase_slow_to_stop
    BlockPhrase.WAIT -> Res.string.block_phrase_wait
    BlockPhrase.WAIT_UNTIL -> Res.string.block_phrase_wait_until
    BlockPhrase.START_TIMER -> Res.string.block_phrase_start_timer
    BlockPhrase.START_TIMER_REPEATING -> Res.string.block_phrase_start_timer_repeating
    BlockPhrase.STOP_TIMER -> Res.string.block_phrase_stop_timer
    BlockPhrase.SWITCH_STATE -> Res.string.block_phrase_switch_state
    BlockPhrase.SWITCH_STATE_KEPT -> Res.string.block_phrase_switch_state_kept
    BlockPhrase.START_ROUTINE -> Res.string.block_phrase_start_routine
    BlockPhrase.START_ROUTINE_AGAIN -> Res.string.block_phrase_start_routine_again
    BlockPhrase.STOP_ROUTINE -> Res.string.block_phrase_stop_routine
    BlockPhrase.OFFER_INTERACTION -> Res.string.block_phrase_offer_interaction
    BlockPhrase.GO_TO_SCENE -> Res.string.block_phrase_go_to_scene
    BlockPhrase.RESTART_SCENE -> Res.string.block_phrase_restart_scene
    BlockPhrase.SAVE_GAME -> Res.string.block_phrase_save_game
    BlockPhrase.LOAD_GAME -> Res.string.block_phrase_load_game
    BlockPhrase.START_NEW_GAME -> Res.string.block_phrase_start_new_game
    BlockPhrase.PAUSE_GAME -> Res.string.block_phrase_pause_game
    BlockPhrase.RESUME_GAME -> Res.string.block_phrase_resume_game
    BlockPhrase.PAUSE_OR_RESUME_GAME -> Res.string.block_phrase_pause_or_resume_game
    BlockPhrase.PLAY_SOUND -> Res.string.block_phrase_play_sound
    BlockPhrase.PLAY_MUSIC -> Res.string.block_phrase_play_music
    BlockPhrase.PLAY_MUSIC_ONCE -> Res.string.block_phrase_play_music_once
    BlockPhrase.AT_VOLUME -> Res.string.block_phrase_at_volume
    BlockPhrase.STOP_MUSIC -> Res.string.block_phrase_stop_music
    BlockPhrase.FOLLOW_WITH_CAMERA -> Res.string.block_phrase_follow_with_camera
    BlockPhrase.MOVE_CAMERA -> Res.string.block_phrase_move_camera
    BlockPhrase.SHAKE_CAMERA -> Res.string.block_phrase_shake_camera
    BlockPhrase.ZOOM_CAMERA -> Res.string.block_phrase_zoom_camera
    BlockPhrase.SET_FRAME -> Res.string.block_phrase_set_frame
    BlockPhrase.SET_ANIMATION -> Res.string.block_phrase_set_animation
    BlockPhrase.SET_ANIMATION_ONCE -> Res.string.block_phrase_set_animation_once
    BlockPhrase.SET_COLOR -> Res.string.block_phrase_set_color
    BlockPhrase.SET_OPACITY -> Res.string.block_phrase_set_opacity
    BlockPhrase.CHANGE_OPACITY -> Res.string.block_phrase_change_opacity
    BlockPhrase.SET_SIZE -> Res.string.block_phrase_set_size
    BlockPhrase.SET_SCALE -> Res.string.block_phrase_set_scale
    BlockPhrase.CHANGE_SCALE -> Res.string.block_phrase_change_scale
    BlockPhrase.ANIMATE -> Res.string.block_phrase_animate
    BlockPhrase.ANIMATE_REMOVING -> Res.string.block_phrase_animate_removing
    BlockPhrase.IF -> Res.string.block_phrase_if
    BlockPhrase.WHEN -> Res.string.block_phrase_when
    BlockPhrase.CHECKED_EVERY -> Res.string.block_phrase_checked_every
    BlockPhrase.ELSE -> Res.string.block_phrase_else
    BlockPhrase.REPEAT -> Res.string.block_phrase_repeat
    BlockPhrase.REPEAT_FOREVER -> Res.string.block_phrase_repeat_forever
    BlockPhrase.WITH_EVERY -> Res.string.block_phrase_with_every
    BlockPhrase.WITH_NEAREST -> Res.string.block_phrase_with_nearest
    BlockPhrase.WITH_RANDOM -> Res.string.block_phrase_with_random
    BlockPhrase.WITH_NAMED -> Res.string.block_phrase_with_named
    BlockPhrase.END -> Res.string.block_phrase_end
    BlockPhrase.CALL -> Res.string.block_phrase_call
    BlockPhrase.SEND_TO_EVERYONE -> Res.string.block_phrase_send_to_everyone
    BlockPhrase.SEND_TO_TYPE -> Res.string.block_phrase_send_to_type
    BlockPhrase.SEND_TO_OTHER -> Res.string.block_phrase_send_to_other
    BlockPhrase.SEND_TO_THIS -> Res.string.block_phrase_send_to_this
    BlockPhrase.WORK_OUT -> Res.string.block_phrase_work_out
    BlockPhrase.NOTE -> Res.string.block_phrase_note
    BlockPhrase.LOG -> Res.string.block_phrase_log
    BlockPhrase.KOTLIN -> Res.string.block_phrase_kotlin
    BlockPhrase.WITH_ARGUMENTS -> Res.string.block_phrase_with_arguments
    BlockPhrase.ON_OTHER -> Res.string.block_phrase_on_other
    BlockPhrase.SAY -> Res.string.block_phrase_say
    BlockPhrase.SAY_FOR -> Res.string.block_phrase_say_for
    BlockPhrase.NARRATOR -> Res.string.block_phrase_narrator
    BlockPhrase.PLAYER -> Res.string.block_phrase_player
    BlockPhrase.OTHER_SPEAKER -> Res.string.block_phrase_other_speaker
    BlockPhrase.CHOICE -> Res.string.block_phrase_choice
    BlockPhrase.SECTION -> Res.string.block_phrase_section
    BlockPhrase.GO_TO_SECTION -> Res.string.block_phrase_go_to_section
    BlockPhrase.WAIT_FOR_EVENT -> Res.string.block_phrase_wait_for_event
    BlockPhrase.GO_TO_BEAT -> Res.string.block_phrase_go_to_beat
    BlockPhrase.END_STORY -> Res.string.block_phrase_end_story
    BlockPhrase.START_CONVERSATION -> Res.string.block_phrase_start_conversation
    BlockPhrase.START_CONVERSATION_WITH_THIS -> Res.string.block_phrase_start_conversation_with_this
    BlockPhrase.START_CONVERSATION_WITH_OTHER -> Res.string.block_phrase_start_conversation_with_other
    BlockPhrase.END_CONVERSATION -> Res.string.block_phrase_end_conversation
    BlockPhrase.ADVANCE_CONVERSATION -> Res.string.block_phrase_advance_conversation
    BlockPhrase.SAY_ALOUD -> Res.string.block_phrase_say_aloud
    BlockPhrase.HIGHLIGHT_CHOICE -> Res.string.block_phrase_highlight_choice
}
