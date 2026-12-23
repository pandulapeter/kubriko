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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Going to a Property from elsewhere (a hint, quick open) shows it, however far down the details it is, and in a tab.
 */
@OptIn(ExperimentalTestApi::class)
class RevealedPropertyTest {
    private val edited = EditedType(ActorTypeDefinition("Ball", properties = (1..20).map { PropertyDefinition.Number("speed$it") }))

    private fun assertShownOnceGoneTo(width: Int) = uiTest(width = width, height = 600) {
        var highlight by mutableStateOf<ActorTypeHighlight?>(null)
        showing { edited.Editor(highlight) }
        onNodeWithText("speed20", substring = true).assertDoesNotExist()
        highlight = ActorTypeHighlight(key = 1, eventIndex = null, blockIndex = null, property = "speed20")
        waitForIdle()
        onNodeWithText("speed20", substring = true).assertIsDisplayed()
        saveSnapshot("revealed-property-$width")
    }

    @Test
    fun itIsScrolledToBesideTheEvents() = assertShownOnceGoneTo(width = 1400)

    @Test
    fun itsTabIsOpenedWhereTheDetailsAreFolded() = assertShownOnceGoneTo(width = 600)

    @Test
    fun anInheritedOneIsFoundAmongTheRowsAboveTheTypesOwn() {
        val inherited = listOf(InheritedProperty(PropertyDefinition.Number("size"), owner = "Toy"), InheritedProperty(PropertyDefinition.Number("speed"), owner = "Toy"))
        val own = listOf(PropertyDefinition.Number("speed"), PropertyDefinition.Number("lives"))
        assertEquals(listOf(1, 2, 3, null), listOf("size", "speed", "lives", "gone").map { propertyItemIndexOf(it, own, inherited) })
    }
}
