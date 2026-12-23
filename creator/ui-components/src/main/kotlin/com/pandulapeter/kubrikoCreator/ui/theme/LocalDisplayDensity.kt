/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.theme

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * How many pixels of the display a dp is at the system's own scale, which `LocalDensity` no longer tells under
 * [ProvideInterfaceScale]: what the windows of other programs, the game's among them, are sized by.
 */
public val LocalDisplayDensity: ProvidableCompositionLocal<Float> = staticCompositionLocalOf { 1f }
