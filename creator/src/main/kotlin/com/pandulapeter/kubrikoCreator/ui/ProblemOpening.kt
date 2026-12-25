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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantChat
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.openInSystemEditor
import com.pandulapeter.kubrikoCreator.ui.code.pathInProject
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.assistant_prompt_fix_problem
import kubriko.creator.generated.resources.assistant_prompt_fix_problems
import kubriko.creator.generated.resources.assistant_prompt_fix_session_failure
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import java.io.File

/**
 * What the console offers about the build problems of the project at [rootDirectory]: to go to their place ([goTo]), and
 * to ask the assistant about them in the conversation shown, which opens with the request written but not sent.
 *
 * @param onFailed Told why a problem's file couldn't be opened.
 */
@Composable
internal fun rememberConsoleProblemActions(
    uiState: WorkspaceUiState,
    selection: SelectionController,
    codeLocation: GeneratedCodeLocation?,
    rootDirectory: File,
    currentChat: StateFlow<AssistantChat?>,
    onFailed: (Throwable) -> Unit,
): ConsoleProblemActions {
    val scope = rememberCoroutineScope()
    val request = stringResource(Res.string.assistant_prompt_fix_problem)
    val failureRequest = stringResource(Res.string.assistant_prompt_fix_session_failure)
    return remember(uiState, selection, codeLocation, rootDirectory, currentChat, request, failureRequest) {
        ConsoleProblemActions(
            onOpen = { problem -> scope.launch { selection.goTo(problem, codeLocation, rootDirectory, onFailed) } },
            onAskToFix = { problem ->
                uiState.assistantDrafts.askAbout(problem, if (problem is ConsoleEntry.SessionFailure) failureRequest else request, currentChat.value)
                uiState.showAssistant()
            },
            onAskToFixAll = { first, count ->
                scope.launch {
                    uiState.assistantDrafts.askAbout(first, getString(Res.string.assistant_prompt_fix_problems, count), currentChat.value)
                    uiState.showAssistant()
                }
            },
        )
    }
}

/**
 * Goes to where [problem] is: the type it is in the generated code of, or else its line in the code editor, or,
 * for a file outside the project, that file in the system's app for it, off the main thread. Does nothing for a problem whose file isn't known.
 *
 * @param rootDirectory The project's folder, which the problem's path starts from unless it is absolute.
 * @param onFailed Told why the file couldn't be opened.
 */
internal suspend fun SelectionController.goTo(
    problem: ConsoleEntry.Problem,
    codeLocation: GeneratedCodeLocation?,
    rootDirectory: File,
    onFailed: (Throwable) -> Unit,
    openFile: (File) -> Unit = ::openInSystemEditor,
) {
    val path = problem.path ?: return
    if (selectTypeGeneratedInto(path, codeLocation)) return
    if (pathInProject(problem, rootDirectory)?.let { openInCode(it, problem.line, problem.column) } == true) return
    withContext(Dispatchers.IO) { runCatching { openFile(rootDirectory.resolve(path)) } }.onFailure(onFailed)
}

/**
 * Shows the type whose generated code is the file at [path], a path from the project's root, returning whether there is
 * one.
 */
internal fun SelectionController.selectTypeGeneratedInto(path: String, codeLocation: GeneratedCodeLocation?): Boolean =
    codeLocation?.typeGeneratedInto(path)?.let { selectType(it) } == true

/**
 * The name the type has whose generated code is the file at [path], a path from the project's root, if there is one: the file
 * may as well be one every project has. Null for a file outside the generated code.
 */
internal fun GeneratedCodeLocation.typeGeneratedInto(path: String): String? =
    path.takeIf { it.startsWith(directoryOf(ActorTypeCodeGenerator.GENERATED_PACKAGE) + "/") }?.substringAfterLast('/')?.removeSuffix(".kt")
