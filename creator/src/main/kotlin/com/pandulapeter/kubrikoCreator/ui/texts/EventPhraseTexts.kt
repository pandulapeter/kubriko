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

import com.pandulapeter.kubrikoCreator.actors.sentences.EventPhrase
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.event_phrase_actor_added
import kubriko.creator.generated.resources.event_phrase_actor_removed
import kubriko.creator.generated.resources.event_phrase_added_to_scene
import kubriko.creator.generated.resources.event_phrase_beat
import kubriko.creator.generated.resources.event_phrase_collision
import kubriko.creator.generated.resources.event_phrase_conversation
import kubriko.creator.generated.resources.event_phrase_conversation_ended
import kubriko.creator.generated.resources.event_phrase_conversation_started
import kubriko.creator.generated.resources.event_phrase_conversation_with
import kubriko.creator.generated.resources.event_phrase_custom_block
import kubriko.creator.generated.resources.event_phrase_custom_block_with
import kubriko.creator.generated.resources.event_phrase_custom_event
import kubriko.creator.generated.resources.event_phrase_decide_state
import kubriko.creator.generated.resources.event_phrase_decide_state_in_group
import kubriko.creator.generated.resources.event_phrase_edge_touched
import kubriko.creator.generated.resources.event_phrase_every_frame
import kubriko.creator.generated.resources.event_phrase_game_started
import kubriko.creator.generated.resources.event_phrase_in_reach
import kubriko.creator.generated.resources.event_phrase_interacted_with
import kubriko.creator.generated.resources.event_phrase_key_held
import kubriko.creator.generated.resources.event_phrase_key_pressed
import kubriko.creator.generated.resources.event_phrase_key_released
import kubriko.creator.generated.resources.event_phrase_left_scene
import kubriko.creator.generated.resources.event_phrase_offer_interaction
import kubriko.creator.generated.resources.event_phrase_out_of_reach
import kubriko.creator.generated.resources.event_phrase_removed_from_scene
import kubriko.creator.generated.resources.event_phrase_routine
import kubriko.creator.generated.resources.event_phrase_state_ended
import kubriko.creator.generated.resources.event_phrase_state_routine
import kubriko.creator.generated.resources.event_phrase_state_started
import kubriko.creator.generated.resources.event_phrase_timer_finished
import kubriko.creator.generated.resources.event_phrase_while_in_state
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [EventPhrase].
 */
internal fun EventPhrase.toResource(): StringResource = when (this) {
    EventPhrase.GAME_STARTED -> Res.string.event_phrase_game_started
    EventPhrase.ADDED_TO_SCENE -> Res.string.event_phrase_added_to_scene
    EventPhrase.EVERY_FRAME -> Res.string.event_phrase_every_frame
    EventPhrase.KEY_PRESSED -> Res.string.event_phrase_key_pressed
    EventPhrase.KEY_RELEASED -> Res.string.event_phrase_key_released
    EventPhrase.KEY_HELD -> Res.string.event_phrase_key_held
    EventPhrase.EDGE_TOUCHED -> Res.string.event_phrase_edge_touched
    EventPhrase.LEFT_SCENE -> Res.string.event_phrase_left_scene
    EventPhrase.REMOVED_FROM_SCENE -> Res.string.event_phrase_removed_from_scene
    EventPhrase.COLLISION -> Res.string.event_phrase_collision
    EventPhrase.TIMER_FINISHED -> Res.string.event_phrase_timer_finished
    EventPhrase.ACTOR_ADDED -> Res.string.event_phrase_actor_added
    EventPhrase.ACTOR_REMOVED -> Res.string.event_phrase_actor_removed
    EventPhrase.CUSTOM_BLOCK -> Res.string.event_phrase_custom_block
    EventPhrase.CUSTOM_EVENT -> Res.string.event_phrase_custom_event
    EventPhrase.STATE_STARTED -> Res.string.event_phrase_state_started
    EventPhrase.STATE_ENDED -> Res.string.event_phrase_state_ended
    EventPhrase.DECIDE_STATE -> Res.string.event_phrase_decide_state
    EventPhrase.DECIDE_STATE_IN_GROUP -> Res.string.event_phrase_decide_state_in_group
    EventPhrase.STATE_ROUTINE -> Res.string.event_phrase_state_routine
    EventPhrase.ROUTINE -> Res.string.event_phrase_routine
    EventPhrase.OFFER_INTERACTION -> Res.string.event_phrase_offer_interaction
    EventPhrase.IN_REACH -> Res.string.event_phrase_in_reach
    EventPhrase.OUT_OF_REACH -> Res.string.event_phrase_out_of_reach
    EventPhrase.INTERACTED_WITH -> Res.string.event_phrase_interacted_with
    EventPhrase.WHILE_IN_STATE -> Res.string.event_phrase_while_in_state
    EventPhrase.CONVERSATION_STARTED -> Res.string.event_phrase_conversation_started
    EventPhrase.CONVERSATION_ENDED -> Res.string.event_phrase_conversation_ended
    EventPhrase.BEAT -> Res.string.event_phrase_beat
    EventPhrase.CONVERSATION -> Res.string.event_phrase_conversation
    EventPhrase.CUSTOM_BLOCK_WITH -> Res.string.event_phrase_custom_block_with
    EventPhrase.CONVERSATION_WITH -> Res.string.event_phrase_conversation_with
}
