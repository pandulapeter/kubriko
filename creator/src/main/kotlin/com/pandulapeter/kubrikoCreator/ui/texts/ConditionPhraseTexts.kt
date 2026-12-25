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

import com.pandulapeter.kubrikoCreator.actors.sentences.ConditionPhrase
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.condition_phrase_alike
import kubriko.creator.generated.resources.condition_phrase_and
import kubriko.creator.generated.resources.condition_phrase_at_beat
import kubriko.creator.generated.resources.condition_phrase_at_least
import kubriko.creator.generated.resources.condition_phrase_at_most
import kubriko.creator.generated.resources.condition_phrase_beat_finished
import kubriko.creator.generated.resources.condition_phrase_beat_not_finished
import kubriko.creator.generated.resources.condition_phrase_beat_not_reached
import kubriko.creator.generated.resources.condition_phrase_beat_reached
import kubriko.creator.generated.resources.condition_phrase_can_see
import kubriko.creator.generated.resources.condition_phrase_can_see_angle
import kubriko.creator.generated.resources.condition_phrase_can_see_member
import kubriko.creator.generated.resources.condition_phrase_can_see_member_angle
import kubriko.creator.generated.resources.condition_phrase_chance
import kubriko.creator.generated.resources.condition_phrase_conversation_held
import kubriko.creator.generated.resources.condition_phrase_conversation_interrupted
import kubriko.creator.generated.resources.condition_phrase_conversation_not_interrupted
import kubriko.creator.generated.resources.condition_phrase_game_not_saved
import kubriko.creator.generated.resources.condition_phrase_game_saved
import kubriko.creator.generated.resources.condition_phrase_gone
import kubriko.creator.generated.resources.condition_phrase_grouped
import kubriko.creator.generated.resources.condition_phrase_held
import kubriko.creator.generated.resources.condition_phrase_here
import kubriko.creator.generated.resources.condition_phrase_holds
import kubriko.creator.generated.resources.condition_phrase_holds_not
import kubriko.creator.generated.resources.condition_phrase_in_state
import kubriko.creator.generated.resources.condition_phrase_is_member
import kubriko.creator.generated.resources.condition_phrase_is_not_member
import kubriko.creator.generated.resources.condition_phrase_last_and
import kubriko.creator.generated.resources.condition_phrase_last_or
import kubriko.creator.generated.resources.condition_phrase_less
import kubriko.creator.generated.resources.condition_phrase_listed
import kubriko.creator.generated.resources.condition_phrase_lost
import kubriko.creator.generated.resources.condition_phrase_member_in_state
import kubriko.creator.generated.resources.condition_phrase_member_not_in_state
import kubriko.creator.generated.resources.condition_phrase_more
import kubriko.creator.generated.resources.condition_phrase_no_conversation_held
import kubriko.creator.generated.resources.condition_phrase_not_at_beat
import kubriko.creator.generated.resources.condition_phrase_not_gone
import kubriko.creator.generated.resources.condition_phrase_not_held
import kubriko.creator.generated.resources.condition_phrase_not_here
import kubriko.creator.generated.resources.condition_phrase_not_in_state
import kubriko.creator.generated.resources.condition_phrase_not_lost
import kubriko.creator.generated.resources.condition_phrase_not_paused
import kubriko.creator.generated.resources.condition_phrase_not_same
import kubriko.creator.generated.resources.condition_phrase_not_so
import kubriko.creator.generated.resources.condition_phrase_nothing
import kubriko.creator.generated.resources.condition_phrase_off
import kubriko.creator.generated.resources.condition_phrase_on
import kubriko.creator.generated.resources.condition_phrase_or
import kubriko.creator.generated.resources.condition_phrase_other_in_state
import kubriko.creator.generated.resources.condition_phrase_other_is_member
import kubriko.creator.generated.resources.condition_phrase_other_is_not_member
import kubriko.creator.generated.resources.condition_phrase_other_not_in_state
import kubriko.creator.generated.resources.condition_phrase_paused
import kubriko.creator.generated.resources.condition_phrase_same
import kubriko.creator.generated.resources.condition_phrase_sight_blocked
import kubriko.creator.generated.resources.condition_phrase_this_conversation_held
import kubriko.creator.generated.resources.condition_phrase_this_conversation_not_held
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [ConditionPhrase].
 */
internal fun ConditionPhrase.toResource(): StringResource = when (this) {
    ConditionPhrase.NOT_SO -> Res.string.condition_phrase_not_so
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
    ConditionPhrase.CAN_SEE_MEMBER -> Res.string.condition_phrase_can_see_member
    ConditionPhrase.CAN_SEE_MEMBER_ANGLE -> Res.string.condition_phrase_can_see_member_angle
    ConditionPhrase.MEMBER_IN_STATE -> Res.string.condition_phrase_member_in_state
    ConditionPhrase.MEMBER_NOT_IN_STATE -> Res.string.condition_phrase_member_not_in_state
    ConditionPhrase.HERE -> Res.string.condition_phrase_here
    ConditionPhrase.NOT_HERE -> Res.string.condition_phrase_not_here
    ConditionPhrase.GONE -> Res.string.condition_phrase_gone
    ConditionPhrase.NOT_GONE -> Res.string.condition_phrase_not_gone
    ConditionPhrase.IS_MEMBER -> Res.string.condition_phrase_is_member
    ConditionPhrase.IS_NOT_MEMBER -> Res.string.condition_phrase_is_not_member
    ConditionPhrase.OTHER_IS_MEMBER -> Res.string.condition_phrase_other_is_member
    ConditionPhrase.OTHER_IS_NOT_MEMBER -> Res.string.condition_phrase_other_is_not_member
    ConditionPhrase.SIGHT_BLOCKED -> Res.string.condition_phrase_sight_blocked
    ConditionPhrase.CHANCE -> Res.string.condition_phrase_chance
    ConditionPhrase.PAUSED -> Res.string.condition_phrase_paused
    ConditionPhrase.NOT_PAUSED -> Res.string.condition_phrase_not_paused
    ConditionPhrase.GAME_SAVED -> Res.string.condition_phrase_game_saved
    ConditionPhrase.GAME_NOT_SAVED -> Res.string.condition_phrase_game_not_saved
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
    ConditionPhrase.AT_BEAT -> Res.string.condition_phrase_at_beat
    ConditionPhrase.NOT_AT_BEAT -> Res.string.condition_phrase_not_at_beat
    ConditionPhrase.BEAT_REACHED -> Res.string.condition_phrase_beat_reached
    ConditionPhrase.BEAT_NOT_REACHED -> Res.string.condition_phrase_beat_not_reached
    ConditionPhrase.BEAT_FINISHED -> Res.string.condition_phrase_beat_finished
    ConditionPhrase.BEAT_NOT_FINISHED -> Res.string.condition_phrase_beat_not_finished
    ConditionPhrase.CONVERSATION_HELD -> Res.string.condition_phrase_conversation_held
    ConditionPhrase.NO_CONVERSATION_HELD -> Res.string.condition_phrase_no_conversation_held
    ConditionPhrase.THIS_CONVERSATION_HELD -> Res.string.condition_phrase_this_conversation_held
    ConditionPhrase.THIS_CONVERSATION_NOT_HELD -> Res.string.condition_phrase_this_conversation_not_held
    ConditionPhrase.CONVERSATION_INTERRUPTED -> Res.string.condition_phrase_conversation_interrupted
    ConditionPhrase.CONVERSATION_NOT_INTERRUPTED -> Res.string.condition_phrase_conversation_not_interrupted
}
