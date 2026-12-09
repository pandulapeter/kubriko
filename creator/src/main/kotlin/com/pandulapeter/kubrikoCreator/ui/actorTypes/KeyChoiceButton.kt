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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.composeKeyNameOf
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.MenuButtonFace
import com.pandulapeter.kubrikoCreator.ui.components.MenuStyle
import com.pandulapeter.kubrikoCreator.ui.components.highlightedMatch
import com.pandulapeter.kubrikoCreator.ui.components.matchHighlightStyle
import com.pandulapeter.kubrikoCreator.ui.components.matchingOptions
import com.pandulapeter.kubrikoCreator.ui.components.scrollEdgeFades
import com.pandulapeter.kubrikoCreator.ui.keepInView
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_keyboard
import kubriko.creator.generated.resources.key_listening
import kubriko.creator.generated.resources.key_none_found
import kubriko.creator.generated.resources.key_press
import kubriko.creator.generated.resources.key_search
import org.jetbrains.compose.resources.stringResource

/**
 * Which key an Event or a condition reacts to: a button showing it, which opens every key Compose knows, the common ones
 * first, filtered by what is typed, or chosen by pressing it. Up and Down move the lit row, Enter picks it (or the
 * closest match of what is typed), and Escape stops listening for a key, or else closes the panel; Escape itself is
 * chosen from the list.
 */
@Composable
internal fun KeyChoiceButton(
    key: KeyChoice,
    onSelected: (KeyChoice) -> Unit,
) = Box {
    var isExpanded by remember { mutableStateOf(false) }
    MenuButtonFace(
        label = key.text(),
        onClick = { isExpanded = true },
    )
    if (isExpanded) {
        Popup(
            onDismissRequest = { isExpanded = false },
            properties = PopupProperties(focusable = true),
        ) {
            KeyChoicePanel(
                onSelected = {
                    isExpanded = false
                    onSelected(it)
                },
                onDismissed = { isExpanded = false },
            )
        }
    }
}

@Composable
private fun KeyChoicePanel(
    onSelected: (KeyChoice) -> Unit,
    onDismissed: () -> Unit,
) = Surface(
    modifier = Modifier.width(260.dp),
    shape = MenuStyle.shape,
    color = MenuStyle.color,
    border = MenuStyle.border,
    shadowElevation = MenuStyle.elevation,
) {
    var query by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val commonTitles = KeyChoice.common.associateWith { it.text() }
    val keys = remember(query, commonTitles) { matchingKeys(query) { commonTitles[it] ?: readableKeyName(it.composeKeyName) } }
    var litKey by remember { mutableStateOf<KeyChoice?>(null) }
    val lit = litKeyIndexOf(keys, litKey, query)
    val listState = rememberLazyListState()
    LaunchedEffect(isListening) { focusRequester.requestFocus() }
    LaunchedEffect(lit) { if (lit in keys.indices) listState.keepInView(lit) }
    Column {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isListening) {
                Text(
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .focusable()
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                if (event.key == Key.Escape) isListening = false else composeKeyNameOf(event.key)?.let { onSelected(KeyChoice(it)) }
                            }
                            true
                        },
                    text = stringResource(Res.string.key_listening),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                CompactTextField(
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionDown -> litKey = keys.getOrNull(steppedKeyIndex(lit, 1, keys.size))
                                Key.DirectionUp -> litKey = keys.getOrNull(steppedKeyIndex(lit, -1, keys.size))
                                Key.Enter, Key.NumPadEnter -> keys.getOrNull(lit)?.let(onSelected)
                                Key.Escape -> onDismissed()
                                else -> return@onPreviewKeyEvent false
                            }
                            true
                        },
                    value = query,
                    onValueChange = {
                        query = it
                        litKey = null
                    },
                    placeholder = stringResource(Res.string.key_search),
                    isClearable = true,
                )
            }
            IconActionButton(
                icon = Res.drawable.ic_keyboard,
                label = Res.string.key_press,
                onClick = { isListening = !isListening },
                tint = if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (keys.isEmpty()) {
            Text(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                text = stringResource(Res.string.key_none_found),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val highlightStyle = matchHighlightStyle()
        LazyColumn(
            modifier = Modifier.fillMaxWidth().scrollEdgeFades(listState, MenuStyle.color),
            state = listState,
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            itemsIndexed(keys, key = { _, key -> key.composeKeyName }) { index, key ->
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (index == lit) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier)
                        .focusProperties { canFocus = false }
                        .clickable { onSelected(key) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    text = highlightedMatch(commonTitles[key] ?: readableKeyName(key.composeKeyName), query, highlightStyle),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/**
 * Every key whose title (from [titleOf]) or Compose name matches [query] ([matchingOptions]), the closest first,
 * otherwise in the order of [KeyChoice.all].
 */
internal fun matchingKeys(query: String, titleOf: (KeyChoice) -> String) = matchingOptions(query, KeyChoice.all, titleOf, alsoMatching = { it.composeKeyName })

/**
 * A Compose key name made readable, with words apart: `MediaPlayPause` is "Media Play Pause", `NumPad5` "Num Pad5".
 */
internal fun readableKeyName(composeKeyName: String) = composeKeyName.replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")

/**
 * The row of [keys] to light: the one of [litKey] (where the arrows moved), wherever the list now has it, otherwise the
 * closest match once something is typed, and none while nothing is, so Enter never picks a key nobody pointed at.
 */
internal fun litKeyIndexOf(keys: List<KeyChoice>, litKey: KeyChoice?, query: String): Int =
    litKey?.let { keys.indexOf(it).takeIf { index -> index >= 0 } } ?: if (query.isNotBlank() && keys.isNotEmpty()) 0 else -1

/**
 * The row [step] rows from [index] in a list of [count] rows, around its ends; from no row (-1), Down lights the first
 * row and Up the last. -1 when the list is empty.
 */
internal fun steppedKeyIndex(index: Int, step: Int, count: Int): Int = when {
    count == 0 -> -1
    index !in 0 until count -> if (step > 0) 0 else count - 1
    else -> (index + step).mod(count)
}
