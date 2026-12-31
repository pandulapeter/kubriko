/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.implementation

/**
 * Whether an Android Activity is what iOS calls active: on screen, and not behind the notification shade or anything else
 * of the system's that takes the input over.
 *
 * In multi-window mode the window's focus tells nothing: it goes to whichever app was touched last, while iOS keeps the
 * apps next to each other active.
 *
 * @param hasWindowFocus Whether any window of the app has the focus, its dialogs and popups included.
 */
internal fun isActivityActive(
    isResumed: Boolean,
    isInMultiWindowMode: Boolean,
    hasWindowFocus: Boolean,
) = isResumed && (isInMultiWindowMode || hasWindowFocus)
