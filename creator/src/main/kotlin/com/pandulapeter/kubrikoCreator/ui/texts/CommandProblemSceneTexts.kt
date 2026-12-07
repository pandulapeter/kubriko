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
import kubriko.creator.generated.resources.error_command_scene_actor_not_block_built
import kubriko.creator.generated.resources.error_command_scene_actor_not_created
import kubriko.creator.generated.resources.error_command_scene_actor_without_position
import kubriko.creator.generated.resources.error_command_scene_content_invalid
import kubriko.creator.generated.resources.error_command_scene_invalid
import kubriko.creator.generated.resources.error_command_scene_is_first
import kubriko.creator.generated.resources.error_command_scene_marker_only_position_and_name
import kubriko.creator.generated.resources.error_command_scene_marker_without_generated_code
import kubriko.creator.generated.resources.error_command_scene_value_named_twice
import kubriko.creator.generated.resources.error_command_scene_values_nothing_to_change
import kubriko.creator.generated.resources.error_scene_folder_reserved
import kubriko.creator.generated.resources.error_scene_name_taken
import kubriko.creator.generated.resources.error_scene_not_moved
import kubriko.creator.generated.resources.warning_scene_named_in_code
import org.jetbrains.compose.resources.StringResource

/**
 * Why a Scene or one of its Actors can't be changed, which [toResource] hands here.
 */
internal fun CommandProblem.sceneResource(): StringResource = when (this) {
    CommandProblem.SCENE_ACTOR_NOT_BLOCK_BUILT -> Res.string.error_command_scene_actor_not_block_built
    CommandProblem.SCENE_MARKER_ONLY_POSITION_AND_NAME -> Res.string.error_command_scene_marker_only_position_and_name
    CommandProblem.SCENE_MARKER_WITHOUT_GENERATED_CODE -> Res.string.error_command_scene_marker_without_generated_code
    CommandProblem.SCENE_ACTOR_WITHOUT_POSITION -> Res.string.error_command_scene_actor_without_position
    CommandProblem.SCENE_ACTOR_NOT_CREATED -> Res.string.error_command_scene_actor_not_created
    CommandProblem.SCENE_CONTENT_INVALID -> Res.string.error_command_scene_content_invalid
    CommandProblem.SCENE_INVALID -> Res.string.error_command_scene_invalid
    CommandProblem.SCENE_IS_FIRST -> Res.string.error_command_scene_is_first
    CommandProblem.SCENE_VALUE_NAMED_TWICE -> Res.string.error_command_scene_value_named_twice
    CommandProblem.SCENE_VALUES_NOTHING_TO_CHANGE -> Res.string.error_command_scene_values_nothing_to_change
    CommandProblem.SCENE_FOLDER_RESERVED -> Res.string.error_scene_folder_reserved
    CommandProblem.SCENE_NAME_TAKEN -> Res.string.error_scene_name_taken
    CommandProblem.SCENE_NOT_MOVED -> Res.string.error_scene_not_moved
    CommandProblem.SCENE_NAMED_IN_CODE -> Res.string.warning_scene_named_in_code
    else -> error("$this isn't about a Scene.")
}
