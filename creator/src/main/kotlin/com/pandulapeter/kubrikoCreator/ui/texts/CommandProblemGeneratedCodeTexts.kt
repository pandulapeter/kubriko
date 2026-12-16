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
import kubriko.creator.generated.resources.error_command_convert_changed_since_shown
import kubriko.creator.generated.resources.error_command_convert_class_exists
import kubriko.creator.generated.resources.error_command_convert_failed
import kubriko.creator.generated.resources.error_command_convert_in_a_family
import kubriko.creator.generated.resources.error_command_convert_kotlin_body
import kubriko.creator.generated.resources.error_command_convert_manager_type
import kubriko.creator.generated.resources.error_command_convert_named_elsewhere
import kubriko.creator.generated.resources.error_command_convert_not_generated
import kubriko.creator.generated.resources.error_command_convert_serialization_by_hand
import kubriko.creator.generated.resources.error_command_generated_code_paused
import kubriko.creator.generated.resources.error_command_not_a_generated_file
import kubriko.creator.generated.resources.error_command_not_changed_by_hand
import org.jetbrains.compose.resources.StringResource

/**
 * Why converting an Actor type to code, or discarding the changes made by hand to generated code, was refused or went
 * wrong, which [toResource] hands here.
 */
internal fun CommandProblem.generatedCodeResource(): StringResource = when (this) {
    CommandProblem.NOT_CHANGED_BY_HAND -> Res.string.error_command_not_changed_by_hand
    CommandProblem.NOT_A_GENERATED_FILE -> Res.string.error_command_not_a_generated_file
    CommandProblem.GENERATED_CODE_PAUSED -> Res.string.error_command_generated_code_paused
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
