/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import com.pandulapeter.kubrikoCreator.ui.gameMap.label
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.delete_confirmation_title_beat
import kubriko.creator.generated.resources.delete_confirmation_title_cast_member
import kubriko.creator.generated.resources.delete_confirmation_title_conversation
import kubriko.creator.generated.resources.delete_confirmation_title_custom_block
import kubriko.creator.generated.resources.delete_confirmation_title_custom_event
import kubriko.creator.generated.resources.delete_confirmation_title_folder
import kubriko.creator.generated.resources.delete_confirmation_title_property
import kubriko.creator.generated.resources.delete_confirmation_title_resource
import kubriko.creator.generated.resources.delete_confirmation_title_routine
import kubriko.creator.generated.resources.delete_confirmation_title_scene
import kubriko.creator.generated.resources.delete_confirmation_title_state
import kubriko.creator.generated.resources.delete_confirmation_title_timer
import kubriko.creator.generated.resources.delete_confirmation_title_type
import kubriko.creator.generated.resources.document_delete_title
import kubriko.creator.generated.resources.page_delete_title
import kubriko.creator.generated.resources.usage_effect_actors_removed
import kubriko.creator.generated.resources.usage_effect_beat_scene_cleared
import kubriko.creator.generated.resources.usage_effect_block_removed
import kubriko.creator.generated.resources.usage_effect_carried_actor_dropped
import kubriko.creator.generated.resources.usage_effect_cast_member_without_type
import kubriko.creator.generated.resources.usage_effect_condition_dropped
import kubriko.creator.generated.resources.usage_effect_conversation_with_nobody
import kubriko.creator.generated.resources.usage_effect_custom_block_without_other
import kubriko.creator.generated.resources.usage_effect_deleted_with_folder
import kubriko.creator.generated.resources.usage_effect_event_removed
import kubriko.creator.generated.resources.usage_effect_font_cleared
import kubriko.creator.generated.resources.usage_effect_image_copied
import kubriko.creator.generated.resources.usage_effect_inherited_copied
import kubriko.creator.generated.resources.usage_effect_kotlin_to_change
import kubriko.creator.generated.resources.usage_effect_mention_to_text
import kubriko.creator.generated.resources.usage_effect_music_cleared
import kubriko.creator.generated.resources.usage_effect_new_actor_value_dropped
import kubriko.creator.generated.resources.usage_effect_own_value_dropped
import kubriko.creator.generated.resources.usage_effect_page_cleared
import kubriko.creator.generated.resources.usage_effect_place_type_unchosen
import kubriko.creator.generated.resources.usage_effect_placeholder_to_text
import kubriko.creator.generated.resources.usage_effect_portrait_cleared
import kubriko.creator.generated.resources.usage_effect_prevents_deleting
import kubriko.creator.generated.resources.usage_effect_routine_unchosen
import kubriko.creator.generated.resources.usage_effect_saved_reference_cleared
import kubriko.creator.generated.resources.usage_effect_scene_values_removed
import kubriko.creator.generated.resources.usage_effect_section_removed
import kubriko.creator.generated.resources.usage_effect_section_removed_with
import kubriko.creator.generated.resources.usage_effect_sensed_type_unchosen
import kubriko.creator.generated.resources.usage_effect_sight_blocker_dropped
import kubriko.creator.generated.resources.usage_effect_speaker_unchosen
import kubriko.creator.generated.resources.usage_effect_sprite_cleared
import kubriko.creator.generated.resources.usage_effect_starting_value_cleared
import kubriko.creator.generated.resources.usage_effect_text_removed
import kubriko.creator.generated.resources.usage_effect_value_to_fixed
import kubriko.creator.generated.resources.usage_place_cast_member
import kubriko.creator.generated.resources.usage_place_custom_event
import kubriko.creator.generated.resources.usage_place_game_settings
import kubriko.creator.generated.resources.usage_place_kotlin_ui
import kubriko.creator.generated.resources.usage_place_page
import kubriko.creator.generated.resources.usage_place_scene
import kubriko.creator.generated.resources.usage_place_text
import kubriko.creator.generated.resources.usage_place_text_condition
import kubriko.creator.generated.resources.usage_row
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The title of the confirmation asking to delete [this].
 */
