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

import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.assistant_turn_cancelled
import kubriko.creator.generated.resources.error_audio_folder_reserved
import kubriko.creator.generated.resources.error_blocks_nothing_to_replace
import kubriko.creator.generated.resources.error_command_actor_id_empty
import kubriko.creator.generated.resources.error_command_actor_id_invalid
import kubriko.creator.generated.resources.error_command_actor_id_letter_beyond_a_to_z
import kubriko.creator.generated.resources.error_command_actor_id_repeated
import kubriko.creator.generated.resources.error_command_actor_id_taken
import kubriko.creator.generated.resources.error_command_actor_not_here
import kubriko.creator.generated.resources.error_command_actor_type_has_children
import kubriko.creator.generated.resources.error_command_actor_type_only_parent
import kubriko.creator.generated.resources.error_command_actors_empty
import kubriko.creator.generated.resources.error_command_already_under_version_control
import kubriko.creator.generated.resources.error_command_animated_color_not_opaque
import kubriko.creator.generated.resources.error_command_argument_of_other_kind
import kubriko.creator.generated.resources.error_command_argument_repeated
import kubriko.creator.generated.resources.error_command_block_in_kotlin_body
import kubriko.creator.generated.resources.error_command_block_section_marker_between_events
import kubriko.creator.generated.resources.error_command_block_section_unended_not_last
import kubriko.creator.generated.resources.error_command_carried_actor_used
import kubriko.creator.generated.resources.error_command_category_invalid
import kubriko.creator.generated.resources.error_command_change_missing
import kubriko.creator.generated.resources.error_command_change_partly_undone
import kubriko.creator.generated.resources.error_command_changed_outside
import kubriko.creator.generated.resources.error_command_changes_not_written
import kubriko.creator.generated.resources.error_command_choice_unknown
import kubriko.creator.generated.resources.error_command_colors_count
import kubriko.creator.generated.resources.error_command_colors_not_opaque
import kubriko.creator.generated.resources.error_command_commit_conflicts
import kubriko.creator.generated.resources.error_command_commit_message_empty
import kubriko.creator.generated.resources.error_command_composable_file_taken
import kubriko.creator.generated.resources.error_command_composable_name_invalid
import kubriko.creator.generated.resources.error_command_composable_not_written
import kubriko.creator.generated.resources.error_command_convert_changed_since_shown
import kubriko.creator.generated.resources.error_command_convert_class_exists
import kubriko.creator.generated.resources.error_command_convert_failed
import kubriko.creator.generated.resources.error_command_convert_in_a_family
import kubriko.creator.generated.resources.error_command_convert_kotlin_body
import kubriko.creator.generated.resources.error_command_convert_manager_type
import kubriko.creator.generated.resources.error_command_convert_named_elsewhere
import kubriko.creator.generated.resources.error_command_convert_not_generated
import kubriko.creator.generated.resources.error_command_convert_serialization_by_hand
import kubriko.creator.generated.resources.error_command_custom_block_recursion
import kubriko.creator.generated.resources.error_command_custom_block_recursion_in_family
import kubriko.creator.generated.resources.error_command_custom_block_signature_in_family
import kubriko.creator.generated.resources.error_command_custom_event_loop
import kubriko.creator.generated.resources.error_command_custom_event_parameter_is_local
import kubriko.creator.generated.resources.error_command_custom_event_parameter_still_checked
import kubriko.creator.generated.resources.error_command_custom_event_sender_used
import kubriko.creator.generated.resources.error_command_custom_event_sent_by_manager
import kubriko.creator.generated.resources.error_command_custom_event_sent_off_the_frame
import kubriko.creator.generated.resources.error_command_description_invalid
import kubriko.creator.generated.resources.error_command_document_not_moved
import kubriko.creator.generated.resources.error_command_document_taken
import kubriko.creator.generated.resources.error_command_document_too_long
import kubriko.creator.generated.resources.error_command_document_unreadable
import kubriko.creator.generated.resources.error_command_failed
import kubriko.creator.generated.resources.error_command_first_scene_not_followed
import kubriko.creator.generated.resources.error_command_game_settings_unavailable
import kubriko.creator.generated.resources.error_command_generated_code_not_written
import kubriko.creator.generated.resources.error_command_input_invalid
import kubriko.creator.generated.resources.error_command_interactor_offer_read
import kubriko.creator.generated.resources.error_command_interactor_setting_without_interacting
import kubriko.creator.generated.resources.error_command_interactor_taken
import kubriko.creator.generated.resources.error_command_interactor_used
import kubriko.creator.generated.resources.error_command_kotlin_body_file_taken
import kubriko.creator.generated.resources.error_command_kotlin_body_has_blocks
import kubriko.creator.generated.resources.error_command_kotlin_body_in_family
import kubriko.creator.generated.resources.error_command_kotlin_body_not_made
import kubriko.creator.generated.resources.error_command_kotlin_body_not_written
import kubriko.creator.generated.resources.error_command_kotlin_manager_parent_missing
import kubriko.creator.generated.resources.error_command_kotlin_parent_clash
import kubriko.creator.generated.resources.error_command_kotlin_parent_missing
import kubriko.creator.generated.resources.error_command_kotlin_parent_needs
import kubriko.creator.generated.resources.error_command_local_is_property
import kubriko.creator.generated.resources.error_command_local_kind_not_allowed
import kubriko.creator.generated.resources.error_command_local_nothing_to_set
import kubriko.creator.generated.resources.error_command_local_still_checked
import kubriko.creator.generated.resources.error_command_local_taken
import kubriko.creator.generated.resources.error_command_markdown_missing
import kubriko.creator.generated.resources.error_command_mentions_not_followed
import kubriko.creator.generated.resources.error_command_name_differs_only_in_case
import kubriko.creator.generated.resources.error_command_name_unchanged
import kubriko.creator.generated.resources.error_command_new_actor_value_of_other_kind
import kubriko.creator.generated.resources.error_command_new_actor_value_repeated
import kubriko.creator.generated.resources.error_command_new_actor_values_without_type
import kubriko.creator.generated.resources.error_command_no_actor_types
import kubriko.creator.generated.resources.error_command_no_repository
import kubriko.creator.generated.resources.error_command_not_a_generated_file
import kubriko.creator.generated.resources.error_command_not_changed_by_hand
import kubriko.creator.generated.resources.error_command_nothing_to_commit
import kubriko.creator.generated.resources.error_command_number_edge_across
import kubriko.creator.generated.resources.error_command_number_edge_not_taken
import kubriko.creator.generated.resources.error_command_number_invalid
import kubriko.creator.generated.resources.error_command_only_parent_has_actors
import kubriko.creator.generated.resources.error_command_opacity_out_of_range
import kubriko.creator.generated.resources.error_command_page_image_outside_project
import kubriko.creator.generated.resources.error_command_page_image_source
import kubriko.creator.generated.resources.error_command_page_image_unreadable
import kubriko.creator.generated.resources.error_command_page_not_moved
import kubriko.creator.generated.resources.error_command_page_not_utf8
import kubriko.creator.generated.resources.error_command_page_taken
import kubriko.creator.generated.resources.error_command_page_too_long
import kubriko.creator.generated.resources.error_command_parameter_is_property
import kubriko.creator.generated.resources.error_command_parameter_kind_not_allowed
import kubriko.creator.generated.resources.error_command_parameter_still_checked
import kubriko.creator.generated.resources.error_command_parameter_taken
import kubriko.creator.generated.resources.error_command_parent_cycle
import kubriko.creator.generated.resources.error_command_parent_event_not_copied
import kubriko.creator.generated.resources.error_command_parent_property_kind
import kubriko.creator.generated.resources.error_command_plan_invalid
import kubriko.creator.generated.resources.error_command_plan_outside_panel
import kubriko.creator.generated.resources.error_command_play_duration_invalid
import kubriko.creator.generated.resources.error_command_play_target_missing
import kubriko.creator.generated.resources.error_command_project_block_kotlin_body
import kubriko.creator.generated.resources.error_command_project_block_not_moved
import kubriko.creator.generated.resources.error_command_project_block_routine
import kubriko.creator.generated.resources.error_command_project_block_timer
import kubriko.creator.generated.resources.error_command_project_closed
import kubriko.creator.generated.resources.error_command_project_settings_empty
import kubriko.creator.generated.resources.error_command_project_settings_unavailable
import kubriko.creator.generated.resources.error_command_project_takes_custom_blocks
import kubriko.creator.generated.resources.error_command_property_called
import kubriko.creator.generated.resources.error_command_property_inherited
import kubriko.creator.generated.resources.error_command_property_is_custom_event_parameter
import kubriko.creator.generated.resources.error_command_property_is_local
import kubriko.creator.generated.resources.error_command_property_is_parameter
import kubriko.creator.generated.resources.error_command_property_kind_changed
import kubriko.creator.generated.resources.error_command_property_kind_in_descendant
import kubriko.creator.generated.resources.error_command_property_kind_not_allowed
import kubriko.creator.generated.resources.error_command_property_value_invalid
import kubriko.creator.generated.resources.error_command_question_invalid
import kubriko.creator.generated.resources.error_command_relations_subject
import kubriko.creator.generated.resources.error_command_resource_content_mismatch
import kubriko.creator.generated.resources.error_command_resource_folder_not_moved
import kubriko.creator.generated.resources.error_command_resource_kind_changed
import kubriko.creator.generated.resources.error_command_resource_not_deleted
import kubriko.creator.generated.resources.error_command_resource_not_moved
import kubriko.creator.generated.resources.error_command_resource_not_moved_back
import kubriko.creator.generated.resources.error_command_resource_path_invalid
import kubriko.creator.generated.resources.error_command_resource_source_extension
import kubriko.creator.generated.resources.error_command_resource_source_unreadable
import kubriko.creator.generated.resources.error_command_resource_taken
import kubriko.creator.generated.resources.error_command_result_blocks_left
import kubriko.creator.generated.resources.error_command_result_called_in_kotlin
import kubriko.creator.generated.resources.error_command_result_not_given
import kubriko.creator.generated.resources.error_command_result_of_custom_block_taking_time
import kubriko.creator.generated.resources.error_command_result_returned_in_kotlin
import kubriko.creator.generated.resources.error_command_result_still_read
import kubriko.creator.generated.resources.error_command_routine_name_taken
import kubriko.creator.generated.resources.error_command_routine_taken
import kubriko.creator.generated.resources.error_command_rule_already_there
import kubriko.creator.generated.resources.error_command_rule_other_group
import kubriko.creator.generated.resources.error_command_rule_other_sections
import kubriko.creator.generated.resources.error_command_rule_section_unended_not_last
import kubriko.creator.generated.resources.error_command_rule_target_not_deciding
import kubriko.creator.generated.resources.error_command_rule_unknown
import kubriko.creator.generated.resources.error_command_run_declined
import kubriko.creator.generated.resources.error_command_scale_negative
import kubriko.creator.generated.resources.error_command_screenplay_settings_unreadable
import kubriko.creator.generated.resources.error_command_sentence_invalid
import kubriko.creator.generated.resources.error_command_sentence_parameter_repeated
import kubriko.creator.generated.resources.error_command_sentence_parameter_unknown
import kubriko.creator.generated.resources.error_command_sentence_parameter_unknown_no_parameters
import kubriko.creator.generated.resources.error_command_shake_negative
import kubriko.creator.generated.resources.error_command_size_invalid
import kubriko.creator.generated.resources.error_command_size_negative
import kubriko.creator.generated.resources.error_command_speed_random_every_frame
import kubriko.creator.generated.resources.error_command_state_carrying_first
import kubriko.creator.generated.resources.error_command_state_spelled_twice
import kubriko.creator.generated.resources.error_command_summary_invalid
import kubriko.creator.generated.resources.error_command_text_condition_not_allowed
import kubriko.creator.generated.resources.error_command_text_size_invalid
import kubriko.creator.generated.resources.error_command_timer_taken
import kubriko.creator.generated.resources.error_command_upgrade_by_hand
import kubriko.creator.generated.resources.error_command_upgrade_changed_since_shown
import kubriko.creator.generated.resources.error_command_upgrade_not_needed
import kubriko.creator.generated.resources.error_command_upgrade_not_written
import kubriko.creator.generated.resources.error_command_volume_out_of_range
import kubriko.creator.generated.resources.error_command_zoom_out_of_range
import kubriko.creator.generated.resources.error_file_not_put_in_folder
import kubriko.creator.generated.resources.error_folder_already_there
import kubriko.creator.generated.resources.error_folder_exists
import kubriko.creator.generated.resources.error_folder_into_itself
import kubriko.creator.generated.resources.error_folder_not_empty
import kubriko.creator.generated.resources.error_folder_top
import kubriko.creator.generated.resources.error_game_command_failed
import kubriko.creator.generated.resources.error_game_duration_invalid
import kubriko.creator.generated.resources.error_game_keys_count
import kubriko.creator.generated.resources.error_game_keys_or_steps
import kubriko.creator.generated.resources.error_game_no_answer
import kubriko.creator.generated.resources.error_game_not_on_desktop
import kubriko.creator.generated.resources.error_game_not_running
import kubriko.creator.generated.resources.error_game_steps_count
import kubriko.creator.generated.resources.error_game_steps_duration
import kubriko.creator.generated.resources.error_game_unsupported
import kubriko.creator.generated.resources.error_mcp_internal
import kubriko.creator.generated.resources.warning_resource_audio_not_followed
import kubriko.creator.generated.resources.warning_resource_named_in_code
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [CommandProblem].
 */
