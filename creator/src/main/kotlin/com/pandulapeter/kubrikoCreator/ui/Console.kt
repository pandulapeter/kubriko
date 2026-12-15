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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.copyToClipboard
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_clear_console
import kubriko.creator.generated.resources.action_collapse_console
import kubriko.creator.generated.resources.action_copy_console
import kubriko.creator.generated.resources.action_copy_console_line
import kubriko.creator.generated.resources.action_expand_console
import kubriko.creator.generated.resources.console_title
import kubriko.creator.generated.resources.ic_clear
import kubriko.creator.generated.resources.ic_console
import kubriko.creator.generated.resources.ic_copy
import kubriko.creator.generated.resources.ic_move_up
import org.jetbrains.compose.resources.stringResource

/**
 * The console at the bottom of the workspace, which can be collapsed to its header.
 *
 * @param actionOf What a line offers to do about what it says, shown after it, if anything.
 * @param onCopy Puts a text on the clipboard.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Console(
    lines: ConsoleLines,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onClear: () -> Unit,
    listHeight: Dp,
    actionOf: (ConsoleEntry) -> ConsoleLineAction? = { null },
    onCopy: (String) -> Unit = ::copyToClipboard,
) = Column(
    modifier = Modifier.fillMaxWidth(),
) {
    val copying = rememberCoroutineScope()
    val copy = { entries: List<ConsoleEntry> ->
        copying.launch { onCopy(consoleText(entries)) }
        Unit
    }
    PanelHeader(
        icon = Res.drawable.ic_console,
        title = stringResource(Res.string.console_title),
    ) {
        AnimatedVisibility(
            modifier = Modifier.weight(1f),
            visible = !isExpanded,
            enter = fadeIn(CreatorMotion.medium()),
            exit = fadeOut(CreatorMotion.short()),
        ) {
            lines.entries.lastOrNull()?.let { entry ->
                Text(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    text = entry.text(),
                    color = entry.color(),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconActionButton(
            icon = Res.drawable.ic_copy,
            label = Res.string.action_copy_console,
            onClick = { copy(lines.entries) },
            isEnabled = lines.entries.isNotEmpty(),
        )
        IconActionButton(
            icon = Res.drawable.ic_clear,
            label = Res.string.action_clear_console,
            onClick = onClear,
            isEnabled = lines.entries.isNotEmpty(),
        )
        val arrowRotation by animateFloatAsState(if (isExpanded) 180f else 0f, CreatorMotion.medium())
        IconActionButton(
            modifier = Modifier.graphicsLayer { rotationZ = arrowRotation },
            icon = Res.drawable.ic_move_up,
            label = if (isExpanded) Res.string.action_collapse_console else Res.string.action_expand_console,
            onClick = { onExpandedChange(!isExpanded) },
        )
    }
    AnimatedVisibility(
        visible = isExpanded,
        enter = expandVertically(CreatorMotion.medium()) + fadeIn(CreatorMotion.medium()),
        exit = shrinkVertically(CreatorMotion.medium()) + fadeOut(CreatorMotion.short()),
    ) {
        val listState = rememberLazyListState()
        val currentLines by rememberUpdatedState(lines)
        LaunchedEffect(listState) {
            var shownLastNumber: Long? = null
            // One collector rather than an effect per revision, so only the user's own scrolling can cut a scroll short.
            snapshotFlow { currentLines }.collect { shown ->
                val visibleItems = listState.layoutInfo.visibleItemsInfo
                val previousLastNumber = shownLastNumber
                shownLastNumber = shown.lastNumber
                val isFollowingNow = isFollowing(previousLastNumber, shown.firstNumber) { number -> visibleItems.any { item -> item.key.let { it is Long && it == number } } }
                if (shown.entries.isNotEmpty() && isFollowingNow) {
                    try {
                        listState.scrollToItem(shown.entries.lastIndex)
                    } catch (exception: CancellationException) {
                        // The user scrolled meanwhile (dragging, the wheel, keys, or selecting text): what they look at now decides.
                        ensureActive()
                    }
                }
            }
        }
        val menu = rememberRightClickMenuState()
        var clickedEntry by remember { mutableStateOf<ConsoleEntry?>(null) }
        SelectionContainer {
            LazyColumn(
                // The menu belongs to the list rather than to each line, so it stays open while new lines scroll the clicked
                // one away. It takes the right-click inside the SelectionContainer, whose own menu would open beside it.
                modifier = Modifier
                    .fillMaxWidth()
                    .height(listHeight)
                    .onPointerEvent(PointerEventType.Press, PointerEventPass.Initial) { if (it.buttons.isSecondaryPressed) clickedEntry = null }
                    .rightClickMenu(menu),
                state = listState,
            ) {
                itemsIndexed(lines.entries, key = { index, _ -> lines.firstNumber + index }) { _, entry ->
                    ConsoleLine(
                        modifier = Modifier.onPointerEvent(PointerEventType.Press) { if (it.buttons.isSecondaryPressed) clickedEntry = entry },
                        entry = entry,
                        action = actionOf(entry),
                    )
                }
            }
        }
        RightClickMenu(
            state = menu,
            actions = listOfNotNull(
                clickedEntry?.let { entry -> ContextAction(stringResource(Res.string.action_copy_console_line), Res.drawable.ic_copy) { copy(listOf(entry)) } },
                ContextAction(stringResource(Res.string.action_copy_console), Res.drawable.ic_copy, isEnabled = lines.entries.isNotEmpty()) { copy(lines.entries) },
            ),
        )
    }
}

/**
 * Whether the console's list goes on showing the newest line: it shows the one that was last before
 * ([previousLastNumber], [isShown]), or nothing was shown yet, or that line is gone (older than [firstNumber], the first
 * one kept), as when more lines came at once than the console keeps, which leaves nothing the user was reading.
 */
