/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.scenes

import com.pandulapeter.kubrikoCreator.actors.NameProblem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SceneNamingTest {

    @Test
    fun theNamesWindowsKeepsForDevicesAreRefusedInEveryPart() {
        listOf("con", "levels/Aux", "NUL/level-1", "levels/lpt3/boss").forEach { assertEquals(NameProblem.NAME_RESERVED_ON_WINDOWS, SceneNaming.validate(it), it) }
        listOf("console", "levels/com10", "levels/level-1").forEach { assertNull(SceneNaming.validate(it), it) }
    }
}
