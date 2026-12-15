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

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SidebarKeyboardTest {

    /**
     * An open band holding a header that never closes, with a closed folder and an item, and a closed band after it.
     */
    private val rows = listOf(
        SidebarRow("game", parent = null, index = 1, treeKey = "t:game", isExpanded = true),
        SidebarRow("types", parent = "game", index = 2),
        SidebarRow("enemies", parent = "types", index = 4, treeKey = "t:enemies", isExpanded = false),
        SidebarRow("ball", parent = "types", index = 5),
        SidebarRow("tools", parent = null, index = 6, treeKey = "t:tools", isExpanded = false),
    )

    private fun step(current: String?, move: SidebarMove) = when (val step = rows.step(current, move)) {
        is SidebarStep.GoTo -> step.row.key
        is SidebarStep.Toggle -> "toggle ${step.treeKey}"
        null -> null
    }

    @Test
    fun upAndDownGoThroughEveryRowAndStopAtTheEnds() {
        assertEquals(listOf("types", "enemies", "ball", "tools", null), rows.map { step(it.key, SidebarMove.DOWN) })
        assertEquals(listOf(null, "game", "types", "enemies", "ball"), rows.map { step(it.key, SidebarMove.UP) })
    }

    @Test
    fun homeAndEndGoToTheFirstAndTheLastRow() {
        assertEquals("game", step("ball", SidebarMove.HOME))
        assertEquals("tools", step("ball", SidebarMove.END))
        assertNull(step("game", SidebarMove.HOME))
        assertNull(step("tools", SidebarMove.END))
    }

    @Test
    fun leftClosesAnOpenRowAndGoesFromAnyOtherToTheOneHoldingIt() {
        assertEquals(listOf("toggle t:game", "game", "types", "types", null), rows.map { step(it.key, SidebarMove.LEFT) })
    }

    @Test
    fun rightOpensAClosedRowAndGoesFromAnOpenOneToTheFirstInIt() {
        assertEquals(listOf("types", "enemies", "toggle t:enemies", null, "toggle t:tools"), rows.map { step(it.key, SidebarMove.RIGHT) })
    }

    @Test
    fun everyKeyGoesToTheFirstRowFromOneThatIsGone() {
        SidebarMove.entries.forEach { move ->
            assertEquals("game", step("gone", move))
            assertEquals("game", step(null, move))
        }
        assertNull(emptyList<SidebarRow>().step(null, SidebarMove.DOWN))
    }

    @Test
    fun theKeysGoOnFromTheRowClosedOverTheOneGoneOrElseFromTheOneInItsPlace() {
        assertEquals("enemies", rows.closestTo(ancestors = listOf("enemies", "types", "game"), position = 3)?.key)
        assertEquals("ball", rows.closestTo(ancestors = listOf("types", "game"), position = 3)?.key)
        assertEquals("tools", rows.closestTo(ancestors = listOf("types", "game"), position = 9)?.key)
        assertNull(emptyList<SidebarRow>().closestTo(ancestors = listOf("types"), position = 0))
        assertEquals(listOf("types", "game"), rows.ancestorsOf(rows[2]))
    }

    @Test
    fun theRowsOfATreeAreHeldByTheNearestOneAboveThemALevelHigher() {
        val items = listOf("a" to 0, "a/b" to 1, "a/b/c" to 2, "a/d" to 1, "e" to 0)
        val tree = sidebarTreeRows(items, parent = "header", start = 7, key = { it.first }, depthOf = { it.second }) { (name, _) -> if (name == "a") "t:a" to true else null }
        assertEquals(listOf("header", "a", "a/b", "a", "header"), tree.map { it.parent })
        assertEquals(listOf(7, 8, 9, 10, 11), tree.map { it.index })
        assertEquals(SidebarRow("a", "header", 7, "t:a", isExpanded = true), tree.first())
        assertNull(tree[1].treeKey)
    }

    @Test
    fun onlyTheKeysThatWalkAreMoves() {
        assertEquals(
            listOf(SidebarMove.UP, SidebarMove.DOWN, SidebarMove.HOME, SidebarMove.END, SidebarMove.LEFT, SidebarMove.RIGHT),
            listOf(Key.DirectionUp, Key.DirectionDown, Key.MoveHome, Key.MoveEnd, Key.DirectionLeft, Key.DirectionRight).map(SidebarMove::of),
        )
        assertNull(SidebarMove.of(Key.Tab))
    }
}
