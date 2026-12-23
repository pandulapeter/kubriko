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

/**
 * What a game played elsewhere than in the session process starts with, and tells [SessionController] about its start.
 */
internal interface SessionProgress {
    /**
     * What it starts with once it is built.
     */
    val permission: RunPermission

    /**
     * Ends the game that went on playing meanwhile, if any, and returns once it is gone: called once the new one is built and
     * may start, before anything of it takes the old one's place.
     */
    suspend fun takeOver()

    /**
     * It waits for [phase] besides its build, or, when null, for the build alone.
     */
    fun onPhase(phase: StartPhase?)

    /**
     * It runs.
     */
    fun onUp()
}
