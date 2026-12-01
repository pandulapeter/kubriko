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

import com.pandulapeter.kubrikoCreator.actors.CustomBlockIcon
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.custom_block_icon_actor
import kubriko.creator.generated.resources.custom_block_icon_add_actor
import kubriko.creator.generated.resources.custom_block_icon_animation
import kubriko.creator.generated.resources.custom_block_icon_block
import kubriko.creator.generated.resources.custom_block_icon_bounce
import kubriko.creator.generated.resources.custom_block_icon_camera
import kubriko.creator.generated.resources.custom_block_icon_code
import kubriko.creator.generated.resources.custom_block_icon_collision
import kubriko.creator.generated.resources.custom_block_icon_condition
import kubriko.creator.generated.resources.custom_block_icon_direction
import kubriko.creator.generated.resources.custom_block_icon_edge
import kubriko.creator.generated.resources.custom_block_icon_keyboard
import kubriko.creator.generated.resources.custom_block_icon_loop
import kubriko.creator.generated.resources.custom_block_icon_move
import kubriko.creator.generated.resources.custom_block_icon_move_towards
import kubriko.creator.generated.resources.custom_block_icon_music
import kubriko.creator.generated.resources.custom_block_icon_number
import kubriko.creator.generated.resources.custom_block_icon_opacity
import kubriko.creator.generated.resources.custom_block_icon_palette
import kubriko.creator.generated.resources.custom_block_icon_pause
import kubriko.creator.generated.resources.custom_block_icon_play
import kubriko.creator.generated.resources.custom_block_icon_property
import kubriko.creator.generated.resources.custom_block_icon_random
import kubriko.creator.generated.resources.custom_block_icon_remove_actor
import kubriko.creator.generated.resources.custom_block_icon_scene
import kubriko.creator.generated.resources.custom_block_icon_send
import kubriko.creator.generated.resources.custom_block_icon_shake
import kubriko.creator.generated.resources.custom_block_icon_sound
import kubriko.creator.generated.resources.custom_block_icon_sprite
import kubriko.creator.generated.resources.custom_block_icon_stop
import kubriko.creator.generated.resources.custom_block_icon_text
import kubriko.creator.generated.resources.custom_block_icon_timer
import kubriko.creator.generated.resources.custom_block_icon_toggle
import kubriko.creator.generated.resources.custom_block_icon_zoom
import kubriko.creator.generated.resources.ic_actor_type
import kubriko.creator.generated.resources.ic_add_actor
import kubriko.creator.generated.resources.ic_animation
import kubriko.creator.generated.resources.ic_bounce
import kubriko.creator.generated.resources.ic_camera
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_collision
import kubriko.creator.generated.resources.ic_condition
import kubriko.creator.generated.resources.ic_custom_block
import kubriko.creator.generated.resources.ic_direction
import kubriko.creator.generated.resources.ic_edge
import kubriko.creator.generated.resources.ic_keyboard
import kubriko.creator.generated.resources.ic_loop
import kubriko.creator.generated.resources.ic_move_towards
import kubriko.creator.generated.resources.ic_music
import kubriko.creator.generated.resources.ic_number
import kubriko.creator.generated.resources.ic_opacity
import kubriko.creator.generated.resources.ic_palette
import kubriko.creator.generated.resources.ic_pause
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.ic_property
import kubriko.creator.generated.resources.ic_random
import kubriko.creator.generated.resources.ic_remove_other
import kubriko.creator.generated.resources.ic_scene
import kubriko.creator.generated.resources.ic_send
import kubriko.creator.generated.resources.ic_shake
import kubriko.creator.generated.resources.ic_sound
import kubriko.creator.generated.resources.ic_sprite
import kubriko.creator.generated.resources.ic_stop
import kubriko.creator.generated.resources.ic_text
import kubriko.creator.generated.resources.ic_timer
import kubriko.creator.generated.resources.ic_toggle
import kubriko.creator.generated.resources.ic_velocity
import kubriko.creator.generated.resources.ic_zoom_in
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/**
 * What a custom Block's icon is drawn with.
 */
