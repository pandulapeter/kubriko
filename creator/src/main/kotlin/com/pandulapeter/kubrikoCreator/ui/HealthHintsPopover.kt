/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.components.MenuStyle
import com.pandulapeter.kubrikoCreator.ui.components.Popover
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.scrollEdgeFades

/**
 * The findings of [summary] in a list open while [state] is, the problems first. One that is at an Event or a Block, or
 * about a Property, goes there when clicked or when Enter is pressed on it ([onOpen]); the others are about the whole of
 * what is open already, so Enter opens their menu, as the menu key does for any. The arrow keys, Home, and End go through
 * them, and Escape closes the list.
 */
@Composable
internal fun HealthHintsPopover(
    state: RightClickMenuState,
    summary: HealthSummary,
    onOpen: (HealthFinding) -> Unit,
) = Popover(
    state = state,
    modifier = Modifier.widthIn(max = 420.dp).heightIn(max = 320.dp),
) {
    FindingsList(
        findings = remember(summary) { summary.problems + summary.hints },
        onOpen = { finding ->
            state.close()
            onOpen(finding)
        },
        onClose = state::close,
    )
}

@Composable
private fun FindingsList(
    findings: List<HealthFinding>,
    onOpen: (HealthFinding) -> Unit,
    onClose: () -> Unit,
) {
    var reached by remember { mutableIntStateOf(0) }
    val shownReached = reached.coerceAtMost(findings.lastIndex)
    val menus = remember(findings) { findings.map { RightClickMenuState() } }
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    LaunchedEffect(shownReached) { if (!listState.isShownWhole(shownReached)) listState.scrollToItem(shownReached) }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .onKeyEvent { event ->
                val isPressed = event.type == KeyEventType.KeyDown
                val reachedMenu = menus.getOrNull(shownReached)
                if (event.isMenuKey) reachedMenu?.openByKey()
                when (event.key) {
                    Key.DirectionDown -> true.also { if (isPressed) reached = (shownReached + 1).coerceAtMost(findings.lastIndex) }
                    Key.DirectionUp -> true.also { if (isPressed) reached = (shownReached - 1).coerceAtLeast(0) }
                    Key.MoveHome -> true.also { if (isPressed) reached = 0 }
                    Key.MoveEnd -> true.also { if (isPressed) reached = findings.lastIndex }
                    Key.Enter, Key.NumPadEnter -> true.also {
                        val finding = findings.getOrNull(shownReached)?.takeIf { it.isAboutAPart }
                        when {
                            !isPressed -> Unit
                            finding != null -> onOpen(finding)
                            else -> reachedMenu?.openByKey()
                        }
                    }
                    Key.Escape -> true.also { if (isPressed) onClose() }
                    else -> event.isMenuKey
                }
            }
            .focusRequester(focusRequester)
            .focusable()
            .scrollEdgeFades(listState, MenuStyle.color),
        state = listState,
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        itemsIndexed(findings) { index, finding ->
            HealthFindingRow(
                finding = finding,
                onOpen = if (finding.isAboutAPart) ({ onOpen(finding) }) else null,
                isAtKeys = index == shownReached,
                menu = menus[index],
                onAsked = onClose,
            )
        }
    }
}

/**
 * Whether going to [this] shows more than the editor of what it is about.
 */
private val HealthFinding.isAboutAPart: Boolean get() = (place as? RelationPlace.Type)?.eventIndex != null || subject is RelationSubject.Property

/**
 * Whether the item at [index] is within the list with nothing cut off, or the list isn't laid out yet.
 */
private fun LazyListState.isShownWhole(index: Int): Boolean {
    val info = layoutInfo
    if (info.visibleItemsInfo.isEmpty()) return true
    return info.visibleItemsInfo.any { it.index == index && it.offset >= info.viewportStartOffset && it.offset + it.size <= info.viewportEndOffset }
}
