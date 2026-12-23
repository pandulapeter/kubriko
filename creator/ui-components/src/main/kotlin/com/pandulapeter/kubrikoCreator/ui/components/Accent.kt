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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * The color that marks one kind of thing everywhere it shows (the cast, the crew, the Scenes, and each Block category),
 * so a beginner learns to recognize it at a glance. Each has a deeper shade for the light theme and a brighter one for
 * the dark theme.
 */
public enum class Accent(
    private val light: Color,
    private val dark: Color,
) {
    CAST(Color(0xFFCC312C), Color(0xFFFF8A80)),
    CREW(Color(0xFF007B6E), Color(0xFF5FD4C4)),
    SCENE(Color(0xFF946219), Color(0xFFFFC857)),
    SCREENPLAY(Color(0xFF83665C), Color(0xFFD7B19D)),
    EVENT(Color(0xFF5B5BB5), Color(0xFFA9A9F5)),
    CODE(Color(0xFF546E7A), Color(0xFF9DB2BF)),
    MOVEMENT(Color(0xFF2C68D6), Color(0xFF6FA8FF)),
    PROPERTIES(Color(0xFF8E44C9), Color(0xFFC39BFF)),
    FLOW(Color(0xFFC2185B), Color(0xFFFF7EB6)),
    TIMERS(Color(0xFF027793), Color(0xFF4DD0E1)),
    AUDIO(Color(0xFF297C37), Color(0xFF6FD67F)),
    CUSTOM_BLOCKS(Color(0xFFB2501E), Color(0xFFFFA270)),
    ACTION(Color(0xFF247C3E), Color(0xFF44BB68)),
    ;

    /**
     * The shade that fits the current theme.
     */
    public val color: Color
        @Composable
        @ReadOnlyComposable
        get() = shade(isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f)

    /**
     * A faint wash of [color], for backgrounds that carry it: a selected row, an icon's badge.
     */
    public val container: Color
        @Composable
        @ReadOnlyComposable
        get() = color.copy(alpha = CONTAINER_ALPHA)

    /**
     * [color] drawn towards the text's own, for words written on [container], which it is too close to for them.
     */
    public val onContainer: Color
        @Composable
        @ReadOnlyComposable
        get() = lerp(color, MaterialTheme.colorScheme.onSurface, ON_CONTAINER_TEXT_FRACTION)

    internal fun shade(isDark: Boolean) = if (isDark) dark else light
}

internal const val CONTAINER_ALPHA = 0.18f

internal const val ON_CONTAINER_TEXT_FRACTION = 0.6f
