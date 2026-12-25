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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import com.pandulapeter.kubrikoCreator.actors.StoryReading
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.PanelSplitter
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.components.rememberPanelHeight
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceStatus
import kotlinx.coroutines.flow.StateFlow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_read_release_notes
import kubriko.creator.generated.resources.action_run_waiting_game

/**
 * The workspace's console under a splitter that resizes it (opening it when it is closed), in a column [availableHeight]
 * tall. It opens by itself for lines worth seeing that arrive while it is shown ([ConsoleOpening]), of what the game
 * logs only for its first line since it was started or the console cleared. Whether it is open is its caller's to keep
 * ([expansion]), so that it outlives the composition.
 *
 * @param isGameWaiting Whether the game waits for the user to allow its changed code to run, to start or to be updated, which
 *   the console's header offers for as long as it does, as do the lines saying so ([onRunWaitingGame]).
 * @param problemActions What the lines naming a build problem offer, if anything.
 * @param story Where the story of the game that plays is, or null where nothing tells.
 */
@Composable
internal fun WorkspaceConsole(
    lines: StateFlow<ConsoleLines>,
    onClear: () -> Unit,
    panelLayout: PanelLayout,
    availableHeight: Dp,
    expansion: MutableState<Boolean>,
    isGameWaiting: Boolean = false,
    onRunWaitingGame: () -> Unit = {},
    problemActions: ConsoleProblemActions? = null,
    story: StateFlow<StoryReading?>? = null,
) {
    val console by lines.collectAsState()
    var isExpanded by expansion
    val opening = remember(lines) { ConsoleOpening(lines.value) }
    LaunchedEffect(console.revision) {
        if (opening.opensFor(console)) isExpanded = true
    }
    val height = rememberPanelHeight(Panel.CONSOLE, panelLayout)
    val systemOpening = LocalSystemOpening.current
    PanelSplitter(
        state = height,
        availableHeight = availableHeight,
        onDrag = { isExpanded = true },
    )
    Console(
        lines = console,
        isExpanded = isExpanded,
        onExpandedChange = { isExpanded = it },
        onClear = onClear,
        listHeight = height.heightIn(availableHeight),
        actionOf = remember(isGameWaiting, onRunWaitingGame, systemOpening) {
            val waitingActionOf = waitingGameActionOf(isGameWaiting, onRunWaitingGame)
            val releaseNotesActionOf = releaseNotesActionOf { systemOpening.openAddress(KUBRIKO_RELEASES_URL) }
            return@remember { entry -> waitingActionOf(entry) ?: releaseNotesActionOf(entry) }
        },
        problemActions = problemActions,
        onRunChangedCode = onRunWaitingGame.takeIf { isGameWaiting },
        story = story,
    )
}

/**
 * What the lines saying the game waits for the user's permission offer while it does ([isGameWaiting]): to run it.
 */
internal fun waitingGameActionOf(isGameWaiting: Boolean, onRun: () -> Unit): (ConsoleEntry) -> ConsoleLineAction? {
    val runIt = ConsoleLineAction(Res.string.action_run_waiting_game, onRun)
    return { entry -> runIt.takeIf { isGameWaiting && (entry as? ConsoleEntry.Status)?.text in waitingGameStatuses } }
}

/**
 * What the line saying the project was taken to another version of Kubriko offers: to read what changed in it, and in the
 * versions between.
 */
internal fun releaseNotesActionOf(onOpen: () -> Unit): (ConsoleEntry) -> ConsoleLineAction? {
    val readIt = ConsoleLineAction(Res.string.action_read_release_notes, onOpen)
    return { entry -> readIt.takeIf { (entry as? ConsoleEntry.Status)?.text == WorkspaceStatus.KUBRIKO_VERSION_CHANGED } }
}

private const val KUBRIKO_RELEASES_URL = "https://github.com/pandulapeter/kubriko/releases"

private val waitingGameStatuses = setOf(
    WorkspaceStatus.GAME_START_WAITING,
    WorkspaceStatus.GAME_START_WAITING_UNCOMPARED,
    WorkspaceStatus.GAME_WAITING_FOR_APPROVAL,
    WorkspaceStatus.GAME_WAITING_UNCOMPARED,
    WorkspaceStatus.WEB_GAME_WAITING_FOR_APPROVAL,
)
