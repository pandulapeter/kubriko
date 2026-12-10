/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.window

import java.awt.Desktop
import java.awt.EventQueue

/**
 * Hands the system's own Quit (on macOS the app menu's, the Dock's, and logging out) to [quit] on the UI thread, in
 * place of the JDK's, which ends the process at once. Does nothing where the system has no such request.
 */
internal fun handleSystemQuit(quit: () -> Unit) {
    if (!Desktop.isDesktopSupported()) return
    val desktop = Desktop.getDesktop()
    if (!desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) return
    desktop.setQuitHandler { _, response ->
        response.cancelQuit()
        if (EventQueue.isDispatchThread()) quit() else EventQueue.invokeLater(quit)
    }
}
