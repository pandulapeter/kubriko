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

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.PauseAction
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.ScreenPosition
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_pause_action_pause
import kubriko.creator.generated.resources.block_pause_action_resume
import kubriko.creator.generated.resources.block_pause_action_toggle
import kubriko.creator.generated.resources.event_actor_added
import kubriko.creator.generated.resources.event_actor_removed
import kubriko.creator.generated.resources.event_added_to_scene
import kubriko.creator.generated.resources.event_beat
import kubriko.creator.generated.resources.event_collision
import kubriko.creator.generated.resources.event_conversation
import kubriko.creator.generated.resources.event_conversation_ended
import kubriko.creator.generated.resources.event_conversation_started
import kubriko.creator.generated.resources.event_custom_block
import kubriko.creator.generated.resources.event_custom_event
import kubriko.creator.generated.resources.event_decide_state
import kubriko.creator.generated.resources.event_edge_touched
import kubriko.creator.generated.resources.event_every_frame
import kubriko.creator.generated.resources.event_game_started
import kubriko.creator.generated.resources.event_in_reach
import kubriko.creator.generated.resources.event_interacted_with
import kubriko.creator.generated.resources.event_key_held
import kubriko.creator.generated.resources.event_key_pressed
import kubriko.creator.generated.resources.event_key_released
import kubriko.creator.generated.resources.event_left_scene
import kubriko.creator.generated.resources.event_offer_interaction
import kubriko.creator.generated.resources.event_out_of_reach
import kubriko.creator.generated.resources.event_removed_from_scene
import kubriko.creator.generated.resources.event_routine
import kubriko.creator.generated.resources.event_state_ended
import kubriko.creator.generated.resources.event_state_routine
import kubriko.creator.generated.resources.event_state_started
import kubriko.creator.generated.resources.event_timer_finished
import kubriko.creator.generated.resources.ic_actor_type
import kubriko.creator.generated.resources.ic_add_actor
import kubriko.creator.generated.resources.ic_animation
import kubriko.creator.generated.resources.ic_aspect_ratio
import kubriko.creator.generated.resources.ic_bounce
import kubriko.creator.generated.resources.ic_branch
import kubriko.creator.generated.resources.ic_camera
import kubriko.creator.generated.resources.ic_camera_follow
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_collision
import kubriko.creator.generated.resources.ic_condition
import kubriko.creator.generated.resources.ic_console
import kubriko.creator.generated.resources.ic_conversation
import kubriko.creator.generated.resources.ic_custom_block
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_direction
import kubriko.creator.generated.resources.ic_edge
import kubriko.creator.generated.resources.ic_edit
import kubriko.creator.generated.resources.ic_end
import kubriko.creator.generated.resources.ic_enter
import kubriko.creator.generated.resources.ic_file
import kubriko.creator.generated.resources.ic_history
import kubriko.creator.generated.resources.ic_keyboard
import kubriko.creator.generated.resources.ic_leave
import kubriko.creator.generated.resources.ic_list
import kubriko.creator.generated.resources.ic_loop
import kubriko.creator.generated.resources.ic_manager_type
import kubriko.creator.generated.resources.ic_move_towards
import kubriko.creator.generated.resources.ic_music
import kubriko.creator.generated.resources.ic_music_off
import kubriko.creator.generated.resources.ic_number
import kubriko.creator.generated.resources.ic_opacity
import kubriko.creator.generated.resources.ic_open_in_full
import kubriko.creator.generated.resources.ic_open_with
import kubriko.creator.generated.resources.ic_palette
import kubriko.creator.generated.resources.ic_pause
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.ic_plus_minus
import kubriko.creator.generated.resources.ic_refresh
import kubriko.creator.generated.resources.ic_remove_other
import kubriko.creator.generated.resources.ic_scene
import kubriko.creator.generated.resources.ic_select
import kubriko.creator.generated.resources.ic_send
import kubriko.creator.generated.resources.ic_shake
import kubriko.creator.generated.resources.ic_sound
import kubriko.creator.generated.resources.ic_sprite
import kubriko.creator.generated.resources.ic_stop
import kubriko.creator.generated.resources.ic_text
import kubriko.creator.generated.resources.ic_timer
import kubriko.creator.generated.resources.ic_timer_off
import kubriko.creator.generated.resources.ic_toggle
import kubriko.creator.generated.resources.ic_trending_up
import kubriko.creator.generated.resources.ic_velocity
import kubriko.creator.generated.resources.ic_zoom_in
import kubriko.creator.generated.resources.key_a
import kubriko.creator.generated.resources.key_d
import kubriko.creator.generated.resources.key_down
import kubriko.creator.generated.resources.key_enter
import kubriko.creator.generated.resources.key_left
import kubriko.creator.generated.resources.key_right
import kubriko.creator.generated.resources.key_s
import kubriko.creator.generated.resources.key_space
import kubriko.creator.generated.resources.key_up
import kubriko.creator.generated.resources.key_w
import kubriko.creator.generated.resources.screen_position_bottom
import kubriko.creator.generated.resources.screen_position_bottom_left
import kubriko.creator.generated.resources.screen_position_bottom_right
import kubriko.creator.generated.resources.screen_position_center
import kubriko.creator.generated.resources.screen_position_left
import kubriko.creator.generated.resources.screen_position_right
import kubriko.creator.generated.resources.screen_position_top
import kubriko.creator.generated.resources.screen_position_top_left
import kubriko.creator.generated.resources.screen_position_top_right
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val EventType.title: StringResource
    get() = when (this) {
        EventType.GAME_STARTED -> Res.string.event_game_started
        EventType.ADDED_TO_SCENE -> Res.string.event_added_to_scene
        EventType.EVERY_FRAME -> Res.string.event_every_frame
        EventType.KEY_PRESSED -> Res.string.event_key_pressed
        EventType.KEY_RELEASED -> Res.string.event_key_released
        EventType.KEY_HELD -> Res.string.event_key_held
        EventType.EDGE_TOUCHED -> Res.string.event_edge_touched
        EventType.LEFT_SCENE -> Res.string.event_left_scene
        EventType.REMOVED_FROM_SCENE -> Res.string.event_removed_from_scene
        EventType.COLLISION -> Res.string.event_collision
        EventType.TIMER_FINISHED -> Res.string.event_timer_finished
        EventType.ACTOR_ADDED -> Res.string.event_actor_added
        EventType.ACTOR_REMOVED -> Res.string.event_actor_removed
        EventType.CUSTOM_BLOCK -> Res.string.event_custom_block
        EventType.CUSTOM_EVENT -> Res.string.event_custom_event
        EventType.STATE_STARTED -> Res.string.event_state_started
        EventType.STATE_ENDED -> Res.string.event_state_ended
        EventType.DECIDE_STATE -> Res.string.event_decide_state
        EventType.STATE_ROUTINE -> Res.string.event_state_routine
        EventType.ROUTINE -> Res.string.event_routine
        EventType.OFFER_INTERACTION -> Res.string.event_offer_interaction
        EventType.IN_REACH -> Res.string.event_in_reach
        EventType.OUT_OF_REACH -> Res.string.event_out_of_reach
        EventType.INTERACTED_WITH -> Res.string.event_interacted_with
        EventType.CONVERSATION_STARTED -> Res.string.event_conversation_started
        EventType.CONVERSATION_ENDED -> Res.string.event_conversation_ended
        EventType.CONVERSATION -> Res.string.event_conversation
        EventType.BEAT -> Res.string.event_beat
    }

