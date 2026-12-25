/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import kotlinx.coroutines.flow.StateFlow

/**
 * The console of the open project, as commands read and write it.
 *
 * @param report Adds an entry to it, for what the user should know after a command.
 */
public class ProjectConsole(
    public val lines: StateFlow<ConsoleLines>,
    public val report: (ConsoleEntry) -> Unit = {},
)