internal fun CommandProblem.toResource(): StringResource = when (this) {
    CommandProblem.CUSTOM_BLOCK_RECURSION, CommandProblem.CUSTOM_BLOCK_RECURSION_IN_FAMILY, CommandProblem.ARGUMENT_OF_OTHER_KIND, CommandProblem.NEW_ACTOR_VALUES_WITHOUT_TYPE, CommandProblem.NEW_ACTOR_VALUE_OF_OTHER_KIND, CommandProblem.NEW_ACTOR_VALUE_REPEATED, CommandProblem.ARGUMENT_REPEATED, CommandProblem.PARAMETER_STILL_CHECKED, CommandProblem.PARAMETER_TAKEN, CommandProblem.PARAMETER_IS_PROPERTY, CommandProblem.PROPERTY_IS_PARAMETER, CommandProblem.CUSTOM_BLOCK_SIGNATURE_IN_FAMILY,
    CommandProblem.CHOICE_UNKNOWN, CommandProblem.ACTOR_NOT_HERE, CommandProblem.PROPERTY_CALLED, CommandProblem.RESULT_NOT_GIVEN, CommandProblem.RESULT_STILL_READ, CommandProblem.RESULT_OF_CUSTOM_BLOCK_TAKING_TIME, CommandProblem.RESULT_BLOCKS_LEFT, CommandProblem.RESULT_RETURNED_IN_KOTLIN, CommandProblem.RESULT_CALLED_IN_KOTLIN, CommandProblem.KOTLIN_BODY_IN_FAMILY, CommandProblem.KOTLIN_BODY_HAS_BLOCKS, CommandProblem.KOTLIN_BODY_NOT_MADE, CommandProblem.PROJECT_TAKES_CUSTOM_BLOCKS, CommandProblem.PROJECT_BLOCK_NOT_MOVED, CommandProblem.PROJECT_BLOCK_TIMER, CommandProblem.PROJECT_BLOCK_ROUTINE, CommandProblem.PROJECT_BLOCK_KOTLIN_BODY, CommandProblem.KOTLIN_BODY_FILE_TAKEN, CommandProblem.KOTLIN_BODY_NOT_WRITTEN, CommandProblem.BLOCK_IN_KOTLIN_BODY,
    CommandProblem.PROPERTY_KIND_NOT_ALLOWED, CommandProblem.LOCAL_NOTHING_TO_SET, CommandProblem.PARAMETER_KIND_NOT_ALLOWED, CommandProblem.LOCAL_KIND_NOT_ALLOWED, CommandProblem.LOCAL_TAKEN, CommandProblem.LOCAL_IS_PROPERTY, CommandProblem.PROPERTY_IS_LOCAL, CommandProblem.LOCAL_STILL_CHECKED,
    CommandProblem.SENTENCE_INVALID, CommandProblem.SENTENCE_PARAMETER_UNKNOWN, CommandProblem.SENTENCE_PARAMETER_UNKNOWN_NO_PARAMETERS, CommandProblem.SENTENCE_PARAMETER_REPEATED, CommandProblem.CATEGORY_INVALID,
    -> customBlockResource()
    CommandProblem.NUMBER_EDGE_ACROSS, CommandProblem.NUMBER_EDGE_NOT_TAKEN, CommandProblem.OPACITY_OUT_OF_RANGE, CommandProblem.VOLUME_OUT_OF_RANGE, CommandProblem.ZOOM_OUT_OF_RANGE, CommandProblem.SHAKE_NEGATIVE, CommandProblem.SIZE_NEGATIVE,
    CommandProblem.ANIMATED_COLOR_NOT_OPAQUE, CommandProblem.SPEED_RANDOM_EVERY_FRAME, CommandProblem.SCALE_NEGATIVE, CommandProblem.COLORS_COUNT, CommandProblem.COLORS_NOT_OPAQUE, CommandProblem.NUMBER_INVALID,
    -> blockValueResource()
    CommandProblem.ACTOR_TYPE_HAS_CHILDREN, CommandProblem.PARENT_EVENT_NOT_COPIED, CommandProblem.ACTOR_TYPE_ONLY_PARENT, CommandProblem.ONLY_PARENT_HAS_ACTORS,
    CommandProblem.KOTLIN_PARENT_MISSING, CommandProblem.KOTLIN_MANAGER_PARENT_MISSING, CommandProblem.KOTLIN_PARENT_CLASH, CommandProblem.KOTLIN_PARENT_NEEDS,
    CommandProblem.PARENT_CYCLE, CommandProblem.PARENT_PROPERTY_KIND, CommandProblem.PROPERTY_KIND_IN_DESCENDANT, CommandProblem.PROPERTY_INHERITED,
    -> familyResource()
    CommandProblem.CONVERT_MANAGER_TYPE, CommandProblem.CONVERT_IN_A_FAMILY, CommandProblem.CONVERT_KOTLIN_BODY, CommandProblem.CONVERT_NAMED_ELSEWHERE, CommandProblem.CONVERT_NOT_GENERATED,
    CommandProblem.CONVERT_CLASS_EXISTS, CommandProblem.CONVERT_CHANGED_SINCE_SHOWN, CommandProblem.CONVERT_FAILED, CommandProblem.CONVERT_SERIALIZATION_BY_HAND,
    CommandProblem.NOT_CHANGED_BY_HAND, CommandProblem.NOT_A_GENERATED_FILE,
    -> generatedCodeResource()
    CommandProblem.GAME_COMMAND_FAILED, CommandProblem.GAME_DURATION_INVALID, CommandProblem.GAME_KEYS_COUNT, CommandProblem.GAME_KEYS_OR_STEPS, CommandProblem.GAME_STEPS_COUNT,
    CommandProblem.GAME_STEPS_DURATION, CommandProblem.GAME_NO_ANSWER, CommandProblem.GAME_NOT_ON_DESKTOP, CommandProblem.GAME_NOT_RUNNING, CommandProblem.GAME_UNSUPPORTED,
    -> gameResource()
    CommandProblem.CUSTOM_EVENT_LOOP, CommandProblem.CUSTOM_EVENT_SENT_OFF_THE_FRAME, CommandProblem.CUSTOM_EVENT_SENT_BY_MANAGER, CommandProblem.CUSTOM_EVENT_SENDER_USED, CommandProblem.CUSTOM_EVENT_PARAMETER_STILL_CHECKED, CommandProblem.CUSTOM_EVENT_PARAMETER_IS_LOCAL, CommandProblem.PROPERTY_IS_CUSTOM_EVENT_PARAMETER,
    -> customEventResource()
    CommandProblem.FOLDER_EXISTS, CommandProblem.FOLDER_TOP, CommandProblem.FOLDER_INTO_ITSELF, CommandProblem.FOLDER_ALREADY_THERE, CommandProblem.FOLDER_NOT_EMPTY, CommandProblem.FILE_NOT_PUT_IN_FOLDER,
    -> folderResource()
    CommandProblem.TURN_CANCELLED -> Res.string.assistant_turn_cancelled
    CommandProblem.RUN_DECLINED -> Res.string.error_command_run_declined
    CommandProblem.COMPOSABLE_FILE_TAKEN -> Res.string.error_command_composable_file_taken
    CommandProblem.COMPOSABLE_NAME_INVALID -> Res.string.error_command_composable_name_invalid
    CommandProblem.COMPOSABLE_NOT_WRITTEN -> Res.string.error_command_composable_not_written
    CommandProblem.BLOCK_SECTION_MARKER_BETWEEN_EVENTS -> Res.string.error_command_block_section_marker_between_events
    CommandProblem.BLOCK_SECTION_UNENDED_NOT_LAST -> Res.string.error_command_block_section_unended_not_last
    CommandProblem.ACTOR_ID_EMPTY -> Res.string.error_command_actor_id_empty
    CommandProblem.ACTOR_ID_LETTER_BEYOND_A_TO_Z -> Res.string.error_command_actor_id_letter_beyond_a_to_z
    CommandProblem.ACTOR_ID_INVALID -> Res.string.error_command_actor_id_invalid
    CommandProblem.ACTOR_ID_REPEATED -> Res.string.error_command_actor_id_repeated
    CommandProblem.ACTOR_ID_TAKEN -> Res.string.error_command_actor_id_taken
    CommandProblem.ACTORS_EMPTY -> Res.string.error_command_actors_empty
    CommandProblem.ALREADY_UNDER_VERSION_CONTROL -> Res.string.error_command_already_under_version_control
    CommandProblem.AUDIO_FOLDER_RESERVED -> Res.string.error_audio_folder_reserved
    CommandProblem.BLOCKS_NOTHING_TO_REPLACE -> Res.string.error_blocks_nothing_to_replace
    CommandProblem.CHANGE_PARTLY_UNDONE -> Res.string.error_command_change_partly_undone
    CommandProblem.CHANGE_MISSING -> Res.string.error_command_change_missing
    CommandProblem.CHANGED_OUTSIDE -> Res.string.error_command_changed_outside
    CommandProblem.CHANGES_NOT_WRITTEN -> Res.string.error_command_changes_not_written
    CommandProblem.COMMIT_CONFLICTS -> Res.string.error_command_commit_conflicts
    CommandProblem.COMMIT_MESSAGE_EMPTY -> Res.string.error_command_commit_message_empty
    CommandProblem.DESCRIPTION_INVALID -> Res.string.error_command_description_invalid
    CommandProblem.FAILED -> Res.string.error_command_failed
    CommandProblem.GENERATED_CODE_NOT_WRITTEN -> Res.string.error_command_generated_code_not_written
    CommandProblem.INPUT_INVALID -> Res.string.error_command_input_invalid
    CommandProblem.NO_ACTOR_TYPES -> Res.string.error_command_no_actor_types
    CommandProblem.NO_REPOSITORY -> Res.string.error_command_no_repository
    CommandProblem.PROJECT_CLOSED -> Res.string.error_command_project_closed
    CommandProblem.NAME_UNCHANGED -> Res.string.error_command_name_unchanged
    CommandProblem.NAME_DIFFERS_ONLY_IN_CASE -> Res.string.error_command_name_differs_only_in_case
    CommandProblem.NOTHING_TO_COMMIT -> Res.string.error_command_nothing_to_commit
    CommandProblem.DOCUMENT_NOT_MOVED -> Res.string.error_command_document_not_moved
    CommandProblem.DOCUMENT_TAKEN -> Res.string.error_command_document_taken
    CommandProblem.DOCUMENT_TOO_LONG -> Res.string.error_command_document_too_long
    CommandProblem.DOCUMENT_UNREADABLE -> Res.string.error_command_document_unreadable
    CommandProblem.PAGE_NOT_MOVED -> Res.string.error_command_page_not_moved
    CommandProblem.PAGE_NOT_UTF8 -> Res.string.error_command_page_not_utf8
    CommandProblem.MENTIONS_NOT_FOLLOWED -> Res.string.error_command_mentions_not_followed
    CommandProblem.MARKDOWN_MISSING -> Res.string.error_command_markdown_missing
    CommandProblem.PAGE_IMAGE_SOURCE -> Res.string.error_command_page_image_source
    CommandProblem.PAGE_IMAGE_UNREADABLE -> Res.string.error_command_page_image_unreadable
    CommandProblem.PAGE_IMAGE_OUTSIDE_PROJECT -> Res.string.error_command_page_image_outside_project
    CommandProblem.SCREENPLAY_SETTINGS_UNREADABLE -> Res.string.error_command_screenplay_settings_unreadable
    CommandProblem.QUESTION_INVALID -> Res.string.error_command_question_invalid
    CommandProblem.PLAN_INVALID -> Res.string.error_command_plan_invalid
    CommandProblem.PLAN_OUTSIDE_PANEL -> Res.string.error_command_plan_outside_panel
    CommandProblem.SUMMARY_INVALID -> Res.string.error_command_summary_invalid
    CommandProblem.PAGE_TAKEN -> Res.string.error_command_page_taken
    CommandProblem.PAGE_TOO_LONG -> Res.string.error_command_page_too_long
    CommandProblem.PLAY_DURATION_INVALID -> Res.string.error_command_play_duration_invalid
    CommandProblem.PLAY_TARGET_MISSING -> Res.string.error_command_play_target_missing
    CommandProblem.FIRST_SCENE_NOT_FOLLOWED -> Res.string.error_command_first_scene_not_followed
    CommandProblem.GAME_SETTINGS_UNAVAILABLE -> Res.string.error_command_game_settings_unavailable
    CommandProblem.PROJECT_SETTINGS_EMPTY -> Res.string.error_command_project_settings_empty
    CommandProblem.PROJECT_SETTINGS_UNAVAILABLE -> Res.string.error_command_project_settings_unavailable
    CommandProblem.PROPERTY_KIND_CHANGED -> Res.string.error_command_property_kind_changed
    CommandProblem.PROPERTY_VALUE_INVALID -> Res.string.error_command_property_value_invalid
    CommandProblem.RELATIONS_SUBJECT -> Res.string.error_command_relations_subject
    CommandProblem.RESOURCE_CONTENT_MISMATCH -> Res.string.error_command_resource_content_mismatch
    CommandProblem.RESOURCE_KIND_CHANGED -> Res.string.error_command_resource_kind_changed
    CommandProblem.RESOURCE_AUDIO_NOT_FOLLOWED -> Res.string.warning_resource_audio_not_followed
    CommandProblem.RESOURCE_NAMED_IN_CODE -> Res.string.warning_resource_named_in_code
    CommandProblem.RESOURCE_FOLDER_NOT_MOVED -> Res.string.error_command_resource_folder_not_moved
    CommandProblem.RESOURCE_NOT_MOVED_BACK -> Res.string.error_command_resource_not_moved_back
    CommandProblem.SCENE_ACTOR_NOT_BLOCK_BUILT, CommandProblem.SCENE_MARKER_ONLY_POSITION_AND_NAME, CommandProblem.SCENE_MARKER_WITHOUT_GENERATED_CODE, CommandProblem.SCENE_ACTOR_WITHOUT_POSITION, CommandProblem.SCENE_ACTOR_NOT_CREATED, CommandProblem.SCENE_CONTENT_INVALID, CommandProblem.SCENE_INVALID, CommandProblem.SCENE_IS_FIRST, CommandProblem.SCENE_VALUE_NAMED_TWICE, CommandProblem.SCENE_VALUES_NOTHING_TO_CHANGE, CommandProblem.SCENE_FOLDER_RESERVED, CommandProblem.SCENE_NAME_TAKEN, CommandProblem.SCENE_NOT_MOVED, CommandProblem.SCENE_NAMED_IN_CODE,
    -> sceneResource()
    CommandProblem.RESOURCE_NOT_DELETED -> Res.string.error_command_resource_not_deleted
    CommandProblem.RESOURCE_NOT_MOVED -> Res.string.error_command_resource_not_moved
    CommandProblem.RESOURCE_PATH_INVALID -> Res.string.error_command_resource_path_invalid
    CommandProblem.RESOURCE_SOURCE_EXTENSION -> Res.string.error_command_resource_source_extension
    CommandProblem.RESOURCE_SOURCE_UNREADABLE -> Res.string.error_command_resource_source_unreadable
    CommandProblem.RESOURCE_TAKEN -> Res.string.error_command_resource_taken
    CommandProblem.SIZE_INVALID -> Res.string.error_command_size_invalid
    CommandProblem.TEXT_SIZE_INVALID -> Res.string.error_command_text_size_invalid
    CommandProblem.TEXT_CONDITION_NOT_ALLOWED -> Res.string.error_command_text_condition_not_allowed
    CommandProblem.TIMER_TAKEN -> Res.string.error_command_timer_taken
    CommandProblem.INTERACTOR_TAKEN -> Res.string.error_command_interactor_taken
    CommandProblem.INTERACTOR_USED -> Res.string.error_command_interactor_used
    CommandProblem.INTERACTOR_SETTING_WITHOUT_INTERACTING -> Res.string.error_command_interactor_setting_without_interacting
    CommandProblem.INTERACTOR_OFFER_READ -> Res.string.error_command_interactor_offer_read
    CommandProblem.STATE_SPELLED_TWICE -> Res.string.error_command_state_spelled_twice
    CommandProblem.CARRIED_ACTOR_USED -> Res.string.error_command_carried_actor_used
    CommandProblem.STATE_CARRYING_FIRST -> Res.string.error_command_state_carrying_first
    CommandProblem.ROUTINE_TAKEN -> Res.string.error_command_routine_taken
    CommandProblem.ROUTINE_NAME_TAKEN -> Res.string.error_command_routine_name_taken
    CommandProblem.RULE_UNKNOWN -> Res.string.error_command_rule_unknown
    CommandProblem.RULE_TARGET_NOT_DECIDING -> Res.string.error_command_rule_target_not_deciding
    CommandProblem.RULE_OTHER_SECTIONS -> Res.string.error_command_rule_other_sections
    CommandProblem.RULE_ALREADY_THERE -> Res.string.error_command_rule_already_there
    CommandProblem.RULE_OTHER_GROUP -> Res.string.error_command_rule_other_group
    CommandProblem.RULE_SECTION_UNENDED_NOT_LAST -> Res.string.error_command_rule_section_unended_not_last
    CommandProblem.UPGRADE_BY_HAND, CommandProblem.UPGRADE_CHANGED_SINCE_SHOWN, CommandProblem.UPGRADE_NOT_NEEDED, CommandProblem.UPGRADE_NOT_WRITTEN -> upgradeResource()
    CommandProblem.INTERNAL -> Res.string.error_mcp_internal
}

