/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.ui.actorTypes.TypePageLayout.Place
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TypePageLayoutTest {
    private val two = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop(), BlockDefinition.RemoveSelf))
    private val none = EventDefinition(EventType.GAME_STARTED)
    private val layout = TypePageLayout(listOf(two, none, two))

    @Test
    fun everyGapIsInTheEventOfTheRowAboveIt() {
        val places = (0..layout.rows.size).map(layout::placeOf)
        assertEquals(listOf(Place(0, 0), Place(0, 0), Place(0, 1), Place(0, 2), Place(1, 0), Place(1, 0), Place(2, 0), Place(2, 1), Place(2, 2)), places)
        assertNull(TypePageLayout(emptyList()).placeOf(0))
    }

    @Test
    fun aBlockIsFoundInItsRow() {
        assertEquals(listOf(0, 3, 5), (0..2).map(layout::headingOf))
        assertEquals(TypePageLayout.Row.Block(2, 1), layout.rows[layout.rowOf(2, 1)])
        assertEquals(7, layout.rowOfOrNull(2, 1))
        assertNull(layout.rowOfOrNull(1, 0))
        assertNull(layout.rowOfOrNull(0, 2))
        assertNull(layout.rowOfOrNull(-1, 0))
    }
}