internal val EventType.icon: DrawableResource
    get() = when (this) {
        EventType.GAME_STARTED -> Res.drawable.ic_play
        EventType.ADDED_TO_SCENE -> Res.drawable.ic_enter
        EventType.EVERY_FRAME -> Res.drawable.ic_loop
        EventType.KEY_PRESSED, EventType.KEY_RELEASED, EventType.KEY_HELD -> Res.drawable.ic_keyboard
        EventType.EDGE_TOUCHED -> Res.drawable.ic_edge
        EventType.LEFT_SCENE -> Res.drawable.ic_leave
        EventType.REMOVED_FROM_SCENE -> Res.drawable.ic_delete
        EventType.COLLISION -> Res.drawable.ic_collision
        EventType.TIMER_FINISHED -> Res.drawable.ic_timer
        EventType.ACTOR_ADDED -> Res.drawable.ic_add_actor
        EventType.ACTOR_REMOVED -> Res.drawable.ic_remove_other
        EventType.CUSTOM_BLOCK -> Res.drawable.ic_custom_block
        EventType.CUSTOM_EVENT -> Res.drawable.ic_send
        EventType.STATE_STARTED, EventType.STATE_ENDED -> Res.drawable.ic_toggle
        EventType.DECIDE_STATE -> Res.drawable.ic_list
        EventType.STATE_ROUTINE -> Res.drawable.ic_timer
        EventType.ROUTINE -> Res.drawable.ic_loop
        EventType.OFFER_INTERACTION -> Res.drawable.ic_list
        EventType.IN_REACH -> Res.drawable.ic_move_towards
        EventType.OUT_OF_REACH -> Res.drawable.ic_leave
        EventType.INTERACTED_WITH -> Res.drawable.ic_select
        EventType.CONVERSATION_STARTED, EventType.CONVERSATION_ENDED, EventType.CONVERSATION -> Res.drawable.ic_conversation
        EventType.BEAT -> Res.drawable.ic_branch
    }

