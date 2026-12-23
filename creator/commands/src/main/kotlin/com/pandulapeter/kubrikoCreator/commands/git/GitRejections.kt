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

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.git.GitResult
import com.pandulapeter.kubrikoCreator.git.GitStatus

/**
 * What a command that commits came to: a commit that waits for the signing program is finished without the change lock.
 */
internal fun GitResult.applied(): Applied = when (this) {
    is GitResult.Signing -> Applied(inverse = null, completion = { finish().rejection() })
    else -> rejection()?.let { Applied.failed(it) } ?: Applied(inverse = null)
}

/**
 * Why the change wasn't made, or null if it was, or may still be ([GitResult.Signing]).
 */
internal fun GitResult.rejection(): Rejection? = when (this) {
    GitResult.Done, is GitResult.Signing -> null
    GitResult.NoRepository -> Rejection(CommandProblem.NO_REPOSITORY)
    GitResult.NothingToCommit -> Rejection(CommandProblem.NOTHING_TO_COMMIT)
    GitResult.Conflicts -> Rejection(CommandProblem.COMMIT_CONFLICTS)
    GitResult.SigningCancelled -> Rejection(CommandProblem.SIGNING_CANCELLED)
    is GitResult.Failed -> Rejection(GitStatus.FAILED, reason)
}
