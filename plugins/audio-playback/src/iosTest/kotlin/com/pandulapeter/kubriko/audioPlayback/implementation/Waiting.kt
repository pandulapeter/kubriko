/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import platform.Foundation.NSDate
import platform.Foundation.NSRunLoop
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.Foundation.runUntilDate
import kotlin.test.assertTrue

/** Lets the main thread's work run, which the test itself blocks. */
internal fun passTime(milliseconds: Int) = NSRunLoop.currentRunLoop.runUntilDate(NSDate.dateWithTimeIntervalSinceNow(milliseconds / 1_000.0))

internal fun awaitUntil(message: String, condition: () -> Boolean) {
    repeat(500) {
        if (condition()) return
        passTime(milliseconds = 10)
    }
    assertTrue(condition(), message)
}