@Composable
internal fun RelationSubject.deleteConfirmationTitle() = when (this) {
    is RelationSubject.Type -> stringResource(Res.string.delete_confirmation_title_type, name)
    is RelationSubject.Scene -> stringResource(Res.string.delete_confirmation_title_scene, name)
    is RelationSubject.Property -> stringResource(Res.string.delete_confirmation_title_property, name)
    is RelationSubject.Page -> stringResource(Res.string.page_delete_title, name)
    is RelationSubject.Image -> stringResource(Res.string.document_delete_title, path)
    is RelationSubject.Resource -> stringResource(Res.string.delete_confirmation_title_resource, path)
    is RelationSubject.Timer -> stringResource(Res.string.delete_confirmation_title_timer, name)
    is RelationSubject.Routine -> stringResource(Res.string.delete_confirmation_title_routine, name)
    is RelationSubject.State -> stringResource(Res.string.delete_confirmation_title_state, name)
    is RelationSubject.CustomBlock -> stringResource(Res.string.delete_confirmation_title_custom_block, name)
    is RelationSubject.Folder -> stringResource(Res.string.delete_confirmation_title_folder, path)
    is RelationSubject.CustomEvent -> stringResource(Res.string.delete_confirmation_title_custom_event, name)
    is RelationSubject.CastMember -> stringResource(Res.string.delete_confirmation_title_cast_member, name)
    is RelationSubject.Beat -> stringResource(Res.string.delete_confirmation_title_beat, name)
    is RelationSubject.Conversation -> stringResource(Res.string.delete_confirmation_title_conversation, name)
}

/**
 * Where [this] usage is, for people ([UsagePlace.text]).
 */
@Composable
internal fun Usage.placeText() = place.text()

/**
 * Where [this] place is, for people: a place in a type as [typePlaceText] words it.
 */
@Composable
internal fun UsagePlace.text() = when (val place = this) {
    is UsagePlace.InModel -> when (val inModel = place.place) {
        is RelationPlace.Type -> typePlaceText(inModel.name, inModel.eventIndex, inModel.blockIndex)
        is RelationPlace.Text -> stringResource(if (inModel.isCondition) Res.string.usage_place_text_condition else Res.string.usage_place_text, inModel.manager, inModel.textIndex + 1)
        is RelationPlace.KotlinUi -> stringResource(Res.string.usage_place_kotlin_ui, inModel.manager)
        is RelationPlace.CustomEvent -> stringResource(Res.string.usage_place_custom_event, inModel.name)
        is RelationPlace.CastMember -> stringResource(Res.string.usage_place_cast_member, inModel.name)
        is RelationPlace.Scene -> stringResource(Res.string.usage_place_scene, inModel.name)
    }
    is UsagePlace.KotlinFile -> place.path
    is UsagePlace.TextFile -> place.path
    is UsagePlace.ResourceFile -> place.path
    is UsagePlace.Markdown -> PageNaming.nameOf(place.path)?.let { stringResource(Res.string.usage_place_page, it) } ?: place.path
    UsagePlace.GameSettings -> stringResource(Res.string.usage_place_game_settings)
}

/**
 * How [this] usage refers to what is deleted: `Adds Brick`, `Places Brick (40)`.
 */
@Composable
internal fun Usage.relationText() = stringResource(kind.label, subject.toString() + if (count > 1) " ($count)" else "")

/**
 * Where [this] usage is and how it refers to what is deleted, on one line, without the latter when the place says it: the
 * Event `When it collides with: Brick` is all there is to say of colliding with Brick.
 */
@Composable
internal fun Usage.placeAndRelationText(): String {
    val inType = (place as? UsagePlace.InModel)?.place as? RelationPlace.Type
    val parts = inType?.eventIndex?.let { rememberTypePlaceParts(inType.name, it, inType.blockIndex) }
    return if (parts?.names(subject) == true) placeText() else stringResource(Res.string.usage_row, placeText(), relationText())
}

/**
 * Whether what [this] is called names [subject]: an Event does what it reacts to, a Block nothing but its own kind.
 */
internal fun TypePlaceParts.names(subject: RelationSubject): Boolean = block == null && when (subject) {
    is RelationSubject.Type -> !trigger.type.isCustomBlock && trigger.otherActorType == subject.name
    is RelationSubject.Timer -> trigger.timer == subject.name
    is RelationSubject.Routine -> trigger.routine == subject.name
    is RelationSubject.State -> trigger.state == subject.name
    is RelationSubject.Beat -> trigger.beat == subject.name
    is RelationSubject.Conversation -> trigger.conversation == subject.name
    is RelationSubject.CustomEvent -> trigger.customEvent == subject.name
    is RelationSubject.Property, is RelationSubject.Scene, is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Resource,
    is RelationSubject.CustomBlock, is RelationSubject.Folder, is RelationSubject.CastMember,
    -> false
}

