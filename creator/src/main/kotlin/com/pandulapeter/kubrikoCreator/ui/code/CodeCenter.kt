/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalWindowInfo
import com.pandulapeter.kubrikoCreator.code.CodeFile
import com.pandulapeter.kubrikoCreator.code.CodeFiles
import com.pandulapeter.kubrikoCreator.code.CodeLanguage
import com.pandulapeter.kubrikoCreator.code.WordMaking
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.code.WriteCode
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.screenplay.MovedFiles
import com.pandulapeter.kubrikoCreator.ui.CenterNotice
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWordMaker
import com.pandulapeter.kubrikoCreator.ui.NoticeAction
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_close
import kubriko.creator.generated.resources.action_open_in_system_editor
import kubriko.creator.generated.resources.code_missing
import kubriko.creator.generated.resources.code_not_text
import kubriko.creator.generated.resources.code_too_long
import kubriko.creator.generated.resources.code_unreadable
import org.jetbrains.compose.resources.stringResource
import java.io.File

/**
 * The code editor in the workspace's center, showing the file at [path], a path from the project's root, among the open [tabs].
 */
@Composable
internal fun CodeCenter(
    path: String,
    tabs: CodeTabs,
    commands: CommandExecutor,
    selection: SelectionController,
    console: StateFlow<ConsoleLines>,
    modifier: Modifier = Modifier,
) {
    val reveal by selection.revealed.collectAsState()
    val lines by console.collectAsState()
    val rootDirectory = commands.context.project.rootDirectory
    val systemOpening = LocalSystemOpening.current
    CodeCenter(
        modifier = modifier,
        path = path,
        tabs = tabs,
        files = commands.context.codeFiles,
        movedFiles = commands.context.movedFiles,
        rootDirectory = rootDirectory,
        console = lines,
        reveal = reveal?.place as? RevealedPlace.InCode,
        revealKey = reveal,
        onSave = { saved, onResult ->
            commands.dispatchWatching(Invocation(WriteCode, saved), onSuccess = { onResult(true) }, onFailure = { onResult(false) })
        },
        onSelect = selection::openCode,
        onMoved = { from, to -> selection.followMoved(WorkspaceSelection.Code(from), WorkspaceSelection.Code(to)) },
        onLeave = selection::leaving,
        onNothingLeft = selection::clear,
        onOpenOutside = { file -> systemOpening.openFile(file) },
    )
}

/**
 * @param reveal The place asked for last, gone to again whenever [revealKey] changes.
 * @param onSave Saves a file, telling its second argument whether that worked, once it is known.
 * @param onMoved Shows a file where it was moved, in place of where it was, if that is shown.
 * @param onLeave Runs what it is given once the file shown may be left.
 * @param onNothingLeft Shows something else once the last tab was closed.
 */
@Composable
internal fun CodeCenter(
    path: String,
    tabs: CodeTabs,
    files: CodeFiles,
    movedFiles: MovedFiles,
    rootDirectory: File,
    console: ConsoleLines,
    reveal: RevealedPlace.InCode?,
    revealKey: Any?,
    onSave: (WriteCode.Input, onResult: (Boolean) -> Unit) -> Unit,
    onSelect: (path: String) -> Unit,
    onMoved: (from: String, to: String) -> Unit,
    onLeave: (proceed: () -> Unit) -> Unit,
    onNothingLeft: () -> Unit,
    onOpenOutside: (File) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnSave by rememberUpdatedState(onSave)
    fun showNeighbor(closed: String) = tabs.close(closed)?.let(onSelect) ?: onNothingLeft()
    fun close(closed: String) {
        when {
            closed == path -> onLeave { showNeighbor(closed) }
            // Shown first, since what is typed into it is the user's to settle.
            tabs.stateOf(closed)?.asksBeforeLeaving == true -> onSelect(closed)
            else -> tabs.close(closed)
        }
    }
    val state = tabs.stateOf(path)
    val problems = remember(console, rootDirectory) { console.problemsByFile(rootDirectory) }
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(isWindowFocused) { if (!isWindowFocused) tabs.stateOf(path)?.save() }
    LaunchedEffect(path) { tabs.open(path) }
    FollowingMovedFiles(tabs, files, movedFiles, onMoved)
    Column(
        // Leaving the text for the find bar or a tab's button is no leaving, so nothing is built for it.
        modifier = modifier.onFocusChanged {
            tabs.focusedPath = path.takeIf { _ -> it.hasFocus }
            if (!it.hasFocus) tabs.stateOf(path)?.save()
        }.onKeyEvent { tabs.stateOf(path)?.onFileKey(it) == true },
    ) {
        CodeTabStrip(
            tabs = tabs,
            shownPath = path,
            problemCountOf = { file -> problems[file]?.values.orEmpty().sumOf { it.size } },
            onSelect = onSelect,
            onClose = ::close,
            onOpenOutside = {
                tabs.stateOf(path)?.save()
                files.fileOf(path)?.let(onOpenOutside)
            },
        )
        HorizontalDivider()
        key(path) {
            var file by remember { mutableStateOf<CodeFile?>(null) }
            var isMissing by remember { mutableStateOf(false) }
            LaunchedEffect(files) {
                files.follow(path, Dispatchers.IO).collect { read ->
                    when (read) {
                        is CodeFile.Text -> {
                            tabs.onRead(path, read.text) { savedPath, text, known, onResult ->
                                currentOnSave(WriteCode.Input(savedPath, text, known, tabs.stateOf(savedPath)?.hasWindowsLineBreaks == true), onResult)
                            }
                            tabs.stateOf(path)?.hasWindowsLineBreaks = read.hasWindowsLineBreaks
                        }
                        CodeFile.Gone -> tabs.stateOf(path)?.onGone()
                        CodeFile.NotText, CodeFile.TooLong -> tabs.stateOf(path)?.onUneditable()
                        CodeFile.Unreadable -> Unit
                    }
                    file = read
                }
            }
            LaunchedEffect(file) {
                isMissing = false
                if (file != CodeFile.Gone) return@LaunchedEffect
                // Some programs delete a file before they write it anew.
                delay(GONE_FOR_GOOD_IN_MILLISECONDS)
                val gone = tabs.stateOf(path)
                if (gone == null) isMissing = true else if (!gone.hasUnsavedText) showNeighbor(path)
            }
            val isUneditable = file == CodeFile.NotText || file == CodeFile.TooLong
            when {
                isMissing || (isUneditable && state?.hasUnsavedText != true) || (file == CodeFile.Unreadable && state == null) -> CenterNotice(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    title = path,
                    message = stringResource(messageOf(file)),
                    closeLabel = stringResource(Res.string.action_close),
                    onClose = { close(path) },
                    actions = if (isMissing) emptyList() else listOf(NoticeAction(label = stringResource(Res.string.action_open_in_system_editor), onClick = { files.fileOf(path)?.let(onOpenOutside) })),
                )
                state != null -> OpenCode(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = state,
                    path = path,
                    problems = problems[path].orEmpty(),
                    reveal = reveal?.takeIf { it.path == path },
                    revealKey = revealKey,
                    onDiscard = {
                        state.discard()
                        close(path)
                    },
                )
            }
        }
    }
}

