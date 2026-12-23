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
 * What an agent changed since the user last allowed the project's code to run ([RunApprovals.unapprovedChanges]).
 */
public enum class UnapprovedChanges {
    /**
     * Nothing, as far as anything tells: a running agent alone doesn't take back what the user allowed.
     */
    NONE,
    FOUND,

    /**
     * Nothing that shows, but something can't be read or listed that an agent may have changed.
     */
    UNKNOWN,
}