/**
 * Why a Block's value can't be taken, which [toResource] hands here.
 */
private fun CommandProblem.blockValueResource(): StringResource = when (this) {
    CommandProblem.NUMBER_EDGE_ACROSS -> Res.string.error_command_number_edge_across
    CommandProblem.NUMBER_EDGE_NOT_TAKEN -> Res.string.error_command_number_edge_not_taken
    CommandProblem.OPACITY_OUT_OF_RANGE -> Res.string.error_command_opacity_out_of_range
    CommandProblem.VOLUME_OUT_OF_RANGE -> Res.string.error_command_volume_out_of_range
    CommandProblem.ZOOM_OUT_OF_RANGE -> Res.string.error_command_zoom_out_of_range
    CommandProblem.SHAKE_NEGATIVE -> Res.string.error_command_shake_negative
    CommandProblem.SIZE_NEGATIVE -> Res.string.error_command_size_negative
    CommandProblem.ANIMATED_COLOR_NOT_OPAQUE -> Res.string.error_command_animated_color_not_opaque
    CommandProblem.SPEED_RANDOM_EVERY_FRAME -> Res.string.error_command_speed_random_every_frame
    CommandProblem.SCALE_NEGATIVE -> Res.string.error_command_scale_negative
    CommandProblem.COLORS_COUNT -> Res.string.error_command_colors_count
    CommandProblem.COLORS_NOT_OPAQUE -> Res.string.error_command_colors_not_opaque
    CommandProblem.NUMBER_INVALID -> Res.string.error_command_number_invalid
    else -> error("$this isn't about a Block's value.")
}

