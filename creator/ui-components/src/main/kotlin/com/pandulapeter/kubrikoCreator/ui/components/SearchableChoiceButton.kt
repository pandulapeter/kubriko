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

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.DrawableResource

/**
 * An outlined button showing the chosen option, which opens [options] in a [ChoicePopover] under it.
 *
 * @param isMissing Whether the chosen option no longer exists ([MenuButtonFace]).
 * @param hint Shown below the options ([ChoicePopover]).
 * @param face What opens the panel when clicked, in place of the outlined button: an icon button, say, for a choice that
 *   acts rather than shows what is chosen.
 * @param optionIcon The icon shown before an option, as a menu shows one, or null for options without icons.
 */
@Composable
public fun <T> SearchableChoiceButton(
    label: String,
    options: List<T>,
    optionText: @Composable (T) -> String,
    onSelected: (T) -> Unit,
    isMissing: Boolean = false,
    hint: String? = null,
    face: (@Composable (onClick: () -> Unit) -> Unit)? = null,
    optionIcon: ((T) -> DrawableResource?)? = null,
): Unit = Box {
    val panel = rememberRightClickMenuState()
    val anchor = rememberMenuAnchor(panel)
    Box(anchor.modifier) {
        if (face != null) {
            face(anchor::open)
        } else {
            MenuButtonFace(
                label = label,
                onClick = anchor::open,
                isMissing = isMissing,
            )
        }
    }
    ChoicePopover(
        state = panel,
        options = options,
        optionText = optionText,
        onSelected = onSelected,
        chosenText = label,
        hint = hint,
        optionIcon = optionIcon,
    )
}
