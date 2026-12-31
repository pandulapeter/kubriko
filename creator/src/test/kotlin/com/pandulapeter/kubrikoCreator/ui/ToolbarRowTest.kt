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
import kotlin.test.assertEquals

class ToolbarRowTest {
    private val children = listOf(null to 100, ToolbarRoom.NAME to 90, ToolbarRoom.NAME to 400, ToolbarRoom.LABELED to 80, ToolbarRoom.REST to 0, null to 40)

    private fun widthsIn(available: Int) = toolbarWidths(children, available, shortestName = 120, iconOnly = 44)

    @Test
    fun everythingIsAsWideAsItIsWhileThereIsRoomAndTheRestIsLeftOver() = assertEquals(listOf(100, 90, 400, 80, 290, 40), widthsIn(1_000))

    @Test
    fun onlyTheLongNameIsCutShortFirst() = assertEquals(listOf(100, 90, 190, 80, 0, 40), widthsIn(500))

    @Test
    fun theLabelsGoBeforeTheNamesGetTooShort() = assertEquals(listOf(100, 90, 126, 44, 0, 40), widthsIn(400))

    @Test
    fun theNamesShareWhatIsLeftOnceEvenTheLabelsAreGone() = assertEquals(listOf(100, 58, 58, 44, 0, 40), widthsIn(300))

    @Test
    fun nothingIsEverNegative() = assertEquals(listOf(100, 0, 0, 44, 0, 40), widthsIn(150))
}