internal val BlockKind.icon: DrawableResource
    get() = when (this) {
        BlockKind.SET_VELOCITY -> Res.drawable.ic_velocity
        BlockKind.ADD_TO_VELOCITY -> Res.drawable.ic_trending_up
        BlockKind.MOVE_IN_DIRECTION -> Res.drawable.ic_direction
        BlockKind.MOVE_WITH_KEYS -> Res.drawable.ic_keyboard
        BlockKind.SET_COLOR -> Res.drawable.ic_palette
        BlockKind.SET_OPACITY, BlockKind.CHANGE_OPACITY -> Res.drawable.ic_opacity
        BlockKind.SET_SIZE -> Res.drawable.ic_aspect_ratio
        BlockKind.SET_SCALE, BlockKind.CHANGE_SCALE -> Res.drawable.ic_open_in_full
        BlockKind.ANIMATE -> Res.drawable.ic_animation
        BlockKind.STOP, BlockKind.SLOW_TO_STOP -> Res.drawable.ic_stop
        BlockKind.JUMP_TO -> Res.drawable.ic_open_with
        BlockKind.BOUNCE_OFF_EDGE -> Res.drawable.ic_bounce
        BlockKind.REMOVE_SELF -> Res.drawable.ic_delete
        BlockKind.BOUNCE_OFF_OTHER -> Res.drawable.ic_bounce
        BlockKind.REMOVE_OTHER -> Res.drawable.ic_remove_other
        BlockKind.SET_NUMBER -> Res.drawable.ic_number
        BlockKind.CHANGE_NUMBER -> Res.drawable.ic_plus_minus
        BlockKind.SET_TEXT -> Res.drawable.ic_text
        BlockKind.SET_TOGGLE -> Res.drawable.ic_toggle
        BlockKind.SET_COLOR_PROPERTY -> Res.drawable.ic_palette
        BlockKind.CHANGE_NUMBER_LIST, BlockKind.CHANGE_TEXT_LIST -> Res.drawable.ic_list
        BlockKind.ADD_ACTOR -> Res.drawable.ic_add_actor
        BlockKind.MOVE_TOWARDS_NEAREST, BlockKind.MOVE_TOWARDS_OTHER, BlockKind.WALK_TO, BlockKind.FOLLOW, BlockKind.KEEP_AWAY, BlockKind.WANDER, BlockKind.PATROL, BlockKind.TURN_TOWARDS -> Res.drawable.ic_move_towards
        BlockKind.START_TIMER -> Res.drawable.ic_timer
        BlockKind.STOP_TIMER -> Res.drawable.ic_timer_off
        BlockKind.SWITCH_STATE -> Res.drawable.ic_toggle
        BlockKind.START_ROUTINE -> Res.drawable.ic_play
        BlockKind.OFFER_INTERACTION -> Res.drawable.ic_select
        BlockKind.STOP_ROUTINE -> Res.drawable.ic_stop
        BlockKind.GO_TO_SCENE -> Res.drawable.ic_scene
        BlockKind.RESTART_SCENE -> Res.drawable.ic_refresh
        BlockKind.PAUSE_GAME -> Res.drawable.ic_pause
        BlockKind.SAVE_GAME -> Res.drawable.ic_file
        BlockKind.LOAD_GAME -> Res.drawable.ic_history
        BlockKind.START_NEW_GAME -> Res.drawable.ic_play
        BlockKind.PLAY_SOUND -> Res.drawable.ic_sound
        BlockKind.PLAY_MUSIC -> Res.drawable.ic_music
        BlockKind.STOP_MUSIC -> Res.drawable.ic_music_off
        BlockKind.FOLLOW_WITH_CAMERA -> Res.drawable.ic_camera_follow
        BlockKind.MOVE_CAMERA -> Res.drawable.ic_camera
        BlockKind.SHAKE_CAMERA -> Res.drawable.ic_shake
        BlockKind.ZOOM_CAMERA -> Res.drawable.ic_zoom_in
        BlockKind.SET_FRAME -> Res.drawable.ic_sprite
        BlockKind.SET_ANIMATION -> Res.drawable.ic_play
        BlockKind.IF, BlockKind.ELSE -> Res.drawable.ic_condition
        BlockKind.REPEAT, BlockKind.REPEAT_FOREVER -> Res.drawable.ic_loop
        BlockKind.WAIT, BlockKind.WAIT_UNTIL, BlockKind.WAIT_FOR_EVENT -> Res.drawable.ic_timer
        BlockKind.WITH_ACTORS -> Res.drawable.ic_actor_type
        BlockKind.END -> Res.drawable.ic_end
        BlockKind.RUN_PARENT_EVENT -> Res.drawable.ic_actor_type
        BlockKind.CALL_BLOCK -> Res.drawable.ic_custom_block
        BlockKind.SEND_EVENT -> Res.drawable.ic_send
        BlockKind.RESULT_NUMBER, BlockKind.RESULT_TEXT, BlockKind.RESULT_TOGGLE -> Res.drawable.ic_send
        BlockKind.SAY, BlockKind.SAY_ALOUD, BlockKind.START_CONVERSATION -> Res.drawable.ic_conversation
        BlockKind.CHOICE, BlockKind.HIGHLIGHT_CHOICE -> Res.drawable.ic_select
        BlockKind.SECTION -> Res.drawable.ic_list
        BlockKind.GO_TO_SECTION -> Res.drawable.ic_enter
        BlockKind.GO_TO_BEAT -> Res.drawable.ic_branch
        BlockKind.END_CONVERSATION, BlockKind.END_STORY -> Res.drawable.ic_stop
        BlockKind.ADVANCE_CONVERSATION -> Res.drawable.ic_play
        BlockKind.NOTE -> Res.drawable.ic_edit
        BlockKind.LOG -> Res.drawable.ic_console
        BlockKind.KOTLIN -> Res.drawable.ic_code
    }

