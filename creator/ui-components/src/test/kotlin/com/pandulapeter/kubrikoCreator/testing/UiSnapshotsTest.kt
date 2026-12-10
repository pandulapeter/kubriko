/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.testing

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.rememberMenuAnchor
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class)
class UiSnapshotsTest {

    @Test
    fun anOpenMenuIsInTheOneImageASnapshotSaves() = uiTest(width = 240, height = 160) {
        showing {
            val menu = rememberRightClickMenuState()
            val anchor = rememberMenuAnchor(menu)
            TextButton(modifier = anchor.modifier, onClick = anchor::open) { Text("Open") }
            RightClickMenu(state = menu, actions = listOf(ContextAction(label = "Entry") {}))
        }
        val directory = File("build/ui-snapshots")
        directory.listFiles { file -> file.name.startsWith("snapshot-of-a-menu") }?.forEach(File::delete)
        saveSnapshot("snapshot-of-a-menu-closed")
        onNodeWithText("Open").performClick()
        waitForIdle()
        onNodeWithText("Entry").assertExists()
        saveSnapshot("snapshot-of-a-menu-open")
        assertEquals(
            listOf("snapshot-of-a-menu-closed.png", "snapshot-of-a-menu-open.png"),
            directory.list { _, name -> name.startsWith("snapshot-of-a-menu") }.orEmpty().sorted(),
        )
        assertFalse(File(directory, "snapshot-of-a-menu-closed.png").readBytes().contentEquals(File(directory, "snapshot-of-a-menu-open.png").readBytes()), "The menu isn't in the image.")
    }
}
