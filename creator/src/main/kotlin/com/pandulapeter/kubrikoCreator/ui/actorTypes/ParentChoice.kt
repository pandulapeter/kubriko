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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinCodeOpener
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.open
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_open_code
import kubriko.creator.generated.resources.actor_type_parent
import kubriko.creator.generated.resources.actor_type_parent_none
import kubriko.creator.generated.resources.ic_code
import org.jetbrains.compose.resources.stringResource

/**
 * A choice of what a type inherits from, or none, with a button opening the hand-written class it extends ([kotlinParent]).
 */
@Composable
internal fun ParentChoice(
    parent: String?,
    choices: List<String>,
    kotlinParent: KotlinParent?,
    onParentChange: (String?) -> Unit,
) = Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
) {
    val none = stringResource(Res.string.actor_type_parent_none)
    Text(
        text = stringResource(Res.string.actor_type_parent),
        style = MaterialTheme.typography.labelMedium,
    )
    SearchableChoiceButton(
        label = parent ?: none,
        options = listOf("") + choices,
        optionText = { it.ifEmpty { none } },
        onSelected = { onParentChange(it.ifEmpty { null }) },
    )
    val opener = LocalKotlinCodeOpener.current
    if (kotlinParent != null && opener != null && kotlinParent.qualifiedName == parent) {
        IconActionButton(
            icon = Res.drawable.ic_code,
            label = Res.string.action_open_code,
            onClick = { opener.open(kotlinParent) },
        )
    }
}
