/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry

/**
 * What the console offers to do about what went wrong.
 *
 * @param onOpen Goes to where the problem is, for one whose file is known.
 * @param onAskToFix Hands the problem to the assistant, offered only while the AI features are on.
 * @param onAskToFixAll Hands every problem of a build to it, by the first of them and how many there are.
 */
internal class ConsoleProblemActions(
    val onOpen: (ConsoleEntry.Problem) -> Unit,
    val onAskToFix: (ConsoleEntry.Failing) -> Unit,
    val onAskToFixAll: ((first: ConsoleEntry.Failing, count: Int) -> Unit)? = null,
)
