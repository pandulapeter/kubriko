/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import kotlin.math.roundToInt

/**
 * [this] Block with each fixed number, in its condition and its values too, moved to the closest one its field takes
 * ([NumberRole]): what a delete leaves a value that read something gone, so the Block is still one the user could have made.
 */
public fun BlockDefinition.withFixedNumbersWithinLimits(): BlockDefinition = withValues(
    object : ValueTransform {
        override fun number(value: NumberValue, role: NumberRole) = if (value is NumberValue.Fixed) {
            NumberValue.Fixed(role.limits.clamp(if (role.isWhole && value.value.isFinite()) value.value.roundToInt().toFloat() else value.value))
        } else {
            value
        }
    },
)
