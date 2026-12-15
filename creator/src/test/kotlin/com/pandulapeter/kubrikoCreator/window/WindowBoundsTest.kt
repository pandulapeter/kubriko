/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.window

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import com.pandulapeter.kubrikoCreator.settings.SavedWindow
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowBoundsTest {
    private val laptop = Rectangle(0, 25, 1440, 800)
    private val monitor = Rectangle(1440, 0, 1920, 1080)

    private fun window(x: Int, y: Int, width: Int = 1000, height: Int = 700, isMaximized: Boolean = false) = SavedWindow(x, y, width, height, isMaximized)

    @Test
    fun theDefaultFitsA1366By768Screen() = assertEquals(window(68, 59, 1229, 612), initialWindow(saved = null, screens = listOf(Rectangle(0, 25, 1366, 680))))

    @Test
    fun theDefaultIsInTheMiddleOfAScreenWithRoomForIt() = assertEquals(window(1760, 130, 1280, 820), initialWindow(saved = null, screens = listOf(monitor, laptop)))

    @Test
    fun theDefaultIsNeverSmallerThanTheWindowsMinimum() = assertEquals(window(0, 20, 960, 600), initialWindow(saved = null, screens = listOf(Rectangle(0, 20, 800, 560))))

    @Test
    fun aSavedWindowOnAScreenIsKept() = listOf(
        window(100, 60),
        window(1600, 200, isMaximized = true),
        window(-800, 300),
        window(1000, 100),
    ).forEach { assertEquals(it, initialWindow(it, listOf(laptop, monitor))) }

    @Test
    fun aSavedWindowOnAScreenThatIsGoneFallsBackToTheDefault() {
        val default = initialWindow(saved = null, screens = listOf(laptop))
        assertEquals(default, initialWindow(window(1600, 200, isMaximized = true), listOf(laptop)))
        assertEquals(default, initialWindow(window(1400, 200), listOf(laptop)), "Only 40 of it is left to grab.")
    }

    @Test
    fun aSavedWindowLargerThanItsScreenIsShrunk() =
        assertEquals(window(0, 25, 1440, 800), initialWindow(window(200, 100, 2500, 1300), listOf(laptop)))

    @Test
    fun aSavedWindowWhoseTitleBarIsAboveEveryScreenIsMovedDown() =
        assertEquals(window(100, 25), initialWindow(window(100, -300), listOf(laptop)))

    @Test
    fun aFloatingWindowSavesItsBounds() = assertEquals(
        window(10, 21, 1100, 650),
        savedWindowOf(window(0, 0, isMaximized = true), WindowPlacement.Floating, WindowPosition(10.2.dp, 20.6.dp), DpSize(1100.dp, 650.dp)),
    )

    @Test
    fun maximizingKeepsTheFloatingBounds() = assertEquals(
        window(10, 20, isMaximized = true),
        savedWindowOf(window(10, 20), WindowPlacement.Maximized, WindowPosition(0.dp, 25.dp), DpSize(1440.dp, 800.dp)),
    )

    @Test
    fun fullScreenSavesNothing() = assertEquals(
        window(10, 20),
        savedWindowOf(window(10, 20), WindowPlacement.Fullscreen, WindowPosition(0.dp, 0.dp), DpSize(1440.dp, 900.dp)),
    )

    @Test
    fun aPositionTheSystemHasYetToChooseIsNotSaved() = assertEquals(
        window(10, 20),
        savedWindowOf(window(10, 20), WindowPlacement.Floating, WindowPosition.PlatformDefault, DpSize(800.dp, 600.dp)),
    )
}
