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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.git.Commit
import com.pandulapeter.kubrikoCreator.commands.git.DiscardChanges
import com.pandulapeter.kubrikoCreator.commands.git.StartVersionControl
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.screenplay.ScreenplaySettings
import com.pandulapeter.kubrikoCreator.ui.components.PanelRow
import com.pandulapeter.kubrikoCreator.ui.components.PanelSplitter
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidthState
import com.pandulapeter.kubrikoCreator.ui.components.sidePanel
import com.pandulapeter.kubrikoCreator.ui.git.CommitDraft
import com.pandulapeter.kubrikoCreator.ui.git.GitPanel
import com.pandulapeter.kubrikoCreator.ui.git.rememberChangeOpening
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The workspace's Version control panel, after the splitter that resizes it, with every change made through a command.
 *
 * @param rootDirectory The project's folder, whose screenplay settings say whether to remind about the pages.
 * @param screenplayRevision Raised whenever those settings may have changed, here or outside Kubriko Creator.
 * @param onCommand Dispatches a command, calling its second argument once the command succeeded.
 * @param onCancelSigning Gives up the commit that waits for the user's signing program, which is no change to the project.
 * @param commitDraft The commit message being written, which outlasts the panel.
 */
@Composable
internal fun WorkspaceGitSidePanel(
    gitState: StateFlow<GitState>,
    rootDirectory: File,
    screenplayRevision: StateFlow<Int>,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCancelSigning: () -> Unit,
    commitDraft: CommitDraft,
    width: PanelWidthState,
    row: PanelRow,
) {
    PanelSplitter(width, row)
    val currentRevision by screenplayRevision.collectAsState()
    val areRemindersShown by produceState(false, rootDirectory, currentRevision) {
        value = withContext(Dispatchers.IO) { ScreenplaySettings.read(rootDirectory).areRemindersShown }
    }
    GitPanel(
        modifier = Modifier.sidePanel(width.widthIn(row)),
        state = gitState,
        onStartVersionControl = { onCommand(Invocation(StartVersionControl, NoInput)) {} },
        onCommit = { message, onCommitted -> onCommand(Invocation(Commit, Commit.Input(message)), onCommitted) },
        onCancelSigning = onCancelSigning,
        onDiscard = { change -> onCommand(Invocation(DiscardChanges, DiscardChanges.Input(change.paths))) {} },
        onOpen = rememberChangeOpening(rootDirectory),
        areScreenplayRemindersShown = areRemindersShown,
        draft = commitDraft,
    )
}
