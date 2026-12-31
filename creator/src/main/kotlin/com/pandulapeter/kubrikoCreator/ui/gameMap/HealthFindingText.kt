/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.gameMap

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.SoundFormat
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.KotlinBlockScopeChecks
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.eventPlaceText
import com.pandulapeter.kubrikoCreator.ui.owner
import com.pandulapeter.kubrikoCreator.ui.search.shownName
import com.pandulapeter.kubrikoCreator.ui.typePlaceText
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.health_actor_name_unused
import kubriko.creator.generated.resources.health_beat_never_reached
import kubriko.creator.generated.resources.health_carried_by_first_state
import kubriko.creator.generated.resources.health_cast_member_never_there
import kubriko.creator.generated.resources.health_collision_with_absent_type
import kubriko.creator.generated.resources.health_conversation_never_started
import kubriko.creator.generated.resources.health_count_of_absent_type
import kubriko.creator.generated.resources.health_custom_event_loop
import kubriko.creator.generated.resources.health_distance_to_absent_type
import kubriko.creator.generated.resources.health_empty_note_left
import kubriko.creator.generated.resources.health_first_scene_missing
import kubriko.creator.generated.resources.health_interaction_never_offered
import kubriko.creator.generated.resources.health_interaction_without_interactor
import kubriko.creator.generated.resources.health_kotlin_block_removed_local
import kubriko.creator.generated.resources.health_kotlin_block_return
import kubriko.creator.generated.resources.health_kotlin_sentence_taken
import kubriko.creator.generated.resources.health_manager_not_in_scene_editor
import kubriko.creator.generated.resources.health_marker_name_unused
import kubriko.creator.generated.resources.health_mention_missing
import kubriko.creator.generated.resources.health_music_format
import kubriko.creator.generated.resources.health_note_left
import kubriko.creator.generated.resources.health_owner_game
import kubriko.creator.generated.resources.health_page_image_missing
import kubriko.creator.generated.resources.health_page_no_summary
import kubriko.creator.generated.resources.health_page_no_title
import kubriko.creator.generated.resources.health_place_of_absent_type
import kubriko.creator.generated.resources.health_planned_may_be_built
import kubriko.creator.generated.resources.health_reaction_to_absent_type
import kubriko.creator.generated.resources.health_reference_missing
import kubriko.creator.generated.resources.health_routine_never_started
import kubriko.creator.generated.resources.health_saved_game_never_loaded
import kubriko.creator.generated.resources.health_section_missing
import kubriko.creator.generated.resources.health_sensing_of_absent_type
import kubriko.creator.generated.resources.health_sight_of_absent_type
import kubriko.creator.generated.resources.health_single_choice
import kubriko.creator.generated.resources.health_sound_sample_rate
import kubriko.creator.generated.resources.health_sound_too_long
import kubriko.creator.generated.resources.health_speaker_never_there
import kubriko.creator.generated.resources.health_state_of_absent_type
import kubriko.creator.generated.resources.health_states_switch_endlessly
import kubriko.creator.generated.resources.health_text_never_shown
import kubriko.creator.generated.resources.health_time_in_state_of_absent_type
import kubriko.creator.generated.resources.health_timer_never_started
import kubriko.creator.generated.resources.health_unmentioned
import kubriko.creator.generated.resources.health_unreached_line
import kubriko.creator.generated.resources.health_unreached_scene
import kubriko.creator.generated.resources.health_unreached_scene_not_first
import kubriko.creator.generated.resources.health_unread_property
import kubriko.creator.generated.resources.health_unreceived_custom_event
import kubriko.creator.generated.resources.health_unsent_custom_event
import kubriko.creator.generated.resources.health_unused_actor_type
import kubriko.creator.generated.resources.health_unused_page_image
import org.jetbrains.compose.resources.stringResource

/**
 * What [this] says, in the user's words: a sentence that stands under the name of what it is about ([ownerText]).
 */
