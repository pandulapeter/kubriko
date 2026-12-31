/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

/**
 * [volume] within what every platform's player takes, from 0 to 1. Android's ignores any other, keeping the one before, and NaN,
 * which no player takes, plays silently.
 */
internal fun playableVolume(volume: Float) = if (volume.isNaN()) 0f else volume.coerceIn(0f, 1f)