@Composable
private fun OpenCode(
    state: CodeEditorState,
    path: String,
    problems: Map<Int, List<ConsoleEntry.Problem>>,
    reveal: RevealedPlace.InCode?,
    revealKey: Any?,
    onDiscard: () -> Unit,
    modifier: Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val wordLines = rememberWordLines(state, path)
    val makeableWord = rememberMakeableWord(state, path)
    val maker = LocalKotlinWordMaker.current
    var madeWord by remember(state) { mutableStateOf<Pair<String, WordMaking.Declaration>?>(null) }
    CodeLeaving(state, path)
    LaunchedEffect(state, revealKey) {
        if (reveal != null) state.goTo(reveal.line, reveal.column ?: 1)
        focusRequester.requestFocus()
    }
    CodeNotices(state, onDiscard)
    if (state.find.isOpen) {
        CodeFindBar(
            state = state,
            onReplaced = { focusRequester.requestFocus() },
            onClose = {
                state.find.close()
                focusRequester.requestFocus()
            },
        )
        HorizontalDivider()
    }
    CodeEditor(
        modifier = modifier,
        state = state,
        language = CodeLanguage.of(path) ?: CodeLanguage.PLAIN,
        name = path,
        focusRequester = focusRequester,
        problemLines = problems.keys,
        wordMarks = { layout, marksModifier ->
            CodeWordMarks(
                modifier = marksModifier,
                lines = wordLines,
                layout = layout,
                makeable = makeableWord,
                isRoomKept = maker?.canHaveWords(path) == true,
                onMake = {
                    val text = state.draft.text.toString()
                    // Looked for again, since what the mark is about may have been typed over since.
                    madeWord = makeableWord?.let { (line, _) -> WordMaking.declarationAt(text, line) }?.let { text to it }
                },
            )
        },
    )
    HorizontalDivider()
    CodeStatusBar(state, problems)
    madeWord?.let { (text, declaration) ->
        val isStillThere by remember(state, text) { derivedStateOf { state.draft.text.contentEquals(text) } }
        LaunchedEffect(isStillThere) { if (!isStillThere) madeWord = null }
        if (maker != null && isStillThere) {
            MakeWordDialog(
                path = path,
                text = text,
                declaration = declaration,
                wordsWith = { maker.wordsWith(path, it) },
                onMake = { change ->
                    state.apply(change)
                    state.save()
                },
                onDismiss = {
                    madeWord = null
                    focusRequester.requestFocus()
                },
            )
        }
    }
}

/**
 * Why [file] isn't shown.
 */
private fun messageOf(file: CodeFile?) = when (file) {
    CodeFile.NotText -> Res.string.code_not_text
    CodeFile.TooLong -> Res.string.code_too_long
    CodeFile.Unreadable -> Res.string.code_unreadable
    CodeFile.Gone, is CodeFile.Text, null -> Res.string.code_missing
}

private const val GONE_FOR_GOOD_IN_MILLISECONDS = 1_000L
