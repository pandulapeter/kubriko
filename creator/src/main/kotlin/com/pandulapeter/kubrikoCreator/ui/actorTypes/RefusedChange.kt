/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.commands.Rejection
import org.jetbrains.compose.resources.StringResource

/**
 * Why something asked of a list wasn't done; classes rather than data classes, so that the same thing asked for again is
 * another one, shown for as long.
 */
internal sealed interface RefusedChange {

    /**
     * The change ([isPaste] for a paste) was refused for the [rejection].
     */
    class Rejected(val rejection: Rejection, val isPaste: Boolean) : RefusedChange

    /**
     * There was nothing to paste ([Copied.Missing]), or nothing could be copied, for the [reason] given.
     */
    class ClipboardProblem(val reason: StringResource) : RefusedChange
}
