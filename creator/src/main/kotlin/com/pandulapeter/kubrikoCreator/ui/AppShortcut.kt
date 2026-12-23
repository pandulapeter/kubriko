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
 * A key pressed with the system's shortcut key ([isPrimaryModifier]) unless [isPrimary] is false, with Shift when
 * [isShift], and with Alt when [isAlt].
 *
 * @param keyName How the key is written.
 * @param macKeyName How it is written on macOS, where a few keys have a sign of their own.
 */
internal class AppShortcut(
    val key: Key,
    val keyName: String,
    val isShift: Boolean = false,
    val isPrimary: Boolean = true,
    val isAlt: Boolean = false,
    private val macKeyName: String = keyName,
) {
    /**
     * This shortcut as the system writes its own: `⇧⌘R` on macOS, and `Ctrl+Shift+R` elsewhere.
     */
    fun label(isMacOs: Boolean = isRunningOnMacOs) = if (isMacOs) {
        (if (isAlt) "⌥" else "") + (if (isShift) "⇧" else "") + (if (isPrimary) "⌘" else "") + macKeyName
    } else {
        (if (isPrimary) "Ctrl+" else "") + (if (isAlt) "Alt+" else "") + (if (isShift) "Shift+" else "") + keyName
    }
}
