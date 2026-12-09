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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.choice_none_found
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.choice_search
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * An outlined button showing the chosen option, which opens [options] in a panel: a lazy list, with a field filtering it
 * ([matchingOptions]) once there are more than [SEARCH_THRESHOLD], where Enter picks the first match and Escape closes.
 * Enter with nothing typed picks nothing, since the first option is often "none", which would clear the choice.
 *
 * @param isMissing Whether the chosen option no longer exists ([MenuButtonFace]).
 * @param hint Shown below the options, saying why there are none (or none besides choosing nothing) and how to add some,
 *   instead of an empty panel.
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
    var isExpanded by remember { mutableStateOf(false) }
    if (face != null) {
        face { isExpanded = true }
    } else {
        MenuButtonFace(
            label = label,
            onClick = { isExpanded = true },
            isMissing = isMissing,
        )
    }
    if (isExpanded) {
        Popup(
            onDismissRequest = { isExpanded = false },
            properties = PopupProperties(focusable = true),
        ) {
            val titles = options.map { optionText(it) }
            ChoicePanel(
                label = label,
                titles = titles,
                icons = optionIcon?.let { iconOf -> options.map(iconOf) },
                hint = hint,
                onSelected = { index ->
                    isExpanded = false
                    onSelected(options[index])
                },
                onDismissed = { isExpanded = false },
            )
        }
    }
}

/**
 * How many options a [SearchableChoiceButton] lists before it offers a field to filter them.
 */
internal const val SEARCH_THRESHOLD = 8

@Composable
private fun ChoicePanel(
    label: String,
    titles: List<String>,
    icons: List<DrawableResource?>?,
    hint: String?,
    onSelected: (index: Int) -> Unit,
    onDismissed: () -> Unit,
) = Surface(
    modifier = Modifier.width(260.dp),
    shape = MenuStyle.shape,
    color = MenuStyle.color,
    border = MenuStyle.border,
    shadowElevation = MenuStyle.elevation,
) {
    var query by remember { mutableStateOf("") }
    val matches = remember(query, titles) { matchingOptions(query, titles.indices.toList(), titleOf = { titles[it] }) }
    Column {
        if (titles.size > SEARCH_THRESHOLD) {
            ChoiceSearchField(
                query = query,
                onQueryChange = { query = it },
                onConfirmed = { if (query.isNotBlank()) matches.firstOrNull()?.let(onSelected) },
                onDismissed = onDismissed,
            )
        }
        if (matches.isEmpty() && (hint == null || titles.isNotEmpty())) {
            PanelMessage(stringResource(Res.string.choice_none_found), Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        }
        if (titles.isNotEmpty()) {
            val listState = rememberLazyListState()
            val highlightStyle = matchHighlightStyle()
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth().scrollEdgeFades(listState, MenuStyle.color),
                state = listState,
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(matches, key = { it }) { index ->
                    ChoiceRow(
                        text = highlightedMatch(titles[index], query, highlightStyle),
                        icon = icons?.get(index),
                        hasIcons = icons != null,
                        isChosen = titles[index] == label,
                        onClick = { onSelected(index) },
                    )
                }
            }
        }
        hint?.let { PanelMessage(it, Modifier.padding(start = 12.dp, end = 12.dp, top = if (titles.isEmpty()) 8.dp else 0.dp, bottom = 8.dp)) }
    }
}

@Composable
private fun ChoiceRow(
    text: AnnotatedString,
    icon: DrawableResource?,
    hasIcons: Boolean,
    isChosen: Boolean,
    onClick: () -> Unit,
) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val color = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    if (hasIcons) {
        Box(Modifier.size(16.dp)) {
            icon?.let { Icon(modifier = Modifier.size(16.dp), painter = painterResource(it), contentDescription = null, tint = color) }
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
    )
}

@Composable
private fun PanelMessage(
    text: String,
    modifier: Modifier,
) = Text(
    modifier = modifier,
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun ChoiceSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onConfirmed: () -> Unit,
    onDismissed: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    CompactTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .padding(top = 8.dp, bottom = 4.dp)
            .focusRequester(focusRequester)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Enter, Key.NumPadEnter -> {
                        onConfirmed()
                        true
                    }
                    Key.Escape -> {
                        onDismissed()
                        true
                    }
                    else -> false
                }
            },
        value = query,
        onValueChange = onQueryChange,
        placeholder = stringResource(Res.string.choice_search),
        isClearable = true,
    )
}
