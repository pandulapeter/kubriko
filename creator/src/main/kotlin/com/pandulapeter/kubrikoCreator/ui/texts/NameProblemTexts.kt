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

import com.pandulapeter.kubrikoCreator.actors.NameProblem
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.error_beat_name_taken
import kubriko.creator.generated.resources.error_carried_actor_name_characters
import kubriko.creator.generated.resources.error_carried_actor_name_first_character
import kubriko.creator.generated.resources.error_cast_member_name_reads_as_note
import kubriko.creator.generated.resources.error_cast_member_name_taken
import kubriko.creator.generated.resources.error_conversation_name_taken
import kubriko.creator.generated.resources.error_custom_block_name_characters
import kubriko.creator.generated.resources.error_custom_block_name_first_character
import kubriko.creator.generated.resources.error_custom_block_name_reserved
import kubriko.creator.generated.resources.error_custom_block_name_taken
import kubriko.creator.generated.resources.error_custom_event_name_reserved
import kubriko.creator.generated.resources.error_custom_event_name_taken
import kubriko.creator.generated.resources.error_document_in_screenplay
import kubriko.creator.generated.resources.error_document_not_markdown
import kubriko.creator.generated.resources.error_file_folder_end
import kubriko.creator.generated.resources.error_file_in_left_out_folder
import kubriko.creator.generated.resources.error_file_name_characters
import kubriko.creator.generated.resources.error_file_name_first_character
import kubriko.creator.generated.resources.error_file_not_text
import kubriko.creator.generated.resources.error_file_of_a_list
import kubriko.creator.generated.resources.error_file_path_too_long
import kubriko.creator.generated.resources.error_folder_name_characters
import kubriko.creator.generated.resources.error_folder_name_end_space
import kubriko.creator.generated.resources.error_folder_name_first_character
import kubriko.creator.generated.resources.error_kotlin_folder
import kubriko.creator.generated.resources.error_name_empty
import kubriko.creator.generated.resources.error_name_keyword
import kubriko.creator.generated.resources.error_name_letter_beyond_a_to_z
import kubriko.creator.generated.resources.error_name_reserved_on_windows
import kubriko.creator.generated.resources.error_page_name_too_long
import kubriko.creator.generated.resources.error_path_part_empty
import kubriko.creator.generated.resources.error_property_name_characters
import kubriko.creator.generated.resources.error_property_name_first_character
import kubriko.creator.generated.resources.error_property_name_reserved
import kubriko.creator.generated.resources.error_property_name_taken
import kubriko.creator.generated.resources.error_resource_name_characters
import kubriko.creator.generated.resources.error_resource_name_first_character
import kubriko.creator.generated.resources.error_routine_name_characters
import kubriko.creator.generated.resources.error_routine_name_first_character
import kubriko.creator.generated.resources.error_rule_group_name_characters
import kubriko.creator.generated.resources.error_rule_group_name_first_character
import kubriko.creator.generated.resources.error_scene_name_characters
import kubriko.creator.generated.resources.error_scene_name_first_character
import kubriko.creator.generated.resources.error_state_name_characters
import kubriko.creator.generated.resources.error_state_name_first_character
import kubriko.creator.generated.resources.error_state_name_taken
import kubriko.creator.generated.resources.error_timer_name_characters
import kubriko.creator.generated.resources.error_timer_name_first_character
import kubriko.creator.generated.resources.error_type_name_base_suffix
import kubriko.creator.generated.resources.error_type_name_characters
import kubriko.creator.generated.resources.error_type_name_first_character
import kubriko.creator.generated.resources.error_type_name_reserved
import kubriko.creator.generated.resources.error_type_name_taken
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [NameProblem].
 */
