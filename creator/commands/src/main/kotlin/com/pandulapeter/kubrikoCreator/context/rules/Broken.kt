/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context.rules

import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * A place in a project's files that breaks a rule.
 *
 * @param path The file, from the project's root.
 * @param place Where in the file it is, as its JSON has it, empty for the file as a whole.
 * @param rejection What a command making it says.
 */
internal data class Broken(
    val path: String,
    val place: String,
    val rejection: Rejection,
)
