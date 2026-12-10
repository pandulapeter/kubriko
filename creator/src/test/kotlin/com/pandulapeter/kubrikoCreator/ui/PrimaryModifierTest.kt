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

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PrimaryModifierTest {

    @Test
    fun onMacOsOnlyCmdIsTheShortcutKey() {
        assertTrue(isPrimaryModifier(isMetaPressed = true, isCtrlPressed = false, isMacOs = true))
        assertFalse(isPrimaryModifier(isMetaPressed = false, isCtrlPressed = true, isMacOs = true))
    }

    @Test
    fun elsewhereOnlyCtrlIsTheShortcutKey() {
        assertTrue(isPrimaryModifier(isMetaPressed = false, isCtrlPressed = true, isMacOs = false))
        assertFalse(isPrimaryModifier(isMetaPressed = true, isCtrlPressed = false, isMacOs = false))
    }
}
