/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator

/**
 * The answer the system waits for after asking the app to quit, whose logout, restart, or shutdown waits with it. Given
 * once, on the main thread.
 */
internal interface SystemQuitAnswer {

    /**
     * Ends the app's process and lets what asked for it go on. Doesn't return.
     */
    fun proceed()

    /**
     * Keeps the app running, which interrupts what asked for it.
     */
    fun cancel()
}
