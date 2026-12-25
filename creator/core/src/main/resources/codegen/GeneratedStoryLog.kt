/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.logger.Logger

/**
 * Logs what happens in the story, while Kubriko Creator plays the game.
 */
internal object GeneratedStoryLog {

    /**
     * Logs [message], and prints it, since only the desktop's session reports what Kubriko's Logger holds.
     */
    fun log(source: String, message: String) {
        Logger.log(message = message, source = source, importance = Logger.Importance.MEDIUM)
        println("$source: $message")
    }
}
