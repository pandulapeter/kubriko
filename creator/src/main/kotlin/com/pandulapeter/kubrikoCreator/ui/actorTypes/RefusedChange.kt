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

/**
 * Why a change asked of a list ([isPaste] for a paste) wasn't made; a class rather than a data class, so that the same one
 * asked for again is another one, shown for as long.
 */
internal class RefusedChange(val rejection: Rejection, val isPaste: Boolean)