@Composable
internal fun HealthFinding.text(): String = when (kind) {
    HealthFinding.Kind.UNUSED_ACTOR_TYPE -> stringResource(Res.string.health_unused_actor_type)
    HealthFinding.Kind.UNREACHED_SCENE -> detail?.let { stringResource(Res.string.health_unreached_scene_not_first, it) }
        ?: stringResource(Res.string.health_unreached_scene)
    HealthFinding.Kind.FIRST_SCENE_MISSING -> stringResource(Res.string.health_first_scene_missing, subject.shownName)
    HealthFinding.Kind.UNREAD_PROPERTY -> stringResource(Res.string.health_unread_property, (subject as? RelationSubject.Property)?.name.orEmpty())
    HealthFinding.Kind.UNRECEIVED_CUSTOM_EVENT -> stringResource(Res.string.health_unreceived_custom_event)
    HealthFinding.Kind.UNSENT_CUSTOM_EVENT -> stringResource(Res.string.health_unsent_custom_event)
    HealthFinding.Kind.CAST_MEMBER_NEVER_THERE -> stringResource(Res.string.health_cast_member_never_there)
    HealthFinding.Kind.CONVERSATION_NEVER_STARTED -> stringResource(Res.string.health_conversation_never_started)
    HealthFinding.Kind.SPEAKER_NEVER_THERE -> stringResource(Res.string.health_speaker_never_there, detail.orEmpty())
    HealthFinding.Kind.SINGLE_CHOICE -> stringResource(Res.string.health_single_choice)
    HealthFinding.Kind.UNREACHED_LINE -> stringResource(Res.string.health_unreached_line)
    HealthFinding.Kind.SECTION_MISSING -> stringResource(Res.string.health_section_missing, usage.orEmpty())
    HealthFinding.Kind.BEAT_NEVER_REACHED -> stringResource(Res.string.health_beat_never_reached, subject.shownName)
    HealthFinding.Kind.SAVED_GAME_NEVER_LOADED -> stringResource(Res.string.health_saved_game_never_loaded)
    HealthFinding.Kind.CUSTOM_EVENT_LOOP -> stringResource(Res.string.health_custom_event_loop)
    HealthFinding.Kind.TIMER_NEVER_STARTED -> stringResource(Res.string.health_timer_never_started, detail.orEmpty())
    HealthFinding.Kind.ROUTINE_NEVER_STARTED -> stringResource(Res.string.health_routine_never_started, detail.orEmpty())
    HealthFinding.Kind.STATES_SWITCH_ENDLESSLY -> stringResource(Res.string.health_states_switch_endlessly, detail.orEmpty())
    HealthFinding.Kind.CARRIED_BY_FIRST_STATE -> stringResource(Res.string.health_carried_by_first_state, detail.orEmpty())
    HealthFinding.Kind.COLLISION_WITH_ABSENT_TYPE -> stringResource(Res.string.health_collision_with_absent_type, detail.orEmpty())
    HealthFinding.Kind.REACTION_TO_ABSENT_TYPE -> stringResource(Res.string.health_reaction_to_absent_type, detail.orEmpty())
    HealthFinding.Kind.COUNT_OF_ABSENT_TYPE -> stringResource(Res.string.health_count_of_absent_type, detail.orEmpty())
    HealthFinding.Kind.DISTANCE_TO_ABSENT_TYPE -> stringResource(Res.string.health_distance_to_absent_type, detail.orEmpty())
    HealthFinding.Kind.SENSING_OF_ABSENT_TYPE -> stringResource(Res.string.health_sensing_of_absent_type, detail.orEmpty())
    HealthFinding.Kind.PLACE_OF_ABSENT_TYPE -> stringResource(Res.string.health_place_of_absent_type, detail.orEmpty())
    HealthFinding.Kind.SIGHT_OF_ABSENT_TYPE -> stringResource(Res.string.health_sight_of_absent_type, detail.orEmpty())
    HealthFinding.Kind.TIME_IN_STATE_OF_ABSENT_TYPE -> stringResource(Res.string.health_time_in_state_of_absent_type, detail.orEmpty())
    HealthFinding.Kind.STATE_OF_ABSENT_TYPE -> stringResource(Res.string.health_state_of_absent_type, detail.orEmpty())
    HealthFinding.Kind.ACTOR_NAME_UNUSED -> stringResource(Res.string.health_actor_name_unused, usage.orEmpty())
    HealthFinding.Kind.MARKER_NAME_UNUSED -> stringResource(Res.string.health_marker_name_unused, usage.orEmpty())
    HealthFinding.Kind.MANAGER_NOT_IN_SCENE_EDITOR -> stringResource(Res.string.health_manager_not_in_scene_editor, detail.orEmpty())
    HealthFinding.Kind.KOTLIN_SENTENCE_TAKEN -> stringResource(Res.string.health_kotlin_sentence_taken, usage.orEmpty(), detail.orEmpty())
    HealthFinding.Kind.TEXT_NEVER_SHOWN -> stringResource(Res.string.health_text_never_shown, detail.orEmpty())
    HealthFinding.Kind.INTERACTION_WITHOUT_INTERACTOR -> stringResource(Res.string.health_interaction_without_interactor)
    HealthFinding.Kind.INTERACTION_NEVER_OFFERED -> stringResource(Res.string.health_interaction_never_offered)
    HealthFinding.Kind.NOTE_LEFT -> usage?.let { stringResource(Res.string.health_note_left, it) } ?: stringResource(Res.string.health_empty_note_left)
    HealthFinding.Kind.UNUSED_PAGE_IMAGE -> stringResource(Res.string.health_unused_page_image)
    HealthFinding.Kind.PAGE_IMAGE_MISSING -> stringResource(Res.string.health_page_image_missing, usage.orEmpty())
    HealthFinding.Kind.SOUND_SAMPLE_RATE -> stringResource(Res.string.health_sound_sample_rate, detail.orEmpty(), SoundFormat.MAXIMUM_SAMPLE_RATE.toString())
    HealthFinding.Kind.SOUND_TOO_LONG -> stringResource(Res.string.health_sound_too_long, detail.orEmpty(), usage.orEmpty())
    HealthFinding.Kind.MUSIC_FORMAT -> stringResource(Res.string.health_music_format)
    HealthFinding.Kind.UNMENTIONED -> stringResource(Res.string.health_unmentioned)
    HealthFinding.Kind.MENTION_MISSING -> stringResource(Res.string.health_mention_missing, usage.orEmpty())
    HealthFinding.Kind.PAGE_WITHOUT_TITLE -> stringResource(Res.string.health_page_no_title)
    HealthFinding.Kind.PAGE_WITHOUT_SUMMARY -> stringResource(Res.string.health_page_no_summary)
    HealthFinding.Kind.PLANNED_MAY_BE_BUILT -> stringResource(Res.string.health_planned_may_be_built, detail.orEmpty())
    HealthFinding.Kind.REFERENCE_MISSING -> stringResource(Res.string.health_reference_missing, usage.orEmpty())
    HealthFinding.Kind.KOTLIN_BLOCK_SCOPE_CHANGED -> if (usage == KotlinBlockScopeChecks.RETURN) {
        stringResource(Res.string.health_kotlin_block_return)
    } else {
        stringResource(Res.string.health_kotlin_block_removed_local, usage.orEmpty())
    }
}

/**
 * What [this] is about: the type, Scene, page, custom Event, or member of the cast it is shown and fixed at, or else the image, sound, music, or function itself.
 */
@Composable
internal fun HealthFinding.ownerText(): String = when (val owner = owner) {
    is HealthFindingPlace.Type -> typePlaceText(owner.name)
    is HealthFindingPlace.Scene -> owner.name
    is HealthFindingPlace.Page -> owner.name
    is HealthFindingPlace.CustomEvent -> owner.name
    is HealthFindingPlace.CastMember -> owner.name
    is HealthFindingPlace.Conversation -> owner.name
    HealthFindingPlace.GameSettings -> stringResource(Res.string.health_owner_game)
    null -> subject.shownName
}

/**
 * The Event, and the Block of it, that [this] is at, or null when it isn't about any.
 */
@Composable
internal fun HealthFinding.placeText(): String? = (place as? RelationPlace.Type)?.let { place -> place.eventIndex?.let { eventPlaceText(place.name, it, place.blockIndex) } }
