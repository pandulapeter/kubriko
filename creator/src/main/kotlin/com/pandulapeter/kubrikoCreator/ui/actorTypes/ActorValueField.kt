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
import com.pandulapeter.kubrikoCreator.actors.ActorValue
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_on_other
import kubriko.creator.generated.resources.block_on_this
import org.jetbrains.compose.resources.stringResource

/**
 * Which of [actors], those that can be it here, [value] is; one that can't be it is shown as missing.
 */
@Composable
internal fun ActorValueField(
    value: ActorValue,
    actors: List<ActorValue>,
    onValueChange: (ActorValue) -> Unit,
) {
    val isMissing = value !in actors
    SearchableChoiceButton(
        label = if (isMissing) missingChoiceLabel(value.text()) else value.text(),
        options = actors,
        optionText = { it.text() },
        onSelected = onValueChange,
        isMissing = isMissing,
    )
}

@Composable
private fun ActorValue.text() = stringResource(
    when (this) {
        ActorValue.THIS -> Res.string.block_on_this
        ActorValue.OTHER -> Res.string.block_on_other
    },
)
