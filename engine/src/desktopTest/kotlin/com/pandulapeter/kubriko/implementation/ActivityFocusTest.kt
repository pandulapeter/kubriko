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

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ActivityFocusTest {

    @Test
    fun theFocusedAppIsActive() {
        assertTrue(isActivityActive(isResumed = true, isInMultiWindowMode = false, hasWindowFocus = true))
    }

    @Test
    fun theNotificationShadeMakesItInactive() {
        assertFalse(isActivityActive(isResumed = true, isInMultiWindowMode = false, hasWindowFocus = false))
    }

    @Test
    fun anotherAppNextToItLeavesItActive() {
        assertTrue(isActivityActive(isResumed = true, isInMultiWindowMode = true, hasWindowFocus = false))
    }

    @Test
    fun aPausedAppIsInactiveWhateverHasTheFocus() {
        assertFalse(isActivityActive(isResumed = false, isInMultiWindowMode = false, hasWindowFocus = true))
        assertFalse(isActivityActive(isResumed = false, isInMultiWindowMode = true, hasWindowFocus = true))
    }
}
