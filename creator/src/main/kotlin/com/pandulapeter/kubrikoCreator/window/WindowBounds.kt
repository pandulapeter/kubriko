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
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import com.pandulapeter.kubrikoCreator.settings.SavedWindow
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Toolkit
import kotlin.math.roundToInt

internal const val MINIMUM_WINDOW_WIDTH = 960
internal const val MINIMUM_WINDOW_HEIGHT = 600

/**
 * Where the window opens: where it was [saved], if enough of it to grab is still on one of [screens], shrunk to that
 * screen and with its title bar in reach, otherwise in the middle of the first screen, at a size that leaves room around
 * it.
 *
 * @param screens The part of each screen windows can use, the primary one first.
 */
internal fun initialWindow(saved: SavedWindow?, screens: List<Rectangle>): SavedWindow {
    val primary = screens.firstOrNull() ?: Rectangle(DEFAULT_WIDTH, DEFAULT_HEIGHT)
    if (saved == null) return defaultWindow(primary)
    val screen = screens
        .map { it to it.intersection(saved.bounds) }
        .filter { (_, visible) -> visible.width >= MINIMUM_VISIBLE_WIDTH && visible.height >= MINIMUM_VISIBLE_HEIGHT }
        .maxByOrNull { (_, visible) -> visible.width.toLong() * visible.height }
        ?.first
        ?: return defaultWindow(primary)
    val isTopOnAScreen = screens.any { it.intersection(Rectangle(saved.x, saved.y, saved.width, 1)).run { width >= MINIMUM_VISIBLE_WIDTH && height > 0 } }
    return saved.copy(
        x = if (saved.width > screen.width) screen.x else saved.x,
        y = if (saved.height > screen.height || !isTopOnAScreen) screen.y else saved.y,
        width = saved.width.coerceAtMost(screen.width).coerceAtLeast(MINIMUM_WINDOW_WIDTH),
        height = saved.height.coerceAtMost(screen.height).coerceAtLeast(MINIMUM_WINDOW_HEIGHT),
    )
}

/**
 * What is saved of a window that is now placed as given, after [previous]: the bounds only of one that floats, since a
 * maximized or full screen window's are the screen's, and nothing of a full screen one, which never opens again so.
 */
internal fun savedWindowOf(previous: SavedWindow, placement: WindowPlacement, position: WindowPosition, size: DpSize): SavedWindow = when (placement) {
    WindowPlacement.Fullscreen -> previous
    WindowPlacement.Maximized -> previous.copy(isMaximized = true)
    WindowPlacement.Floating -> if (position.isSpecified && size != DpSize.Unspecified) {
        SavedWindow(
            x = position.x.value.roundToInt(),
            y = position.y.value.roundToInt(),
            width = size.width.value.roundToInt(),
            height = size.height.value.roundToInt(),
            isMaximized = false,
        )
    } else {
        previous.copy(isMaximized = false)
    }
}

/**
 * The part of each screen that the menu bar, the Dock, and the taskbar leave to windows, the primary screen's first.
 */
internal fun usableScreens(): List<Rectangle> {
    val environment = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val primary = environment.defaultScreenDevice
    return environment.screenDevices.sortedByDescending { it == primary }.map { device ->
        val configuration = device.defaultConfiguration
        val insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration)
        configuration.bounds.run { Rectangle(x + insets.left, y + insets.top, width - insets.left - insets.right, height - insets.top - insets.bottom) }
    }
}

private val SavedWindow.bounds get() = Rectangle(x, y, width, height)

private fun defaultWindow(screen: Rectangle): SavedWindow {
    val width = DEFAULT_WIDTH.coerceAtMost(screen.width * DEFAULT_PERCENTAGE / 100).coerceAtLeast(MINIMUM_WINDOW_WIDTH)
    val height = DEFAULT_HEIGHT.coerceAtMost(screen.height * DEFAULT_PERCENTAGE / 100).coerceAtLeast(MINIMUM_WINDOW_HEIGHT)
    return SavedWindow(
        x = screen.x + ((screen.width - width) / 2).coerceAtLeast(0),
        y = screen.y + ((screen.height - height) / 2).coerceAtLeast(0),
        width = width,
        height = height,
        isMaximized = false,
    )
}

private const val DEFAULT_WIDTH = 1280
private const val DEFAULT_HEIGHT = 820

/**
 * The most of a screen's width and height the window takes when it opens for the first time.
 */
private const val DEFAULT_PERCENTAGE = 90
private const val MINIMUM_VISIBLE_WIDTH = 120
private const val MINIMUM_VISIBLE_HEIGHT = 80
