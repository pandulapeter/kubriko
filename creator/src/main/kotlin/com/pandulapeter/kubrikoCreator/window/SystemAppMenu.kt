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

import com.pandulapeter.kubrikoCreator.SystemQuitAnswer
import java.awt.Desktop
import java.awt.EventQueue

/**
 * Hands the system's own Quit (on macOS the app menu's, the Dock's, and logging out) to [quit] on the UI thread, in
 * place of the JDK's, which ends the process at once, with the answer the system waits for. Does nothing where the system has no such request.
 */
internal fun handleSystemQuit(quit: (SystemQuitAnswer) -> Unit) {
    if (!Desktop.isDesktopSupported()) return
    val desktop = Desktop.getDesktop()
    if (!desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) return
    desktop.setQuitHandler { _, response ->
        val answer = object : SystemQuitAnswer {
            override fun proceed() = response.performQuit()

            override fun cancel() = response.cancelQuit()
        }
        onEventThread { quit(answer) }
    }
}

/**
 * Hands the Settings entry of the system's own app menu (macOS) to [openSettings] on the UI thread. Does nothing where the
 * system has no such entry.
 */
internal fun handleSystemSettings(openSettings: () -> Unit) {
    if (!Desktop.isDesktopSupported()) return
    val desktop = Desktop.getDesktop()
    if (!desktop.isSupported(Desktop.Action.APP_PREFERENCES)) return
    desktop.setPreferencesHandler { onEventThread(openSettings) }
}

private fun onEventThread(action: () -> Unit) = if (EventQueue.isDispatchThread()) action() else EventQueue.invokeLater(action)