/**
 * Why a family of Actor types refused a change, which [toResource] hands here.
 */
private fun CommandProblem.familyResource(): StringResource = when (this) {
    CommandProblem.PARENT_EVENT_NOT_COPIED -> Res.string.error_command_parent_event_not_copied
    CommandProblem.ACTOR_TYPE_HAS_CHILDREN -> Res.string.error_command_actor_type_has_children
    CommandProblem.ACTOR_TYPE_ONLY_PARENT -> Res.string.error_command_actor_type_only_parent
    CommandProblem.ONLY_PARENT_HAS_ACTORS -> Res.string.error_command_only_parent_has_actors
    CommandProblem.PARENT_CYCLE -> Res.string.error_command_parent_cycle
    CommandProblem.KOTLIN_PARENT_MISSING -> Res.string.error_command_kotlin_parent_missing
    CommandProblem.KOTLIN_MANAGER_PARENT_MISSING -> Res.string.error_command_kotlin_manager_parent_missing
    CommandProblem.KOTLIN_PARENT_CLASH -> Res.string.error_command_kotlin_parent_clash
    CommandProblem.KOTLIN_PARENT_NEEDS -> Res.string.error_command_kotlin_parent_needs
    CommandProblem.PARENT_PROPERTY_KIND -> Res.string.error_command_parent_property_kind
    CommandProblem.PROPERTY_KIND_IN_DESCENDANT -> Res.string.error_command_property_kind_in_descendant
    CommandProblem.PROPERTY_INHERITED -> Res.string.error_command_property_inherited
    else -> error("$this isn't about a family of Actor types.")
}

