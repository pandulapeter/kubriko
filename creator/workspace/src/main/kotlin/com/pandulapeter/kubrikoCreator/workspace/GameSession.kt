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

import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job

/**
 * One of [SessionController]'s sessions, on [target], told apart from those before and after it by its identity.
 * Those of one game asked for once, which starts again for a change to its code, share their [play].
 */
internal class GameSession(val target: PlayTarget, val play: Any) {
    /**
     * The coroutine that runs it, which completes when it ends.
     */
    lateinit var job: Job

    /**
     * Whether its game took the place of the one before it, and keeps the next one waiting until it is gone.
     */
    var hasTurn = false

    /**
     * What [SessionController.state] tells of it once its game is up, and null until then.
     */
    var running: SessionState.Running? = null

    /**
     * Whether its game got up, known once it did or the session is over.
     */
    val isUp = CompletableDeferred<Boolean>()
}
