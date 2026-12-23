/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.CONTAINER_ALPHA
import com.pandulapeter.kubrikoCreator.ui.components.ON_CONTAINER_TEXT_FRACTION
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * WCAG AA for every pair of colors the UI draws on each other, in both themes.
 */
class ContrastTest {
    private val failures = mutableListOf<String>()

    private val ColorScheme.panels
        get() = mapOf(
            "surface" to surface,
            "surfaceBright" to surfaceBright,
            "surfaceContainerLowest" to surfaceContainerLowest,
            "surfaceContainerLow" to surfaceContainerLow,
        )

    private val ColorScheme.surfaces
        get() = panels + mapOf(
            "surfaceVariant" to surfaceVariant,
            "surfaceContainer" to surfaceContainer,
            "surfaceContainerHigh" to surfaceContainerHigh,
            "surfaceContainerHighest" to surfaceContainerHighest,
            "secondaryContainer" to secondaryContainer,
        )

    private fun check(minimum: Float, foreground: Color, backgrounds: Map<String, Color>, name: String) = backgrounds.forEach { (backgroundName, background) ->
        val drawn = foreground.compositeOver(background)
        val (darker, lighter) = listOf(drawn.luminance(), background.luminance()).sorted()
        val ratio = (lighter + 0.05f) / (darker + 0.05f)
        if (ratio < minimum) failures += "$name on $backgroundName: $ratio"
    }

    private fun inBothThemes(check: ColorScheme.(theme: String, isDark: Boolean) -> Unit) {
        CreatorLightColors.check("light", false)
        CreatorDarkColors.check("dark", true)
        assertEquals("", failures.joinToString("\n"))
    }

    private fun Accent.washOver(surfaces: Map<String, Color>, isDark: Boolean) =
        surfaces.map { (name, surface) -> "${this.name} over $name" to shade(isDark).copy(alpha = CONTAINER_ALPHA).compositeOver(surface) }.toMap()

    @Test
    fun textIsReadableOnEverySurface() = inBothThemes { theme, _ ->
        check(4.5f, onSurface, surfaces, "$theme onSurface")
        check(4.5f, onSurfaceVariant, surfaces, "$theme onSurfaceVariant")
        check(4.5f, primary, surfaces, "$theme primary")
        check(4.5f, tertiary, surfaces, "$theme tertiary")
        check(4.5f, error, surfaces, "$theme error")
    }

    @Test
    fun textIsReadableOnFilledColors() = inBothThemes { theme, isDark ->
        listOf(
            Triple("onPrimary", onPrimary, primary),
            Triple("onSecondary", onSecondary, secondary),
            Triple("onTertiary", onTertiary, tertiary),
            Triple("onError", onError, error),
            Triple("onPrimaryContainer", onPrimaryContainer, primaryContainer),
            Triple("onSecondaryContainer", onSecondaryContainer, secondaryContainer),
            Triple("onTertiaryContainer", onTertiaryContainer, tertiaryContainer),
            Triple("onErrorContainer", onErrorContainer, errorContainer),
            Triple("inverseOnSurface", inverseOnSurface, inverseSurface),
            Triple("Play", if (isDark) Color.Black else Color.White, Accent.ACTION.shade(isDark)),
            Triple("a waiting Play", onSurface, Accent.ACTION.shade(isDark).copy(alpha = 0.4f).compositeOver(surface)),
        ).forEach { (name, foreground, background) -> check(4.5f, foreground, mapOf("its color" to background), "$theme $name") }
    }

    @Test
    fun whatIsMutedOnItsOwnGreyIsStillReadable() = inBothThemes { theme, _ ->
        val greys = (panels - "surfaceBright" + ("surfaceContainerHigh" to surfaceContainerHigh)).mapValues { onSurfaceVariant.copy(alpha = 0.12f).compositeOver(it.value) }
        check(4.5f, onSurfaceVariant, greys, "$theme onSurfaceVariant on its own wash")
    }

    @Test
    fun accentsAreReadableAsTextAndVisibleAsIconsOnTheirOwnWash() = inBothThemes { theme, isDark ->
        Accent.entries.forEach { accent ->
            val color = accent.shade(isDark)
            check(4.5f, color, panels, "$theme $accent text")
            check(3f, color, surfaces - "secondaryContainer", "$theme $accent icon")
            check(3f, color.copy(alpha = 0.85f), panels, "$theme $accent of a tab not chosen")
            check(3f, color, accent.washOver(surfaces - "secondaryContainer", isDark), "$theme $accent icon")
            check(4.5f, onSurfaceVariant, accent.washOver(panels - "surfaceBright", isDark), "$theme onSurfaceVariant")
            check(4.5f, lerp(color, onSurface, ON_CONTAINER_TEXT_FRACTION), accent.washOver(surfaces - "secondaryContainer", isDark), "$theme $accent chip")
        }
    }

    @Test
    fun fieldsCanBeFoundAndStandOutUnderThePointerAndTheKeys() = inBothThemes { theme, _ ->
        val behindFields = surfaces - "surfaceBright" - "surfaceVariant" - "surfaceContainerHighest"
        check(1.75f, fieldBorder(), behindFields, "$theme field")
        check(2f, fieldBorder(), panels - "surfaceBright", "$theme field")
        check(3f, fieldBorder(isHovered = true), surfaces - "secondaryContainer", "$theme hovered field")
        check(3f, fieldBorder(isFocused = true), surfaces, "$theme focused field")
        check(3f, fieldBorder(isFocused = true, isError = true), surfaces, "$theme field in error")
        assertEquals(error, fieldBorder(isFocused = true, isError = true))
    }

    @Test
    fun theRowTheKeysAreAtHasAVisibleRing() = inBothThemes { theme, _ ->
        val rows = mapOf("a row" to surfaceContainerLow, "a module" to surfaceContainerHigh).mapValues { onSurface.copy(alpha = 0.08f).compositeOver(it.value) }
        check(3f, outline, rows, "$theme ring")
    }
}