internal val CustomBlockIcon.drawable: DrawableResource
    get() = when (this) {
        CustomBlockIcon.BLOCK -> Res.drawable.ic_custom_block
        CustomBlockIcon.MOVE -> Res.drawable.ic_velocity
        CustomBlockIcon.DIRECTION -> Res.drawable.ic_direction
        CustomBlockIcon.MOVE_TOWARDS -> Res.drawable.ic_move_towards
        CustomBlockIcon.BOUNCE -> Res.drawable.ic_bounce
        CustomBlockIcon.ACTOR -> Res.drawable.ic_actor_type
        CustomBlockIcon.ADD_ACTOR -> Res.drawable.ic_add_actor
        CustomBlockIcon.REMOVE_ACTOR -> Res.drawable.ic_remove_other
        CustomBlockIcon.COLLISION -> Res.drawable.ic_collision
        CustomBlockIcon.PROPERTY -> Res.drawable.ic_property
        CustomBlockIcon.NUMBER -> Res.drawable.ic_number
        CustomBlockIcon.TEXT -> Res.drawable.ic_text
        CustomBlockIcon.TOGGLE -> Res.drawable.ic_toggle
        CustomBlockIcon.CONDITION -> Res.drawable.ic_condition
        CustomBlockIcon.LOOP -> Res.drawable.ic_loop
        CustomBlockIcon.RANDOM -> Res.drawable.ic_random
        CustomBlockIcon.TIMER -> Res.drawable.ic_timer
        CustomBlockIcon.SCENE -> Res.drawable.ic_scene
        CustomBlockIcon.SOUND -> Res.drawable.ic_sound
        CustomBlockIcon.MUSIC -> Res.drawable.ic_music
        CustomBlockIcon.CAMERA -> Res.drawable.ic_camera
        CustomBlockIcon.SHAKE -> Res.drawable.ic_shake
        CustomBlockIcon.ZOOM -> Res.drawable.ic_zoom_in
        CustomBlockIcon.ANIMATION -> Res.drawable.ic_animation
        CustomBlockIcon.OPACITY -> Res.drawable.ic_opacity
        CustomBlockIcon.PALETTE -> Res.drawable.ic_palette
        CustomBlockIcon.SPRITE -> Res.drawable.ic_sprite
        CustomBlockIcon.KEYBOARD -> Res.drawable.ic_keyboard
        CustomBlockIcon.EDGE -> Res.drawable.ic_edge
        CustomBlockIcon.SEND -> Res.drawable.ic_send
        CustomBlockIcon.STOP -> Res.drawable.ic_stop
        CustomBlockIcon.PLAY -> Res.drawable.ic_play
        CustomBlockIcon.PAUSE -> Res.drawable.ic_pause
        CustomBlockIcon.CODE -> Res.drawable.ic_code
    }

/**
 * What a custom Block's icon is called in the menu choosing it.
 */
internal val CustomBlockIcon.title: StringResource
    get() = when (this) {
        CustomBlockIcon.BLOCK -> Res.string.custom_block_icon_block
        CustomBlockIcon.MOVE -> Res.string.custom_block_icon_move
        CustomBlockIcon.DIRECTION -> Res.string.custom_block_icon_direction
        CustomBlockIcon.MOVE_TOWARDS -> Res.string.custom_block_icon_move_towards
        CustomBlockIcon.BOUNCE -> Res.string.custom_block_icon_bounce
        CustomBlockIcon.ACTOR -> Res.string.custom_block_icon_actor
        CustomBlockIcon.ADD_ACTOR -> Res.string.custom_block_icon_add_actor
        CustomBlockIcon.REMOVE_ACTOR -> Res.string.custom_block_icon_remove_actor
        CustomBlockIcon.COLLISION -> Res.string.custom_block_icon_collision
        CustomBlockIcon.PROPERTY -> Res.string.custom_block_icon_property
        CustomBlockIcon.NUMBER -> Res.string.custom_block_icon_number
        CustomBlockIcon.TEXT -> Res.string.custom_block_icon_text
        CustomBlockIcon.TOGGLE -> Res.string.custom_block_icon_toggle
        CustomBlockIcon.CONDITION -> Res.string.custom_block_icon_condition
        CustomBlockIcon.LOOP -> Res.string.custom_block_icon_loop
        CustomBlockIcon.RANDOM -> Res.string.custom_block_icon_random
        CustomBlockIcon.TIMER -> Res.string.custom_block_icon_timer
        CustomBlockIcon.SCENE -> Res.string.custom_block_icon_scene
        CustomBlockIcon.SOUND -> Res.string.custom_block_icon_sound
        CustomBlockIcon.MUSIC -> Res.string.custom_block_icon_music
        CustomBlockIcon.CAMERA -> Res.string.custom_block_icon_camera
        CustomBlockIcon.SHAKE -> Res.string.custom_block_icon_shake
        CustomBlockIcon.ZOOM -> Res.string.custom_block_icon_zoom
        CustomBlockIcon.ANIMATION -> Res.string.custom_block_icon_animation
        CustomBlockIcon.OPACITY -> Res.string.custom_block_icon_opacity
        CustomBlockIcon.PALETTE -> Res.string.custom_block_icon_palette
        CustomBlockIcon.SPRITE -> Res.string.custom_block_icon_sprite
        CustomBlockIcon.KEYBOARD -> Res.string.custom_block_icon_keyboard
        CustomBlockIcon.EDGE -> Res.string.custom_block_icon_edge
        CustomBlockIcon.SEND -> Res.string.custom_block_icon_send
        CustomBlockIcon.STOP -> Res.string.custom_block_icon_stop
        CustomBlockIcon.PLAY -> Res.string.custom_block_icon_play
        CustomBlockIcon.PAUSE -> Res.string.custom_block_icon_pause
        CustomBlockIcon.CODE -> Res.string.custom_block_icon_code
    }
