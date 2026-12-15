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

import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed

/**
 * Whether Creator runs on macOS, where the shortcuts are built on Cmd and the system has a menu bar of its own.
 */
internal val isRunningOnMacOs = System.getProperty("os.name").orEmpty().startsWith("Mac", ignoreCase = true)

/**
 * Whether the key the system's shortcuts are built on is held: Cmd on macOS, where Ctrl moves the cursor in a text
 * field, and Ctrl elsewhere, where the other one opens the system's menu.
 */
internal fun isPrimaryModifier(isMetaPressed: Boolean, isCtrlPressed: Boolean, isMacOs: Boolean = isRunningOnMacOs) = if (isMacOs) isMetaPressed else isCtrlPressed

/**
 * Whether this event has the system's shortcut key held ([isPrimaryModifier]).
 */
internal val KeyEvent.isPrimaryModifierPressed get() = isPrimaryModifier(isMetaPressed = isMetaPressed, isCtrlPressed = isCtrlPressed)