/**
 * What a delete does to [this] usage, with how many Blocks go with one that opens a section, which may hold everything written there.
 */
@Composable
internal fun Usage.effectText(): String =
    if (effect == UsageEffect.SECTION_REMOVED && blocksInside > 0) pluralStringResource(Res.plurals.usage_effect_section_removed_with, blocksInside, blocksInside) else effect.text()

@Composable
private fun UsageEffect.text() = stringResource(
    when (this) {
        UsageEffect.BLOCK_REMOVED -> Res.string.usage_effect_block_removed
        UsageEffect.SECTION_REMOVED -> Res.string.usage_effect_section_removed
        UsageEffect.CONDITION_DROPPED -> Res.string.usage_effect_condition_dropped
        UsageEffect.EVENT_REMOVED -> Res.string.usage_effect_event_removed
        UsageEffect.CAST_MEMBER_WITHOUT_TYPE -> Res.string.usage_effect_cast_member_without_type
        UsageEffect.OWN_VALUE_DROPPED -> Res.string.usage_effect_own_value_dropped
        UsageEffect.CONVERSATION_WITH_NOBODY -> Res.string.usage_effect_conversation_with_nobody
        UsageEffect.CUSTOM_BLOCK_WITHOUT_OTHER -> Res.string.usage_effect_custom_block_without_other
        UsageEffect.SPEAKER_UNCHOSEN -> Res.string.usage_effect_speaker_unchosen
        UsageEffect.PAGE_CLEARED -> Res.string.usage_effect_page_cleared
        UsageEffect.BEAT_SCENE_CLEARED -> Res.string.usage_effect_beat_scene_cleared
        UsageEffect.PORTRAIT_CLEARED -> Res.string.usage_effect_portrait_cleared
        UsageEffect.TEXT_REMOVED -> Res.string.usage_effect_text_removed
        UsageEffect.SCENE_VALUES_REMOVED -> Res.string.usage_effect_scene_values_removed
        UsageEffect.STARTING_VALUE_CLEARED -> Res.string.usage_effect_starting_value_cleared
        UsageEffect.CARRIED_ACTOR_DROPPED -> Res.string.usage_effect_carried_actor_dropped
        UsageEffect.SAVED_REFERENCE_CLEARED -> Res.string.usage_effect_saved_reference_cleared
        UsageEffect.ACTORS_REMOVED -> Res.string.usage_effect_actors_removed
        UsageEffect.PLACEHOLDER_TO_TEXT -> Res.string.usage_effect_placeholder_to_text
        UsageEffect.NEW_ACTOR_VALUE_DROPPED -> Res.string.usage_effect_new_actor_value_dropped
        UsageEffect.VALUE_TO_FIXED -> Res.string.usage_effect_value_to_fixed
        UsageEffect.SENSED_TYPE_UNCHOSEN -> Res.string.usage_effect_sensed_type_unchosen
        UsageEffect.ROUTINE_UNCHOSEN -> Res.string.usage_effect_routine_unchosen
        UsageEffect.PLACE_TYPE_UNCHOSEN -> Res.string.usage_effect_place_type_unchosen
        UsageEffect.SIGHT_BLOCKER_DROPPED -> Res.string.usage_effect_sight_blocker_dropped
        UsageEffect.KOTLIN_TO_CHANGE -> Res.string.usage_effect_kotlin_to_change
        UsageEffect.MENTION_TO_TEXT -> Res.string.usage_effect_mention_to_text
        UsageEffect.INHERITED_COPIED -> Res.string.usage_effect_inherited_copied
        UsageEffect.PREVENTS_DELETING -> Res.string.usage_effect_prevents_deleting
        UsageEffect.SPRITE_CLEARED -> Res.string.usage_effect_sprite_cleared
        UsageEffect.FONT_CLEARED -> Res.string.usage_effect_font_cleared
        UsageEffect.MUSIC_CLEARED -> Res.string.usage_effect_music_cleared
        UsageEffect.IMAGE_COPIED -> Res.string.usage_effect_image_copied
        UsageEffect.DELETED_WITH_FOLDER -> Res.string.usage_effect_deleted_with_folder
    },
)

/**
 * Whether [this] usage is something the user still has to deal with: Kotlin to change, or what refuses the delete.
 */
internal val Usage.needsAttention get() = effect == UsageEffect.KOTLIN_TO_CHANGE || effect == UsageEffect.PREVENTS_DELETING