/**
 * Why converting an Actor type to code, or discarding the changes made by hand to generated code, was refused or went
 * wrong, which [toResource] hands here.
 */
private fun CommandProblem.generatedCodeResource(): StringResource = when (this) {
    CommandProblem.NOT_CHANGED_BY_HAND -> Res.string.error_command_not_changed_by_hand
    CommandProblem.NOT_A_GENERATED_FILE -> Res.string.error_command_not_a_generated_file
    CommandProblem.CONVERT_MANAGER_TYPE -> Res.string.error_command_convert_manager_type
    CommandProblem.CONVERT_IN_A_FAMILY -> Res.string.error_command_convert_in_a_family
    CommandProblem.CONVERT_KOTLIN_BODY -> Res.string.error_command_convert_kotlin_body
    CommandProblem.CONVERT_NAMED_ELSEWHERE -> Res.string.error_command_convert_named_elsewhere
    CommandProblem.CONVERT_NOT_GENERATED -> Res.string.error_command_convert_not_generated
    CommandProblem.CONVERT_CLASS_EXISTS -> Res.string.error_command_convert_class_exists
    CommandProblem.CONVERT_CHANGED_SINCE_SHOWN -> Res.string.error_command_convert_changed_since_shown
    CommandProblem.CONVERT_FAILED -> Res.string.error_command_convert_failed
    CommandProblem.CONVERT_SERIALIZATION_BY_HAND -> Res.string.error_command_convert_serialization_by_hand
    else -> error("$this isn't about generated code.")
}

