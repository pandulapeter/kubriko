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
import kubriko.creator.generated.resources.error_command_actor_not_here
import kubriko.creator.generated.resources.error_command_argument_of_other_kind
import kubriko.creator.generated.resources.error_command_argument_repeated
import kubriko.creator.generated.resources.error_command_block_in_kotlin_body
import kubriko.creator.generated.resources.error_command_block_not_a_call
import kubriko.creator.generated.resources.error_command_blocks_back_decide_state
import kubriko.creator.generated.resources.error_command_blocks_back_from_another_type
import kubriko.creator.generated.resources.error_command_blocks_back_from_replaced
import kubriko.creator.generated.resources.error_command_blocks_back_not_the_same
import kubriko.creator.generated.resources.error_command_blocks_back_parameter
import kubriko.creator.generated.resources.error_command_blocks_change_kept_value
import kubriko.creator.generated.resources.error_command_blocks_change_own_value
import kubriko.creator.generated.resources.error_command_blocks_checked_now_and_then
import kubriko.creator.generated.resources.error_command_blocks_decide_state
import kubriko.creator.generated.resources.error_command_blocks_name_event_value
import kubriko.creator.generated.resources.error_command_blocks_name_missing_in_owner
import kubriko.creator.generated.resources.error_command_blocks_part_of_section
import kubriko.creator.generated.resources.error_command_blocks_return
import kubriko.creator.generated.resources.error_command_blocks_run_parent_event
import kubriko.creator.generated.resources.error_command_blocks_use_own_value
import kubriko.creator.generated.resources.error_command_category_invalid
import kubriko.creator.generated.resources.error_command_choice_unknown
import kubriko.creator.generated.resources.error_command_custom_block_out_of_reach
import kubriko.creator.generated.resources.error_command_custom_block_recursion
import kubriko.creator.generated.resources.error_command_custom_block_recursion_in_family
import kubriko.creator.generated.resources.error_command_custom_block_signature_in_family
import kubriko.creator.generated.resources.error_command_custom_block_without_other
import kubriko.creator.generated.resources.error_command_kotlin_body_file_taken
import kubriko.creator.generated.resources.error_command_kotlin_body_has_blocks
import kubriko.creator.generated.resources.error_command_kotlin_body_in_family
import kubriko.creator.generated.resources.error_command_kotlin_body_not_copied
import kubriko.creator.generated.resources.error_command_kotlin_body_not_made
import kubriko.creator.generated.resources.error_command_kotlin_body_not_written
import kubriko.creator.generated.resources.error_command_kotlin_body_with_other
import kubriko.creator.generated.resources.error_command_local_is_property
import kubriko.creator.generated.resources.error_command_local_kind_not_allowed
import kubriko.creator.generated.resources.error_command_local_nothing_to_set
import kubriko.creator.generated.resources.error_command_local_still_checked
import kubriko.creator.generated.resources.error_command_local_taken
import kubriko.creator.generated.resources.error_command_named_without_group
import kubriko.creator.generated.resources.error_command_named_without_type
import kubriko.creator.generated.resources.error_command_new_actor_value_of_other_kind
import kubriko.creator.generated.resources.error_command_new_actor_value_repeated
import kubriko.creator.generated.resources.error_command_new_actor_values_without_type
import kubriko.creator.generated.resources.error_command_other_actor_called_in_kotlin
import kubriko.creator.generated.resources.error_command_parameter_is_property
import kubriko.creator.generated.resources.error_command_parameter_kind_not_allowed
import kubriko.creator.generated.resources.error_command_parameter_of_different_values
import kubriko.creator.generated.resources.error_command_parameter_still_checked
import kubriko.creator.generated.resources.error_command_parameter_taken
import kubriko.creator.generated.resources.error_command_project_block_kotlin_body
import kubriko.creator.generated.resources.error_command_project_block_not_moved
import kubriko.creator.generated.resources.error_command_project_block_routine
import kubriko.creator.generated.resources.error_command_project_block_timer
import kubriko.creator.generated.resources.error_command_project_takes_custom_blocks
import kubriko.creator.generated.resources.error_command_property_called
import kubriko.creator.generated.resources.error_command_property_is_local
import kubriko.creator.generated.resources.error_command_property_is_parameter
import kubriko.creator.generated.resources.error_command_property_kind_not_allowed
import kubriko.creator.generated.resources.error_command_result_blocks_left
import kubriko.creator.generated.resources.error_command_result_called_in_kotlin
import kubriko.creator.generated.resources.error_command_result_not_given
import kubriko.creator.generated.resources.error_command_result_of_custom_block_taking_time
import kubriko.creator.generated.resources.error_command_result_returned_in_kotlin
import kubriko.creator.generated.resources.error_command_result_still_read
import kubriko.creator.generated.resources.error_command_sentence_invalid
import kubriko.creator.generated.resources.error_command_sentence_parameter_repeated
import kubriko.creator.generated.resources.error_command_sentence_parameter_unknown
import kubriko.creator.generated.resources.error_command_sentence_parameter_unknown_no_parameters
import org.jetbrains.compose.resources.StringResource

