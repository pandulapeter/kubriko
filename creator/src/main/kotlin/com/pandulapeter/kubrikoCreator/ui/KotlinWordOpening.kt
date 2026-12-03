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
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.ui.components.openInSystemEditor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Opens the Kotlin declaring the given function in the system's editor, where the workspace provides it.
 */
internal val LocalKotlinWordOpener = staticCompositionLocalOf<((KotlinWord) -> Unit)?> { null }

/**
 * What the hand-written functions were, for the Blocks calling one that is gone.
 */
internal val LocalKotlinWordHistory = staticCompositionLocalOf { KotlinWordHistory() }

/**
 * What the editors of a project whose types are [blockTypes] know and open of its hand-written Kotlin.
 */
@Composable
internal fun kotlinLocals(
    resources: Map<ResourceGroup, List<ProjectResource>>,
    blockTypes: BlockTypes?,
    rootDirectory: File,
    onFailed: (Throwable) -> Unit,
): Array<ProvidedValue<*>> = arrayOf(
    LocalComposableOpener provides rememberComposableOpener(resources, rootDirectory, blockTypes?.codeLocation),
    LocalKotlinWordOpener provides rememberKotlinWordOpener(rootDirectory, onFailed),
    LocalKotlinWordHistory provides (blockTypes?.wordHistory?.collectAsState()?.value ?: KotlinWordHistory()),
)

/**
 * What opens the functions of the project at [rootDirectory], off the main thread, calling [onFailed] on it for a file that can't be
 * opened.
 */
@Composable
private fun rememberKotlinWordOpener(rootDirectory: File, onFailed: (Throwable) -> Unit): (KotlinWord) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(rootDirectory) {
        { word -> scope.launch { withContext(Dispatchers.IO) { runCatching { openInSystemEditor(File(rootDirectory, word.path)) } }.onFailure(onFailed) } }
    }
}
