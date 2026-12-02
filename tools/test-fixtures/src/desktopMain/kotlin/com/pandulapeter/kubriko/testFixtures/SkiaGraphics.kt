/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.testFixtures

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation

/**
 * Registers Compose's Skia graphics, which creating an `ImageBitmap`, a `Canvas`, or a `Paint` needs. An app's window, a
 * viewport composed offscreen, or an `ImageComposeScene` registers it too, so a test making bitmaps without one calls this
 * first rather than depending on which test ran before it. Registering again does nothing.
 */
@OptIn(InternalComposeUiApi::class)
fun registerSkiaGraphics() = registerSkikoComposeImplementation()
