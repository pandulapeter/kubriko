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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.ItemListField
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_list_item
import kubriko.creator.generated.resources.action_remove_list_item
import kubriko.creator.generated.resources.ic_add

/**
 * The items of a text list Property: those it starts with, or those a Scene gives it.
 */
@Composable
internal fun TextListField(
    label: String,
    items: List<String>,
    onItemsChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) = ItemListField(
    modifier = modifier.fillMaxWidth(),
    label = label,
    items = items,
    newItem = "",
    addIcon = Res.drawable.ic_add,
    addLabel = Res.string.action_add_list_item,
    removeLabel = Res.string.action_remove_list_item,
    onItemsChange = onItemsChange,
    itemField = { item, onItemChange ->
        BufferedTextField(
            modifier = Modifier.weight(1f),
            value = item,
            onValueChange = onItemChange,
        )
    },
)
