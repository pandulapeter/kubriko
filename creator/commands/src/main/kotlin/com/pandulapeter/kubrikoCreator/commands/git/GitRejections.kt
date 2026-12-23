/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.git

import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.git.GitResult
import com.pandulapeter.kubrikoCreator.git.GitStatus

/**
 * Why the change wasn't made, or null if it was.
 */
internal fun GitResult.rejection(): Rejection? = when (this) {
    GitResult.Done -> null
    GitResult.NoRepository -> Rejection(CommandProblem.NO_REPOSITORY)
    GitResult.NothingToCommit -> Rejection(CommandProblem.NOTHING_TO_COMMIT)
    GitResult.Conflicts -> Rejection(CommandProblem.COMMIT_CONFLICTS)
    is GitResult.Failed -> Rejection(GitStatus.FAILED, reason)
}
