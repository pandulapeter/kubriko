/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.ui.input.key.Key

/**
 * The key shortcuts are built on where the tests run ([isPrimaryModifier]), for a test that presses one.
 */
internal val shortcutKey = if (isPrimaryModifier(isMetaPressed = true, isCtrlPressed = false)) Key.MetaLeft else Key.CtrlLeft

/**
 * The other one of Cmd and Ctrl, which no shortcut reads.
 */
internal val otherModifierKey = if (shortcutKey == Key.MetaLeft) Key.CtrlLeft else Key.MetaLeft
