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

import com.pandulapeter.kubrikoCreator.template.CreationStep
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.creation_step_checking_kubriko
import kubriko.creator.generated.resources.creation_step_downloading_gradle
import kubriko.creator.generated.resources.creation_step_generating_code
import kubriko.creator.generated.resources.creation_step_starting_version_control
import kubriko.creator.generated.resources.creation_step_writing_files
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [CreationStep].
 */
internal fun CreationStep.toResource(): StringResource = when (this) {
    CreationStep.CHECKING_KUBRIKO -> Res.string.creation_step_checking_kubriko
    CreationStep.WRITING_FILES -> Res.string.creation_step_writing_files
    CreationStep.GENERATING_CODE -> Res.string.creation_step_generating_code
    CreationStep.DOWNLOADING_GRADLE -> Res.string.creation_step_downloading_gradle
    CreationStep.STARTING_VERSION_CONTROL -> Res.string.creation_step_starting_version_control
}
