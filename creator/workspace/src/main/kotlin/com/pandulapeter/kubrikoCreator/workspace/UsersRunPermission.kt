/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.commands.UnapprovedChanges
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry

/**
 * The [RunPermission] of a run the user started, which allowed the project's code as it was then: refused if an agent
 * changed something while it was built, as the console says, since the user can only start it again to allow that too.
 *
 * @param unapprovedChanges What an agent changed since the user last allowed code to run.
 * @param changedStatus What the console says if something changed, and [uncomparedStatus] if that can't be told.
 */
internal class UsersRunPermission(
    private val unapprovedChanges: suspend () -> UnapprovedChanges,
    private val console: ConsoleLog,
    private val changedStatus: WorkspaceStatus,
    private val uncomparedStatus: WorkspaceStatus,
) : RunPermission {
    private var changes = UnapprovedChanges.NONE

    override suspend fun isGiven(): Boolean {
        changes = unapprovedChanges()
        return changes == UnapprovedChanges.NONE
    }

    override suspend fun ask(): Boolean {
        console.append(ConsoleEntry.Status(if (changes == UnapprovedChanges.UNKNOWN) uncomparedStatus else changedStatus))
        return false
    }
}