/**
 * Why a game tool couldn't do what it was asked, which [toResource] hands here.
 */
private fun CommandProblem.gameResource(): StringResource = when (this) {
    CommandProblem.GAME_COMMAND_FAILED -> Res.string.error_game_command_failed
    CommandProblem.GAME_DURATION_INVALID -> Res.string.error_game_duration_invalid
    CommandProblem.GAME_KEYS_COUNT -> Res.string.error_game_keys_count
    CommandProblem.GAME_KEYS_OR_STEPS -> Res.string.error_game_keys_or_steps
    CommandProblem.GAME_STEPS_COUNT -> Res.string.error_game_steps_count
    CommandProblem.GAME_STEPS_DURATION -> Res.string.error_game_steps_duration
    CommandProblem.GAME_NO_ANSWER -> Res.string.error_game_no_answer
    CommandProblem.GAME_NOT_ON_DESKTOP -> Res.string.error_game_not_on_desktop
    CommandProblem.GAME_NOT_RUNNING -> Res.string.error_game_not_running
    CommandProblem.GAME_UNSUPPORTED -> Res.string.error_game_unsupported
    else -> error("$this isn't about the game tools.")
}

/**
 * Why the project's template files weren't upgraded, which [toResource] hands here.
 */
private fun CommandProblem.upgradeResource(): StringResource = when (this) {
    CommandProblem.UPGRADE_BY_HAND -> Res.string.error_command_upgrade_by_hand
    CommandProblem.UPGRADE_CHANGED_SINCE_SHOWN -> Res.string.error_command_upgrade_changed_since_shown
    CommandProblem.UPGRADE_NOT_NEEDED -> Res.string.error_command_upgrade_not_needed
    CommandProblem.UPGRADE_NOT_WRITTEN -> Res.string.error_command_upgrade_not_written
    else -> error("$this isn't about the template upgrade.")
}

