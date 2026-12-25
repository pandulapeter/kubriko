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
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton

/**
 * Which of [names] a Block or a condition goes by, marked once none of them is called [name] anymore.
 *
 * @param chooseLabel What it shows while none is chosen.
 * @param hint Shown below the names.
 */
@Composable
internal fun NameChoice(
    name: String,
    names: List<String>,
    chooseLabel: String,
    hint: String? = null,
    onSelected: (String) -> Unit,
) = SearchableChoiceButton(
    label = if (isMissingChoice(name, names)) missingChoiceLabel(name) else name.ifEmpty { chooseLabel },
    options = names,
    optionText = { it },
    onSelected = onSelected,
    isMissing = isMissingChoice(name, names),
    hint = hint,
)
