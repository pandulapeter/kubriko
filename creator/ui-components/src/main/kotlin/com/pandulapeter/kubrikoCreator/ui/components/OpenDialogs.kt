/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The dialogs open in the window, for what is reached past them (the system's menu bar and the window's shortcuts), which
 * must do nothing until they are answered.
 */
@Stable
public class OpenDialogs {
    private val dialogs = mutableStateListOf<Any>()

    /**
     * Whether any dialog is open.
     */
    public val isAnyOpen: Boolean get() = dialogs.isNotEmpty()

    internal fun add(dialog: Any) {
        dialogs += dialog
    }

    internal fun remove(dialog: Any) {
        dialogs -= dialog
    }

    /**
     * Counts a dialog that isn't composed here (the system's own) as open while [block], which shows it, runs.
     */
    public fun <T> whileOpen(block: () -> T): T {
        val dialog = Any()
        add(dialog)
        try {
            return block()
        } finally {
            remove(dialog)
        }
    }

    /**
     * Forgets every dialog, for a window whose content is thrown away without being disposed in order.
     */
    public fun reset() {
        dialogs.clear()
    }
}

/**
 * The window's [OpenDialogs], which every dialog joins while it is shown.
 */
public val LocalOpenDialogs: ProvidableCompositionLocal<OpenDialogs> = staticCompositionLocalOf { OpenDialogs() }

/**
 * Counts the dialog this is called from as open in [LocalOpenDialogs] for as long as it is shown.
 */
@Composable
internal fun JoinOpenDialogs() {
    val openDialogs = LocalOpenDialogs.current
    val dialog = remember { Any() }
    DisposableEffect(openDialogs, dialog) {
        openDialogs.add(dialog)
        onDispose { openDialogs.remove(dialog) }
    }
}
