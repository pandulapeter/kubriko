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

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import java.io.File

/**
 * How what Kubriko Creator has no view of is opened in the system's apps, without blocking, telling the user when the
 * system can't ([ProvideSystemOpening]).
 */
public interface SystemOpening {

    /**
     * Opens [address] in the system's browser.
     */
    public fun openAddress(address: String)

    /**
     * Opens [file] in the app the system opens its kind of file with.
     */
    public fun openFile(file: File)

    /**
     * Tells the user that [target], an address or a path, can't be opened, offering to copy it.
     */
    public fun tellUnopened(target: String)
}

/**
 * The window's [SystemOpening]. Nothing is opened without one given, so that a test never opens an app.
 */
public val LocalSystemOpening: ProvidableCompositionLocal<SystemOpening> = staticCompositionLocalOf {
    object : SystemOpening {
        override fun openAddress(address: String) = error("No SystemOpening to open \"$address\" with.")

        override fun openFile(file: File) = error("No SystemOpening to open \"$file\" with.")

        override fun tellUnopened(target: String) = error("No SystemOpening to tell that \"$target\" can't be opened with.")
    }
}
