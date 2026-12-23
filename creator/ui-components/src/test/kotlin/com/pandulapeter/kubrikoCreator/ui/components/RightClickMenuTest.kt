/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RightClickMenuTest {

    @Test
    fun aMenuTallerThanTheWindowStaysInsideItScrollsAndFadesTheEdgeWithMoreBeyondIt() = uiTest(width = 480, height = 320) {
        showing {
            val menu = rememberRightClickMenuState()
            val anchor = rememberMenuAnchor(menu)
            TextButton(modifier = anchor.modifier, onClick = anchor::open) { Text("Open") }
            RightClickMenu(state = menu, actions = (1..40).map { ContextAction(label = "Entry $it") {} })
        }
        onNodeWithText("Open").performClick()
        waitForIdle()
        val first = onNodeWithText("Entry 1").fetchSemanticsNode().boundsInWindow
        assertTrue(first.top >= 0f, "The menu starts above the window, at ${first.top}.")
        onNodeWithText("Entry 40").assertIsNotDisplayed()
        saveSnapshot("right-click-menu-scrolling")
        onNodeWithText("Entry 40").performScrollTo().assertIsDisplayed()
        saveSnapshot("right-click-menu-scrolled")
    }

    @Test
    fun upAndDownGoThroughTheEntriesThatCanBeChosenFromTheFirstOneWhenAKeyOpenedIt() = uiTest(width = 480, height = 320) {
        val chosen = mutableListOf<String>()
        lateinit var menu: RightClickMenuState
        showing {
            menu = rememberRightClickMenuState()
            Text(modifier = Modifier.rightClickMenu(menu), text = "Row")
            RightClickMenu(
                state = menu,
                actions = listOf(
                    ContextAction(label = "First") { chosen += "first" },
                    ContextAction(label = "Disabled", isEnabled = false) { chosen += "disabled" },
                    ContextAction(label = "Last") { chosen += "last" },
                ),
            )
        }
        fun press(key: Key) {
            onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
            waitForIdle()
        }
        runOnIdle { menu.openByKey() }
        waitForIdle()
        onNodeWithText("First").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithText("Last").assertIsFocused()
        press(Key.DirectionUp)
        onNodeWithText("First").assertIsFocused()
        press(Key.DirectionDown)
        press(Key.Enter)
        onNodeWithText("First").assertDoesNotExist()
        assertEquals(listOf("last"), chosen)
        onNodeWithText("Row").performMouseInput { rightClick() }
        waitForIdle()
        onNode(hasText("First") and isFocused()).assertDoesNotExist()
        press(Key.DirectionDown)
        onNodeWithText("First").assertIsFocused()
    }

    @Test
    fun anEntryWithChildrenOpensTheirMenuBesideItAndChoosingThereClosesEveryMenu() = uiTest(width = 480, height = 320) {
        val events = mutableListOf<String>()
        showing {
            val menu = rememberRightClickMenuState()
            val anchor = rememberMenuAnchor(menu)
            TextButton(modifier = anchor.modifier, onClick = anchor::open) { Text("Open") }
            RightClickMenu(
                state = menu,
                actions = listOf(
                    ContextAction(label = "Plain") { events += "plain" },
                    ContextAction(
                        label = "Group",
                        children = listOf(
                            ContextAction(label = "First") { events += "first" },
                            ContextAction(label = "Second", isSeparated = true) { events += "second" },
                        ),
                    ),
                ),
            )
        }
        onNodeWithText("Open").performClick()
        waitForIdle()
        onNodeWithText("First").assertDoesNotExist()
        onNodeWithText("Group").performClick()
        waitForIdle()
        onNodeWithText("Plain").assertExists()
        saveSnapshot("right-click-menu-submenu")
        onNodeWithText("Second").performClick()
        waitForIdle()
        onNodeWithText("Plain").assertDoesNotExist()
        onNodeWithText("Second").assertDoesNotExist()
        assertEquals(listOf("second"), events)
    }

    @Test
    fun theKeysGoIntoASubmenuAndOutOfItAndChooseThere() = uiTest(width = 480, height = 320) {
        val chosen = mutableListOf<String>()
        lateinit var menu: RightClickMenuState
        showing {
            menu = rememberRightClickMenuState()
            Text(modifier = Modifier.rightClickMenu(menu), text = "Row")
            RightClickMenu(
                state = menu,
                actions = listOf(
                    ContextAction(label = "Plain") { chosen += "plain" },
                    ContextAction(
                        label = "Group",
                        children = listOf(
                            ContextAction(label = "Disabled", isEnabled = false) { chosen += "disabled" },
                            ContextAction(label = "First") { chosen += "first" },
                            ContextAction(label = "Deeper", children = listOf(ContextAction(label = "Deepest") { chosen += "deepest" })),
                        ),
                    ),
                ),
            )
        }
        fun press(keys: List<Key>) = keys.forEach { key ->
            onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
            waitForIdle()
        }
        runOnIdle { menu.openByKey() }
        waitForIdle()
        press(listOf(Key.DirectionDown, Key.DirectionRight))
        onNode(hasText("First") and isFocused()).assertExists()
        press(listOf(Key.DirectionDown))
        onNode(hasText("Deeper") and isFocused()).assertExists()
        saveSnapshot("right-click-menu-submenu-keys")
        press(listOf(Key.DirectionLeft))
        onNode(hasText("Deeper") and isFocused()).assertDoesNotExist()
        press(listOf(Key.Enter))
        onNode(hasText("First") and isFocused()).assertExists()
        press(listOf(Key.Escape))
        onNodeWithText("Plain").assertExists()
        press(listOf(Key.DirectionRight, Key.Enter))
        assertEquals(listOf("first"), chosen)
        onNodeWithText("Plain").assertDoesNotExist()
        runOnIdle { menu.openByKey() }
        waitForIdle()
        press(listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionDown, Key.DirectionRight, Key.Enter))
        assertEquals(listOf("first", "deepest"), chosen)
        onNodeWithText("Plain").assertDoesNotExist()
    }

    @Test
    fun pointingAtAnotherEntryWhileASubmenuIsOpenSwitchesToItsSubmenuOrClosesIt() = uiTest(width = 480, height = 320) {
        showing {
            val menu = rememberRightClickMenuState()
            val anchor = rememberMenuAnchor(menu)
            TextButton(modifier = anchor.modifier, onClick = anchor::open) { Text("Open") }
            RightClickMenu(
                state = menu,
                actions = listOf(
                    ContextAction(label = "First group", children = listOf(ContextAction(label = "In the first") {})),
                    ContextAction(label = "Second group", children = listOf(ContextAction(label = "In the second") {})),
                    ContextAction(label = "Plain") {},
                ),
            )
        }
        onNodeWithText("Open").performClick()
        waitForIdle()
        onNodeWithText("First group").performMouseInput { moveTo(center) }
        waitForIdle()
        onNodeWithText("In the first").assertExists()
        onNodeWithText("Second group").performMouseInput { moveTo(center) }
        waitForIdle()
        onNodeWithText("In the second").assertExists()
        onNodeWithText("In the first").assertDoesNotExist()
        onNodeWithText("Plain").performMouseInput { moveTo(center) }
        waitForIdle()
        onNodeWithText("In the second").assertDoesNotExist()
    }

    /**
     * Shows a menu whose only entry holds [devices], with the keys at the first of them, and returns what is chosen.
     */
    private fun ComposeUiTest.showDevices(devices: () -> List<String>): List<String> {
        val chosen = mutableListOf<String>()
        lateinit var menu: RightClickMenuState
        showing {
            menu = rememberRightClickMenuState()
            Text(modifier = Modifier.rightClickMenu(menu), text = "Row")
            RightClickMenu(
                state = menu,
                actions = listOf(ContextAction(label = "Devices", children = devices().map { ContextAction(label = it) { chosen += it } })),
            )
        }
        runOnIdle { menu.openByKey() }
        waitForIdle()
        pressKeys(Key.DirectionRight)
        return chosen
    }

    @Test
    fun theKeysGoOnInTheMenuWhenTheEntryTheyWereAtCanNoLongerBeChosen() = uiTest(width = 480, height = 320) {
        var isFirstEnabled by mutableStateOf(true)
        lateinit var menu: RightClickMenuState
        showing {
            menu = rememberRightClickMenuState()
            Text(modifier = Modifier.rightClickMenu(menu), text = "Row")
            RightClickMenu(state = menu, actions = listOf(ContextAction(label = "First", isEnabled = isFirstEnabled), ContextAction(label = "Last")))
        }
        runOnIdle { menu.openByKey() }
        waitForIdle()
        onNodeWithText("First").assertIsFocused()
        isFirstEnabled = false
        waitForIdle()
        pressKeys(Key.DirectionDown)
        onNodeWithText("Last").assertIsFocused()
    }

    private fun ComposeUiTest.pressKeys(key: Key, count: Int = 1) = repeat(count) {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Test
    fun theKeysStayAtTheirEntryWhileOthersComeAndGo() = uiTest(width = 480, height = 320) {
        var devices by mutableStateOf(listOf("Phone", "Tablet", "Watch"))
        val chosen = showDevices { devices }
        pressKeys(Key.DirectionDown)
        onNode(hasText("Tablet") and isFocused()).assertExists()
        devices = listOf("Emulator", "Watch", "Phone", "Tablet")
        waitForIdle()
        onNode(hasText("Tablet") and isFocused()).assertExists()
        pressKeys(Key.Enter)
        assertEquals(listOf("Tablet"), chosen)
    }

    @Test
    fun theKeysLeaveASubmenuWhoseEntryTheyWereAtGoes() = uiTest(width = 480, height = 320) {
        var devices by mutableStateOf(listOf("Phone", "Tablet"))
        val chosen = showDevices { devices }
        pressKeys(Key.DirectionDown)
        devices = listOf("Phone")
        waitForIdle()
        onNode(hasText("Phone") and isFocused()).assertDoesNotExist()
        pressKeys(Key.DirectionRight)
        onNode(hasText("Phone") and isFocused()).assertExists()
        devices = emptyList()
        waitForIdle()
        onNodeWithText("Phone").assertDoesNotExist()
        pressKeys(Key.DirectionDown)
        onNodeWithText("Devices").assertExists()
        assertEquals(emptyList(), chosen)
    }

    @Test
    fun anEntryScrolledUnderAPointerAtRestDoesNotTakeTheKeys() = uiTest(width = 480, height = 320) {
        showDevices { (10..49).map { "Device $it" } }
        onNodeWithText("Device 12").performMouseInput {
            moveTo(center)
            moveBy(Offset(2f, 0f))
        }
        waitForIdle()
        onNode(hasText("Device 12") and isFocused()).assertExists()
        pressKeys(Key.DirectionDown, count = 20)
        onNode(hasText("Device 32") and isFocused()).assertExists()
    }
}
