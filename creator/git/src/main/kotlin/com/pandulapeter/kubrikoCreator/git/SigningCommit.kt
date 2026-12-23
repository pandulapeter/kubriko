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
 * A commit whose files are staged already, left to make since git is set to sign commits, and the user's signing program may
 * wait for a passphrase or a hardware key.
 */
public fun interface SigningCommit {

    /**
     * Makes the commit of what was staged, whatever changed in the project's files since. Blocks until the signing program
     * is done.
     *
     * @param isCancelled Asked while the signing program runs: once true, the commit is given up with a
     *   [kotlin.coroutines.cancellation.CancellationException].
     */
    public fun make(isCancelled: () -> Boolean)
}
