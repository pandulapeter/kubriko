/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Whether a condition checks that something is so, worded as [yes], or that it isn't, worded as [no].
 */
@Composable
internal fun YesNoChoice(
    value: Boolean,
    yes: StringResource,
    no: StringResource,
    onSelected: (Boolean) -> Unit,
) = MenuButton(
    label = stringResource(if (value) yes else no),
    options = listOf(true, false),
    optionText = { stringResource(if (it) yes else no) },
    onSelected = onSelected,
)
