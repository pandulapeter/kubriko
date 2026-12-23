/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.git

/**
 * What asking [GitController] for a change of the repository did.
 */
public sealed interface GitResult {

    /**
     * It was made.
     */
    public data object Done : GitResult

    /**
     * Everything is staged for a commit that git is set to sign, which [finish] makes. Meant to be finished without holding
     * back other changes to the project, since the user's signing program may wait for them.
     */
    public class Signing internal constructor(private val sign: suspend () -> GitResult) : GitResult {

        /**
         * Waits for the user's signing program, showing so in [GitState.Ready.isSigning], and makes the commit. A cancelled
         * caller stops the signing program.
         *
         * @return What happened: [Done], [SigningCancelled], or [Failed].
         */
        public suspend fun finish(): GitResult = sign()
    }

    /**
     * The user gave up a commit while it waited for the signing program ([GitController.cancelSigning]), so nothing was
     * committed.
     */
    public data object SigningCancelled : GitResult

    /**
     * The project has no repository any more.
     */
    public data object NoRepository : GitResult

    /**
     * A commit was asked for, but nothing differed from the last one, by the repository's status at that moment rather than
     * by the last [GitState].
     */
    public data object NothingToCommit : GitResult

    /**
     * A commit was asked for, but a merge left files in conflict, so nothing was committed.
     */
    public data object Conflicts : GitResult

    /**
     * The repository couldn't be read or written.
     *
     * @param reason Why, in git's own words.
     */
    public data class Failed(val reason: String) : GitResult
}
