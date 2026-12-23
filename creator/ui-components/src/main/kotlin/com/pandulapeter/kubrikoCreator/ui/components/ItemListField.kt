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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.ic_close
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/**
 * The [items] of a list, one below the other, each with a button removing it, below [label] and a button adding [newItem]
 * at the end. The items may be changed faster than the model reports them back: what was changed shows at once, and each
 * change starts from it, so that none undoes the one before. Each item keeps its field, with what is typed into it, when one
 * above it goes.
 *
 * @param itemField The field of one item, in a row with its button.
 */
@Composable
public fun <T> ItemListField(
    label: String,
    items: List<T>,
    newItem: T,
    addIcon: DrawableResource,
    addLabel: StringResource,
    removeLabel: StringResource,
    onItemsChange: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    itemField: @Composable RowScope.(item: T, onItemChange: (T) -> Unit) -> Unit,
) {
    var shownItems by remember { mutableStateOf(items) }
    val sentItems = remember { SentValues<List<T>>() }
    val itemKeys = remember { ListItemKeys<T>() }
    val shownKeys = remember(shownItems) { itemKeys.update(shownItems) }
    val edits = remember { FieldEdits() }
    val currentItems by rememberUpdatedState(items)
    LaunchedEffect(items) {
        if (!sentItems.isEcho(items) && !edits.isWaiting) shownItems = items
    }
    LaunchedEffect(edits) {
        edits.collectOutcomes {
            awaitNewValue()
            sentItems.clear()
            shownItems = currentItems
        }
    }

    fun change(newItems: List<T>) {
        shownItems = newItems
        sentItems.add(newItems)
        edits.asking { onItemsChange(newItems) }
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconActionButton(icon = addIcon, label = addLabel, onClick = { change(shownItems + newItem) })
        }
        shownItems.forEachIndexed { index, item ->
            key(shownKeys[index]) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemField(item) { changed -> if (index < shownItems.size) change(shownItems.toMutableList().also { it[index] = changed }) }
                    IconActionButton(icon = Res.drawable.ic_close, label = removeLabel, onClick = { if (index < shownItems.size) change(shownItems.filterIndexed { other, _ -> other != index }) })
                }
            }
        }
    }
}
