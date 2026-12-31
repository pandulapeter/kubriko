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
 * What applying a change came to, and what it turned out to be about, if it was made.
 *
 * @param complete Finishes a change that isn't made yet, once the change lock is released, and returns what it came to.
 */
internal class AppliedChange(
    val outcome: CommandOutcome,
    val target: CommandTarget? = null,
    val complete: (suspend () -> AppliedChange)? = null,
)
