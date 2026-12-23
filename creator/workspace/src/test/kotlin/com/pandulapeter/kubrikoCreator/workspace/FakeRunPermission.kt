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
 * A permission that is given as [whetherGiven] says, and asked for with [whenAsked], which refuses it by default.
 */
internal class FakeRunPermission(
    private val whenAsked: suspend () -> Boolean = { false },
    private val whetherGiven: suspend () -> Boolean,
) : RunPermission {
    override suspend fun isGiven() = whetherGiven()

    override suspend fun ask() = whenAsked()
}