/**
 * Why a custom Block, or what it is made of, can't be changed as asked, which [toResource] hands here.
 */
internal fun CommandProblem.customBlockResource(): StringResource = when (this) {
    CommandProblem.BLOCKS_PART_OF_SECTION -> Res.string.error_command_blocks_part_of_section
    CommandProblem.BLOCKS_CHANGE_OWN_VALUE -> Res.string.error_command_blocks_change_own_value
    CommandProblem.BLOCKS_CHANGE_KEPT_VALUE -> Res.string.error_command_blocks_change_kept_value
    CommandProblem.BLOCKS_USE_OWN_VALUE -> Res.string.error_command_blocks_use_own_value
    CommandProblem.BLOCKS_RETURN -> Res.string.error_command_blocks_return
    CommandProblem.BLOCKS_RUN_PARENT_EVENT -> Res.string.error_command_blocks_run_parent_event
    CommandProblem.PARAMETER_OF_DIFFERENT_VALUES -> Res.string.error_command_parameter_of_different_values
    CommandProblem.CUSTOM_BLOCK_OUT_OF_REACH -> Res.string.error_command_custom_block_out_of_reach
    CommandProblem.BLOCK_NOT_A_CALL -> Res.string.error_command_block_not_a_call
    CommandProblem.BLOCKS_BACK_FROM_ANOTHER_TYPE -> Res.string.error_command_blocks_back_from_another_type
    CommandProblem.BLOCKS_BACK_FROM_REPLACED -> Res.string.error_command_blocks_back_from_replaced
    CommandProblem.BLOCKS_BACK_NOT_THE_SAME -> Res.string.error_command_blocks_back_not_the_same
    CommandProblem.BLOCKS_BACK_PARAMETER -> Res.string.error_command_blocks_back_parameter
    CommandProblem.BLOCKS_DECIDE_STATE -> Res.string.error_command_blocks_decide_state
    CommandProblem.BLOCKS_NAME_EVENT_VALUE -> Res.string.error_command_blocks_name_event_value
    CommandProblem.BLOCKS_NAME_MISSING_IN_OWNER -> Res.string.error_command_blocks_name_missing_in_owner
    CommandProblem.BLOCKS_CHECKED_NOW_AND_THEN -> Res.string.error_command_blocks_checked_now_and_then
    CommandProblem.BLOCKS_BACK_DECIDE_STATE -> Res.string.error_command_blocks_back_decide_state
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
    CommandProblem.KOTLIN_BODY_NOT_COPIED -> Res.string.error_command_kotlin_body_not_copied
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
    CommandProblem.CUSTOM_BLOCK_WITHOUT_OTHER -> Res.string.error_command_custom_block_without_other
    CommandProblem.KOTLIN_BODY_WITH_OTHER -> Res.string.error_command_kotlin_body_with_other
    CommandProblem.OTHER_ACTOR_CALLED_IN_KOTLIN -> Res.string.error_command_other_actor_called_in_kotlin
    CommandProblem.ACTOR_NOT_HERE -> Res.string.error_command_actor_not_here
    CommandProblem.NAMED_WITHOUT_TYPE -> Res.string.error_command_named_without_type
    CommandProblem.NAMED_WITHOUT_GROUP -> Res.string.error_command_named_without_group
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