internal val PauseAction.title: StringResource
    get() = when (this) {
        PauseAction.PAUSE -> Res.string.block_pause_action_pause
        PauseAction.RESUME -> Res.string.block_pause_action_resume
        PauseAction.TOGGLE -> Res.string.block_pause_action_toggle
    }

/**
 * What the key is called, for the common ones that have a name of their own; the rest show [readableKeyName].
 */
internal val KeyChoice.title: StringResource?
    get() = when (this) {
        KeyChoice.LEFT -> Res.string.key_left
        KeyChoice.RIGHT -> Res.string.key_right
        KeyChoice.UP -> Res.string.key_up
        KeyChoice.DOWN -> Res.string.key_down
        KeyChoice.SPACE -> Res.string.key_space
        KeyChoice.ENTER -> Res.string.key_enter
        KeyChoice.W -> Res.string.key_w
        KeyChoice.A -> Res.string.key_a
        KeyChoice.S -> Res.string.key_s
        KeyChoice.D -> Res.string.key_d
        else -> null
    }

@Composable
internal fun KeyChoice.text() = title?.let { stringResource(it) } ?: readableKeyName(composeKeyName)

internal val PropertyKind.icon: DrawableResource
    get() = when (this) {
        PropertyKind.NUMBER -> Res.drawable.ic_number
        PropertyKind.TEXT -> Res.drawable.ic_text
        PropertyKind.TOGGLE -> Res.drawable.ic_toggle
        PropertyKind.COLOR -> Res.drawable.ic_palette
        PropertyKind.ACTOR_TYPE -> Res.drawable.ic_actor_type
        PropertyKind.SOUND -> Res.drawable.ic_sound
        PropertyKind.MUSIC -> Res.drawable.ic_music
        PropertyKind.SCENE -> Res.drawable.ic_scene
        PropertyKind.KEY -> Res.drawable.ic_keyboard
        PropertyKind.ACTOR -> Res.drawable.ic_actor_type
        PropertyKind.PLACE -> Res.drawable.ic_move_towards
        PropertyKind.NUMBER_LIST, PropertyKind.TEXT_LIST -> Res.drawable.ic_list
    }

internal val ScreenPosition.title: StringResource
    get() = when (this) {
        ScreenPosition.TOP_LEFT -> Res.string.screen_position_top_left
        ScreenPosition.TOP -> Res.string.screen_position_top
        ScreenPosition.TOP_RIGHT -> Res.string.screen_position_top_right
        ScreenPosition.LEFT -> Res.string.screen_position_left
        ScreenPosition.CENTER -> Res.string.screen_position_center
        ScreenPosition.RIGHT -> Res.string.screen_position_right
        ScreenPosition.BOTTOM_LEFT -> Res.string.screen_position_bottom_left
        ScreenPosition.BOTTOM -> Res.string.screen_position_bottom
        ScreenPosition.BOTTOM_RIGHT -> Res.string.screen_position_bottom_right
    }

internal val BlockTypeKind.icon: DrawableResource
    get() = when (this) {
        BlockTypeKind.ACTOR -> Res.drawable.ic_actor_type
        BlockTypeKind.MANAGER -> Res.drawable.ic_manager_type
    }

internal val BlockTypeKind.accent
    get() = when (this) {
        BlockTypeKind.ACTOR -> Accent.CAST
        BlockTypeKind.MANAGER -> Accent.CREW
    }
