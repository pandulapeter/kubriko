/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.template.GameTarget
import com.pandulapeter.kubrikoCreator.template.GameTargets
import com.pandulapeter.kubrikoCreator.template.TargetProblem

/**
 * The game's targets, or why they can't be changed in this project.
 */
internal fun CommandContext.targetsOrRejection(target: GameTarget): Pair<GameTargets?, Rejection?> = when {
    target == GameTarget.DESKTOP -> null to Rejection(TargetProblem.DESKTOP_ALWAYS_ON)
    else -> buildFiles.targets?.let { it to null } ?: (null to Rejection(TargetProblem.CHANGED_BY_HAND, target.key))
}
