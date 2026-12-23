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

import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.project.hasLineBreak

/**
 * Why [description] can't be what something is for: it is one line, and not a long one.
 */
internal fun validateDescription(description: String): Rejection? =
    if (description.length > SetDescription.MAXIMUM_LENGTH || description.hasLineBreak()) Rejection(CommandProblem.DESCRIPTION_INVALID, SetDescription.MAXIMUM_LENGTH.toString()) else null