internal inline fun isFollowing(previousLastNumber: Long?, firstNumber: Long, isShown: (Long) -> Boolean): Boolean =
    previousLastNumber == null || previousLastNumber < firstNumber || isShown(previousLastNumber)

private val ConsoleLines.lastNumber get() = entries.lastIndex.takeIf { it >= 0 }?.let { firstNumber + it }

@Composable
private fun ConsoleLine(
    entry: ConsoleEntry,
    action: ConsoleLineAction?,
    modifier: Modifier = Modifier,
) = Row(
    modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 1.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(
        modifier = Modifier.weight(1f, fill = false),
        text = entry.text(),
        color = entry.color(),
        style = MaterialTheme.typography.bodySmall,
        fontFamily = FontFamily.Monospace,
    )
    if (action != null) {
        Text(
            modifier = Modifier.clickable(onClick = action.onClick).pointerHoverIcon(PointerIcon.Hand),
            text = stringResource(action.label),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            textDecoration = TextDecoration.Underline,
        )
    }
}

@Composable
private fun ConsoleEntry.color(): Color = when (this) {
    is ConsoleEntry.Status -> if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    is ConsoleEntry.Problem, is ConsoleEntry.SessionFailure -> MaterialTheme.colorScheme.error
    is ConsoleEntry.BuildOutput -> MaterialTheme.colorScheme.onSurfaceVariant
    is ConsoleEntry.Log -> if (isImportant) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * Whether the console opens by itself when [this] arrives: a problem or an error, or something the game logged, which
 * is how Log Blocks are seen. Build output and other status lines don't open it.
 */
internal val ConsoleEntry.opensConsole
    get() = when (this) {
        is ConsoleEntry.Problem, is ConsoleEntry.Log, is ConsoleEntry.SessionFailure -> true
        is ConsoleEntry.Status -> isError
        is ConsoleEntry.BuildOutput -> false
    }