internal fun NameProblem.toResource(): StringResource = when (this) {
    NameProblem.NAME_EMPTY -> Res.string.error_name_empty
    NameProblem.NAME_LETTER_BEYOND_A_TO_Z -> Res.string.error_name_letter_beyond_a_to_z
    NameProblem.NAME_RESERVED_ON_WINDOWS -> Res.string.error_name_reserved_on_windows
    NameProblem.NAME_KEYWORD -> Res.string.error_name_keyword
    NameProblem.PATH_PART_EMPTY -> Res.string.error_path_part_empty
    NameProblem.FOLDER_FIRST_CHARACTER -> Res.string.error_folder_name_first_character
    NameProblem.FOLDER_CHARACTERS -> Res.string.error_folder_name_characters
    NameProblem.FOLDER_END_SPACE -> Res.string.error_folder_name_end_space
    NameProblem.PROPERTY_FIRST_CHARACTER -> Res.string.error_property_name_first_character
    NameProblem.PROPERTY_CHARACTERS -> Res.string.error_property_name_characters
    NameProblem.PROPERTY_RESERVED -> Res.string.error_property_name_reserved
    NameProblem.PROPERTY_TAKEN -> Res.string.error_property_name_taken
    NameProblem.TIMER_FIRST_CHARACTER -> Res.string.error_timer_name_first_character
    NameProblem.TIMER_CHARACTERS -> Res.string.error_timer_name_characters
    NameProblem.STATE_FIRST_CHARACTER -> Res.string.error_state_name_first_character
    NameProblem.STATE_CHARACTERS -> Res.string.error_state_name_characters
    NameProblem.ROUTINE_FIRST_CHARACTER -> Res.string.error_routine_name_first_character
    NameProblem.ROUTINE_CHARACTERS -> Res.string.error_routine_name_characters
    NameProblem.RULE_GROUP_FIRST_CHARACTER -> Res.string.error_rule_group_name_first_character
    NameProblem.RULE_GROUP_CHARACTERS -> Res.string.error_rule_group_name_characters
    NameProblem.STATE_TAKEN -> Res.string.error_state_name_taken
    NameProblem.CARRIED_ACTOR_FIRST_CHARACTER -> Res.string.error_carried_actor_name_first_character
    NameProblem.CARRIED_ACTOR_CHARACTERS -> Res.string.error_carried_actor_name_characters
    NameProblem.TYPE_BASE_SUFFIX -> Res.string.error_type_name_base_suffix
    NameProblem.TYPE_FIRST_CHARACTER -> Res.string.error_type_name_first_character
    NameProblem.TYPE_CHARACTERS -> Res.string.error_type_name_characters
    NameProblem.TYPE_RESERVED -> Res.string.error_type_name_reserved
    NameProblem.TYPE_TAKEN -> Res.string.error_type_name_taken
    NameProblem.SCENE_FIRST_CHARACTER -> Res.string.error_scene_name_first_character
    NameProblem.SCENE_CHARACTERS -> Res.string.error_scene_name_characters
    NameProblem.PAGE_NAME_TOO_LONG -> Res.string.error_page_name_too_long
    NameProblem.FILE_PATH_TOO_LONG -> Res.string.error_file_path_too_long
    NameProblem.DOCUMENT_NOT_MARKDOWN -> Res.string.error_document_not_markdown
    NameProblem.DOCUMENT_IN_SCREENPLAY -> Res.string.error_document_in_screenplay
    NameProblem.FILE_IN_LEFT_OUT_FOLDER -> Res.string.error_file_in_left_out_folder
    NameProblem.FILE_FIRST_CHARACTER -> Res.string.error_file_name_first_character
    NameProblem.FILE_CHARACTERS -> Res.string.error_file_name_characters
    NameProblem.RESOURCE_FIRST_CHARACTER -> Res.string.error_resource_name_first_character
    NameProblem.RESOURCE_CHARACTERS -> Res.string.error_resource_name_characters
    NameProblem.FILE_OF_A_LIST -> Res.string.error_file_of_a_list
    NameProblem.FILE_NOT_TEXT -> Res.string.error_file_not_text
    NameProblem.KOTLIN_FOLDER -> Res.string.error_kotlin_folder
    NameProblem.FILE_FOLDER_END -> Res.string.error_file_folder_end
    NameProblem.CUSTOM_BLOCK_FIRST_CHARACTER -> Res.string.error_custom_block_name_first_character
    NameProblem.CUSTOM_BLOCK_CHARACTERS -> Res.string.error_custom_block_name_characters
    NameProblem.CUSTOM_BLOCK_RESERVED -> Res.string.error_custom_block_name_reserved
    NameProblem.CUSTOM_BLOCK_TAKEN -> Res.string.error_custom_block_name_taken
    NameProblem.CUSTOM_EVENT_RESERVED -> Res.string.error_custom_event_name_reserved
    NameProblem.CUSTOM_EVENT_TAKEN -> Res.string.error_custom_event_name_taken
    NameProblem.BEAT_TAKEN -> Res.string.error_beat_name_taken
    NameProblem.CONVERSATION_TAKEN -> Res.string.error_conversation_name_taken
    NameProblem.CAST_MEMBER_READS_AS_NOTE -> Res.string.error_cast_member_name_reads_as_note
    NameProblem.CAST_MEMBER_TAKEN -> Res.string.error_cast_member_name_taken
}
