/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SceneHeaderTest {

    @Test
    fun everyButtonDoesWhatItsLabelSaysByMouseAndByKeyboardAndTheSwitchesSayWhatTheyWouldDoNext() = uiTest(width = 900, height = 200) {
        var isActorListShown by mutableStateOf(false)
        var isSnapping by mutableStateOf(true)
        var areEdgesShown by mutableStateOf(true)
        var zoom = 1f
        val events = mutableListOf<String>()
        showing {
            CompositionLocalProvider(LocalSceneEdgesSetting provides SceneEdgesSetting(areEdgesShown) { areEdgesShown = it }) {
                SceneHeader(
                    sceneName = "worlds/level",
                    onRename = { null },
                    isOutdated = false,
                    isWaitingForApproval = false,
                    isUpdating = true,
                    onZoom = { zoom *= it },
                    onZoomToFit = { events += "fit" },
                    isActorListShown = isActorListShown,
                    onActorListToggled = { isActorListShown = !isActorListShown },
                    isSnapping = isSnapping,
                    onSnappingToggled = { isSnapping = !isSnapping },
                    sceneTools = {},
                    onPlay = { events += "play" },
                    onReload = { events += "reload" },
                    onOpenSettings = { events += "settings" },
                    onDelete = { events += "delete" },
                    onClose = { events += "close" },
                )
            }
        }
        onNodeWithText("Updating…").assertExists()
        fun click(label: String) {
            onNodeWithContentDescription(label).performClick()
        }
        fun pressEnterOn(label: String) {
            onNodeWithContentDescription(label).requestFocus()
            onNodeWithContentDescription(label).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
        }
        listOf<(String) -> Unit>(::click, ::pressEnterOn).forEach { use ->
            use("Show the list of the Scene's Actors")
            assertTrue(isActorListShown)
            use("Hide the list of the Scene's Actors")
            assertFalse(isActorListShown)
            use("Stop snapping to the grid")
            assertFalse(isSnapping)
            use("Snap to the grid")
            assertTrue(isSnapping)
            use("Hide the Scene's edges and what the game shows first")
            assertFalse(areEdgesShown)
            use("Show the Scene's edges and what the game shows first")
            assertTrue(areEdgesShown)
            use("Zoom in")
            assertTrue(zoom > 1f, "$zoom")
            use("Zoom out")
            assertEquals(1f, zoom, absoluteTolerance = 0.0001f, "back where it was")
            use("Show the whole Scene")
            use("Play from this Scene")
            use("Close the Scene")
            assertEquals(listOf("fit", "play", "close"), events)
            events.clear()
        }
    }
}