/**
 * Why a folder can't be made, moved, or deleted, or a file put in one, which [toResource] hands here.
 */
private fun CommandProblem.folderResource(): StringResource = when (this) {
    CommandProblem.FOLDER_EXISTS -> Res.string.error_folder_exists
    CommandProblem.FOLDER_TOP -> Res.string.error_folder_top
    CommandProblem.FOLDER_INTO_ITSELF -> Res.string.error_folder_into_itself
    CommandProblem.FOLDER_ALREADY_THERE -> Res.string.error_folder_already_there
    CommandProblem.FOLDER_NOT_EMPTY -> Res.string.error_folder_not_empty
    CommandProblem.FILE_NOT_PUT_IN_FOLDER -> Res.string.error_file_not_put_in_folder
    else -> error("$this isn't about folders.")
}

/**
 * Why a custom Event can't be changed, sent, or received as asked, which [toResource] hands here.
 */
private fun CommandProblem.customEventResource(): StringResource = when (this) {
    CommandProblem.CUSTOM_EVENT_LOOP -> Res.string.error_command_custom_event_loop
    CommandProblem.CUSTOM_EVENT_SENT_OFF_THE_FRAME -> Res.string.error_command_custom_event_sent_off_the_frame
    CommandProblem.CUSTOM_EVENT_SENT_BY_MANAGER -> Res.string.error_command_custom_event_sent_by_manager
    CommandProblem.CUSTOM_EVENT_SENDER_USED -> Res.string.error_command_custom_event_sender_used
    CommandProblem.CUSTOM_EVENT_PARAMETER_STILL_CHECKED -> Res.string.error_command_custom_event_parameter_still_checked
    CommandProblem.CUSTOM_EVENT_PARAMETER_IS_LOCAL -> Res.string.error_command_custom_event_parameter_is_local
    CommandProblem.PROPERTY_IS_CUSTOM_EVENT_PARAMETER -> Res.string.error_command_property_is_custom_event_parameter
    else -> error("$this isn't about custom Events.")
}

