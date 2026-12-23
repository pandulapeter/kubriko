/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

/**
 * The [RunPermission] of an [ActionCommand] that runs the project's code, keeping why it was refused.
 *
 * @param reject Asks the user where needed, returning why the command may not go on, or null if it may.
 */
public class CommandRunPermission internal constructor(
    private val isAllowed: suspend () -> Boolean,
    private val reject: suspend () -> Rejection?,
) : RunPermission {
    /**
     * Why the command may not go on, once [ask] returned false.
     */
    internal var rejection: Rejection? = null
        private set

    override suspend fun isGiven(): Boolean = isAllowed()

    override suspend fun ask(): Boolean {
        rejection = reject()
        return rejection == null
    }

    internal companion object {
        /**
         * For a command run without anybody to ask.
         */
        fun given() = CommandRunPermission(isAllowed = { true }, reject = { null })
    }
}
