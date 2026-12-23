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
 * Whether a run of the project's code that was started may go on once its turn to build came, and once the project is built,
 * since an agent may have changed the files in between. The run asks [isGiven] with every other build kept waiting, so that
 * what it asks about is what runs, and [ask] with none kept waiting, since the answer may take as long as the user likes.
 */
public interface RunPermission {
    /**
     * Whether the code may run as it is now, told without asking the user.
     */
    public suspend fun isGiven(): Boolean

    /**
     * Asks the user where there is somebody to ask, once [isGiven] said no, or says why nothing runs. Returns whether the run
     * goes on, for which the project is built and [isGiven] asked again, as the files may have changed until the answer.
     */
    public suspend fun ask(): Boolean

    /**
     * For a run nothing has to be asked about.
     */
    public object Given : RunPermission {
        override suspend fun isGiven(): Boolean = true

        override suspend fun ask(): Boolean = true
    }
}