private fun CommandProblem.customBlockResource(): StringResource = when (this) {
    CommandProblem.CUSTOM_BLOCK_RECURSION -> Res.string.error_command_custom_block_recursion
    CommandProblem.CUSTOM_BLOCK_RECURSION_IN_FAMILY -> Res.string.error_command_custom_block_recursion_in_family
    CommandProblem.ARGUMENT_OF_OTHER_KIND -> Res.string.error_command_argument_of_other_kind
    CommandProblem.NEW_ACTOR_VALUES_WITHOUT_TYPE -> Res.string.error_command_new_actor_values_without_type
    CommandProblem.NEW_ACTOR_VALUE_OF_OTHER_KIND -> Res.string.error_command_new_actor_value_of_other_kind
    CommandProblem.NEW_ACTOR_VALUE_REPEATED -> Res.string.error_command_new_actor_value_repeated
    CommandProblem.ARGUMENT_REPEATED -> Res.string.error_command_argument_repeated
    CommandProblem.PARAMETER_STILL_CHECKED -> Res.string.error_command_parameter_still_checked
    CommandProblem.PARAMETER_TAKEN -> Res.string.error_command_parameter_taken
    CommandProblem.PARAMETER_IS_PROPERTY -> Res.string.error_command_parameter_is_property
    CommandProblem.PROPERTY_IS_PARAMETER -> Res.string.error_command_property_is_parameter
    CommandProblem.CUSTOM_BLOCK_SIGNATURE_IN_FAMILY -> Res.string.error_command_custom_block_signature_in_family
    CommandProblem.KOTLIN_BODY_IN_FAMILY -> Res.string.error_command_kotlin_body_in_family
    CommandProblem.KOTLIN_BODY_HAS_BLOCKS -> Res.string.error_command_kotlin_body_has_blocks
    CommandProblem.PROJECT_TAKES_CUSTOM_BLOCKS -> Res.string.error_command_project_takes_custom_blocks
    CommandProblem.PROJECT_BLOCK_NOT_MOVED -> Res.string.error_command_project_block_not_moved
    CommandProblem.PROJECT_BLOCK_TIMER -> Res.string.error_command_project_block_timer
    CommandProblem.PROJECT_BLOCK_ROUTINE -> Res.string.error_command_project_block_routine
    CommandProblem.PROJECT_BLOCK_KOTLIN_BODY -> Res.string.error_command_project_block_kotlin_body
    CommandProblem.KOTLIN_BODY_NOT_MADE -> Res.string.error_command_kotlin_body_not_made
    CommandProblem.KOTLIN_BODY_FILE_TAKEN -> Res.string.error_command_kotlin_body_file_taken
    CommandProblem.KOTLIN_BODY_NOT_WRITTEN -> Res.string.error_command_kotlin_body_not_written
    CommandProblem.BLOCK_IN_KOTLIN_BODY -> Res.string.error_command_block_in_kotlin_body
    CommandProblem.PROPERTY_KIND_NOT_ALLOWED -> Res.string.error_command_property_kind_not_allowed
    CommandProblem.LOCAL_NOTHING_TO_SET -> Res.string.error_command_local_nothing_to_set
    CommandProblem.PARAMETER_KIND_NOT_ALLOWED -> Res.string.error_command_parameter_kind_not_allowed
    CommandProblem.LOCAL_KIND_NOT_ALLOWED -> Res.string.error_command_local_kind_not_allowed
    CommandProblem.LOCAL_TAKEN -> Res.string.error_command_local_taken
    CommandProblem.LOCAL_IS_PROPERTY -> Res.string.error_command_local_is_property
    CommandProblem.PROPERTY_IS_LOCAL -> Res.string.error_command_property_is_local
    CommandProblem.LOCAL_STILL_CHECKED -> Res.string.error_command_local_still_checked
    CommandProblem.ACTOR_NOT_HERE -> Res.string.error_command_actor_not_here
    CommandProblem.CHOICE_UNKNOWN -> Res.string.error_command_choice_unknown
    CommandProblem.PROPERTY_CALLED -> Res.string.error_command_property_called
    CommandProblem.RESULT_NOT_GIVEN -> Res.string.error_command_result_not_given
    CommandProblem.RESULT_STILL_READ -> Res.string.error_command_result_still_read
    CommandProblem.RESULT_OF_CUSTOM_BLOCK_TAKING_TIME -> Res.string.error_command_result_of_custom_block_taking_time
    CommandProblem.RESULT_BLOCKS_LEFT -> Res.string.error_command_result_blocks_left
    CommandProblem.RESULT_RETURNED_IN_KOTLIN -> Res.string.error_command_result_returned_in_kotlin
    CommandProblem.RESULT_CALLED_IN_KOTLIN -> Res.string.error_command_result_called_in_kotlin
    CommandProblem.SENTENCE_INVALID -> Res.string.error_command_sentence_invalid
    CommandProblem.SENTENCE_PARAMETER_UNKNOWN -> Res.string.error_command_sentence_parameter_unknown
    CommandProblem.SENTENCE_PARAMETER_UNKNOWN_NO_PARAMETERS -> Res.string.error_command_sentence_parameter_unknown_no_parameters
    CommandProblem.SENTENCE_PARAMETER_REPEATED -> Res.string.error_command_sentence_parameter_repeated
    CommandProblem.CATEGORY_INVALID -> Res.string.error_command_category_invalid
    else -> error("$this isn't about custom Blocks.")
}
