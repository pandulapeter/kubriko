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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SceneActorListTest {
    private val brick = SceneActorEntry("Brick", "{}", "b1")
    private val goldBrick = SceneActorEntry("GoldBrick", "{}", "x7")
    private val ball = SceneActorEntry("Ball", "{}", "brk2")

    @Test
    fun anEmptyFilterShowsEveryActorInOrder() = assertEquals(listOf(brick, goldBrick, ball), matchingSceneActors(listOf(brick, goldBrick, ball), " "))

    @Test
    fun theFilterMatchesTypesAndIdsInAnyCase() {
        assertEquals(listOf(brick, goldBrick), matchingSceneActors(listOf(brick, goldBrick, ball), "brick"))
        assertEquals(listOf(ball), matchingSceneActors(listOf(brick, goldBrick, ball), "BRK"))
        assertEquals(emptyList(), matchingSceneActors(listOf(brick, goldBrick, ball), "paddle"))
    }

    @Test
    fun theFilterMatchesNames() {
        val gate = SceneActorEntry("Brick", """{"actorName":"Gate"}""", "b2")
        assertEquals(listOf(gate), matchingSceneActors(listOf(brick, gate, ball), "gate"))
    }

    @Test
    fun aPlainClickSelectsTheRowAloneAndCtrlTogglesIt() {
        assertEquals(listOf("c"), listSelectionOf(listOf("a", "b"), shownIds, "c", SelectionClick.PLAIN))
        assertEquals(listOf("a", "c"), listSelectionOf(listOf("a"), shownIds, "c", SelectionClick.TOGGLE))
        assertEquals(listOf("c"), listSelectionOf(listOf("a", "c"), shownIds, "a", SelectionClick.TOGGLE))
    }

    @Test
    fun shiftSelectsTheShownRowsFromTheLastSelectedOneWhichStaysTheOneMeasuredFrom() {
        val down = listSelectionOf(listOf("e", "b"), shownIds, "d", SelectionClick.RANGE)
        assertEquals(listOf("d", "c", "b"), down)
        assertEquals(listOf("a", "b"), listSelectionOf(down, shownIds, "a", SelectionClick.RANGE))
    }

    @Test
    fun aRangeLeavesOutWhatTheFilterHidesAndStartsAnewWhenItHidesTheLastSelectedOne() {
        assertEquals(listOf("e", "a"), listSelectionOf(listOf("a"), listOf("a", "e"), "e", SelectionClick.RANGE))
        assertEquals(listOf("e"), listSelectionOf(listOf("b"), listOf("a", "e"), "e", SelectionClick.RANGE))
        assertEquals(listOf("e"), listSelectionOf(emptyList(), listOf("a", "e"), "e", SelectionClick.RANGE))
    }

    private val shownIds = listOf("a", "b", "c", "d", "e")

    @Test
    fun clicksOnRowsWithCtrlAndShiftSelectSeveralButNeverWhatTheSceneGivesAManager() = uiTest(width = 300, height = 300) {
        var selected by mutableStateOf(listOf("b1"))
        val values = SceneActorEntry("Game", "{}", "values")
        val seen = mutableListOf<String>()
        showing {
            SceneActorList(
                entries = listOf(brick, values, goldBrick, ball),
                uncreatedIds = emptySet(),
                selectedIds = selected,
                onSelect = { seen += it },
                onSelectionChange = { selected = it },
                rowActions = { emptyList() },
                managerTypeNames = setOf("Game"),
            )
        }
        fun click(text: String, key: Key?) {
            key?.let { onRoot().performKeyInput { keyDown(it) } }
            onNodeWithText(text).performMouseInput { click() }
            key?.let { onRoot().performKeyInput { keyUp(it) } }
            waitForIdle()
        }
        click("brk2", Key.ShiftLeft)
        assertEquals(listOf("brk2", "x7", "b1"), selected)
        click("x7", Key.CtrlLeft)
        assertEquals(listOf("brk2", "b1"), selected)
        click("x7", Key.MetaLeft)
        assertEquals(listOf("brk2", "b1", "x7"), selected)
        assertEquals(emptyList(), seen)
        click("values", Key.CtrlLeft)
        click("b1", key = null)
        assertEquals(listOf("values", "b1"), seen)
    }

    @Test
    fun aRightClickOnARowOffersItsActionsForTheSelectionItIsInAndSelectsOneThatIsnt() = uiTest(width = 400, height = 300) {
        var selected by mutableStateOf(listOf("b1", "x7"))
        val removed = mutableListOf<List<String>>()
        showing {
            SceneActorList(
                entries = listOf(brick, goldBrick, ball),
                uncreatedIds = emptySet(),
                selectedIds = selected,
                onSelect = {},
                onSelectionChange = { selected = it },
                rowActions = { ids -> listOf(ContextAction("Remove ${ids.size}") { removed += ids }) },
            )
        }
        onNodeWithText("x7").performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("Remove 2").performClick()
        onNodeWithText("brk2").performMouseInput { rightClick() }
        waitForIdle()
        saveSnapshot("scene-actor-list-menu")
        onNodeWithText("Remove 1").performClick()
        assertEquals(listOf(listOf("b1", "x7"), listOf("brk2")), removed)
        assertEquals(listOf("brk2"), selected)
    }

    @Test
    fun aChangeToTheSceneLeavesTheListWhereItWasScrolledToAndANewSelectionScrolls() = uiTest(width = 300, height = 300) {
        val bricks = List(100) { SceneActorEntry("Brick", "{}", "id-$it") }
        var entries by mutableStateOf(bricks)
        var selected by mutableStateOf(listOf("id-1"))
        showing { SceneActorList(entries, uncreatedIds = emptySet(), selectedIds = selected, onSelect = {}, onSelectionChange = {}, rowActions = { emptyList() }) }
        onNode(hasScrollToIndexAction()).performScrollToIndex(60)
        entries = bricks + brick
        waitForIdle()
        onNodeWithText("id-60").assertExists()
        selected = listOf("id-20")
        waitForIdle()
        onNodeWithText("id-20").assertExists()
        selected = listOf("placed")
        waitForIdle()
        entries = bricks + SceneActorEntry("Brick", "{}", "placed")
        waitForIdle()
        onNodeWithText("placed").assertExists()
    }

    @Test
    fun aMarkerIsListedAsOneByItsName() = uiTest(width = 300, height = 300) {
        val markers = listOf(SceneActorEntry(SceneMarkerCode.NAME, """{"actorName":"exit"}""", "m1"), SceneActorEntry(SceneMarkerCode.NAME, "{}", "m2"))
        showing { SceneActorList(markers, uncreatedIds = emptySet(), selectedIds = emptyList(), onSelect = {}, onSelectionChange = {}, rowActions = { emptyList() }) }
        onNodeWithText("Marker: exit").assertExists()
        onNodeWithText("Marker").assertExists()
    }
}
