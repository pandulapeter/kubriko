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

import com.pandulapeter.kubrikoCreator.template.OptInStep
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.opt_in_step_add_managers
import kubriko.creator.generated.resources.opt_in_step_apply_compose_compiler_plugin
import kubriko.creator.generated.resources.opt_in_step_apply_compose_plugin
import kubriko.creator.generated.resources.opt_in_step_apply_serialization_plugin
import kubriko.creator.generated.resources.opt_in_step_check_serialization
import kubriko.creator.generated.resources.opt_in_step_complete_entry_point
import kubriko.creator.generated.resources.opt_in_step_complete_serialization
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [OptInStep].
 */
internal fun OptInStep.toResource(): StringResource = when (this) {
    OptInStep.ADD_MANAGERS -> Res.string.opt_in_step_add_managers
    OptInStep.APPLY_COMPOSE_COMPILER_PLUGIN -> Res.string.opt_in_step_apply_compose_compiler_plugin
    OptInStep.APPLY_COMPOSE_PLUGIN -> Res.string.opt_in_step_apply_compose_plugin
    OptInStep.APPLY_SERIALIZATION_PLUGIN -> Res.string.opt_in_step_apply_serialization_plugin
    OptInStep.CHECK_SERIALIZATION -> Res.string.opt_in_step_check_serialization
    OptInStep.COMPLETE_ENTRY_POINT -> Res.string.opt_in_step_complete_entry_point
    OptInStep.COMPLETE_SERIALIZATION -> Res.string.opt_in_step_complete_serialization
}
