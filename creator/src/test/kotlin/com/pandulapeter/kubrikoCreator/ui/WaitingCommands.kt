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

import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.gatedChange
import com.pandulapeter.kubrikoCreator.commands.testScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/**
 * The commands of a project with nothing in it, where whatever a screen asks for waits behind an AI's change until [finish], and is
 * refused then.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class WaitingCommands {
    private val testScope = TestScope(UnconfinedTestDispatcher())
    private val gate = CompletableDeferred<Unit>()
    val executor = CommandExecutor(testScope.commandContext(), testScope.testScope()).also { it.dispatch(gatedChange(gate)) }

    fun finish() {
        gate.complete(Unit)
    }
}
