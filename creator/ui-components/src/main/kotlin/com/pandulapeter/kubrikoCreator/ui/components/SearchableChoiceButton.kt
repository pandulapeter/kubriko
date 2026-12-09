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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.choice_none_found
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.choice_search
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * An outlined button showing the chosen option, which opens [options] in a [Popover] under it: a lazy list, with a field
 * filtering it ([matchingOptions]) once there are more than [SEARCH_THRESHOLD]. The arrow keys move through the options
 * and Enter picks the one they reached, or without one the first match; Escape closes. Enter with nothing typed and no
 * option reached picks nothing, since the first option is often "none", which would clear the choice.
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
    Popover(
        state = panel,
        modifier = Modifier.width(260.dp),
    ) {
        val titles = options.map { optionText(it) }
        ChoicePanel(
            label = label,
            titles = titles,
            icons = optionIcon?.let { iconOf -> options.map(iconOf) },
            hint = hint,
            onSelected = { index ->
                panel.close()
                onSelected(options[index])
            },
            onDismissed = panel::close,
        )
    }
}

/**
 * How many options a [SearchableChoiceButton] lists before it offers a field to filter them.
 */
internal const val SEARCH_THRESHOLD = 8

/**
 * Which of [count] options the arrow keys reach from [current] (none yet when null) by [step]: the first or the last
 * from none, and no further than either end.
 */
internal fun steppedChoice(current: Int?, step: Int, count: Int): Int? = when {
    count == 0 -> null
    current == null -> if (step > 0) 0 else count - 1
    else -> (current + step).coerceIn(0, count - 1)
}

@Composable
private fun ChoicePanel(
    label: String,
    titles: List<String>,
    icons: List<DrawableResource?>?,
    hint: String?,
    onSelected: (index: Int) -> Unit,
    onDismissed: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val matches = remember(query, titles) { matchingOptions(query, titles.indices.toList(), titleOf = { titles[it] }) }
    var reached by remember(matches) { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(reached) { reached?.let { listState.bringIntoView(it) } }
    val hasSearch = titles.size > SEARCH_THRESHOLD
    val focusRequester = remember { FocusRequester() }
    if (!hasSearch) LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Column(
        modifier = Modifier
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionDown, Key.DirectionUp -> true.also { reached = steppedChoice(reached, if (event.key == Key.DirectionDown) 1 else -1, matches.size) }
                    Key.Enter, Key.NumPadEnter -> true.also {
                        val chosen = reached?.let(matches::getOrNull) ?: matches.firstOrNull()?.takeIf { query.isNotBlank() }
                        chosen?.let(onSelected)
                    }
                    Key.Escape -> true.also { onDismissed() }
                    else -> false
                }
            }
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        if (hasSearch) {
            ChoiceSearchField(
                query = query,
                onQueryChange = { query = it },
            )
        }
        if (matches.isEmpty() && (hint == null || titles.isNotEmpty())) {
            PanelMessage(stringResource(Res.string.choice_none_found), Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        }
        if (titles.isNotEmpty()) {
            val highlightStyle = matchHighlightStyle()
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth().scrollEdgeFades(listState, MenuStyle.color),
                state = listState,
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                itemsIndexed(matches, key = { _, index -> index }) { position, index ->
                    ChoiceRow(
                        text = highlightedMatch(titles[index], query, highlightStyle),
                        icon = icons?.get(index),
                        hasIcons = icons != null,
                        isChosen = titles[index] == label,
                        isReached = position == reached,
                        onClick = { onSelected(index) },
                    )
                }
            }
        }
        hint?.let { PanelMessage(it, Modifier.padding(start = 12.dp, end = 12.dp, top = if (titles.isEmpty()) 8.dp else 0.dp, bottom = 8.dp)) }
    }
}

/**
 * Scrolls the list just enough to show its item at [index] whole.
 */
private suspend fun LazyListState.bringIntoView(index: Int) {
    val visible = layoutInfo.visibleItemsInfo
    val first = visible.firstOrNull { it.offset >= layoutInfo.viewportStartOffset }?.index ?: return
    val last = visible.lastOrNull { it.offset + it.size <= layoutInfo.viewportEndOffset }?.index ?: return
    when {
        index < first -> scrollToItem(index)
        index > last -> scrollToItem((index - (last - first)).coerceAtLeast(0))
    }
}

@Composable
private fun ChoiceRow(
    text: AnnotatedString,
    icon: DrawableResource?,
    hasIcons: Boolean,
    isChosen: Boolean,
    isReached: Boolean,
    onClick: () -> Unit,
) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .background(if (isReached) MenuStyle.highlight else Color.Transparent)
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
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    CompactTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .padding(top = 8.dp, bottom = 4.dp)
            .focusRequester(focusRequester),
        value = query,
        onValueChange = onQueryChange,
        placeholder = stringResource(Res.string.choice_search),
        isClearable = true,
    )
}
