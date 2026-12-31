/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.sceneEditor.implementation.userInterface.panels.instanceBrowserColumn

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class InstanceBrowserColumnTest {

    @Test
    fun ofTwoEqualActorsOnlyTheSelectedOneIsHighlighted() = runDesktopComposeUiTest(width = 300, height = 300) {
        val instances = List(3) { DataActor(id = 1) }
        setContent {
            InstanceBrowserColumn(
                filterText = "",
                onFilterTextChanged = {},
                shouldShowVisibleOnly = false,
                allInstances = instances,
                visibleInstances = emptyList(),
                selectedInstance = instances[1],
                selectedInstanceRevision = 0,
                onShouldShowVisibleOnlyToggled = {},
                selectInstance = {},
                resolveTypeId = { TYPE_ID },
            )
        }

        assertEquals(backgroundOfRow(0), backgroundOfRow(2))
        assertNotEquals(backgroundOfRow(0), backgroundOfRow(1))
    }

    private fun ComposeUiTest.backgroundOfRow(index: Int): Color = onAllNodesWithText(TYPE_ID)[index].captureToImage().toPixelMap()[0, 0]

    private data class DataActor(val id: Int) : Editable<DataActor> {
        override val body = BoxBody()

        override fun save(): Serializable.State<DataActor> = throw UnsupportedOperationException()
    }

    private companion object {
        const val TYPE_ID = "data"
    }
}
