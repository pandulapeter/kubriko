/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation.implementation

import com.pandulapeter.kubriko.types.SceneUnit
import kotlin.math.sqrt

/**
 * How near a corner of its way one that isn't round may be stopped by its own corners: a box's shorter half side.
 */
internal fun slackOf(radius: Float, reach: Float) = sqrt(reach * reach - radius * radius)

internal fun requireWalkerSize(radius: SceneUnit, reach: SceneUnit) {
    require(radius.raw > 0f && radius.raw.isFinite()) { "A walker's radius has to be more than zero, not ${radius.raw}." }
    require(reach.raw >= radius.raw && reach.raw.isFinite()) { "A walker's reach can't be less than its radius of ${radius.raw}, as ${reach.raw} is." }
}
