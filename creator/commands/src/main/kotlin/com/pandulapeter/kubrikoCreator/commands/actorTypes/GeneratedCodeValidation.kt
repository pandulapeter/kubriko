/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Rejects a command that asks for a generated file to be written again while a definition file that can't be read stops
 * all code generation, since it would change nothing.
 */
internal fun CommandContext.validateGeneratesCode(): Rejection? = requireBlockTypes.unreadableFiles.value
    .takeIf { it.isNotEmpty() }
    ?.let { files -> Rejection(CommandProblem.GENERATED_CODE_PAUSED, files.joinToString { it.path }) }
