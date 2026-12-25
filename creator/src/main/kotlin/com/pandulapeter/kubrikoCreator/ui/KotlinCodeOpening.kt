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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.code.CodeFile
import com.pandulapeter.kubrikoCreator.code.CodeFiles
import com.pandulapeter.kubrikoCreator.code.CodeSearch
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Opens the project's hand-written Kotlin in the code editor.
 */
internal fun interface KotlinCodeOpener {

    /**
     * Opens the file at [path], from the project's root, at the line [lineIn] finds in its text, if any. It is called off the
     * main thread.
     */
    fun open(path: String, lineIn: (text: String) -> Int?)
}

internal fun KotlinCodeOpener.open(word: KotlinWord) = open(word.path) { CodeSearch.lineOf(it, word) }

internal fun KotlinCodeOpener.open(parent: KotlinParent) = open(parent.path) { CodeSearch.lineDeclaringType(it, parent.qualifiedName.substringAfterLast('.')) }

/**
 * What opens the Kotlin the Blocks and types use, where the workspace provides it.
 */
internal val LocalKotlinCodeOpener = staticCompositionLocalOf<KotlinCodeOpener?> { null }

/**
 * The project's hand-written functions its Blocks can call.
 */
internal val LocalKotlinWords = compositionLocalOf<List<KotlinWord>> { emptyList() }

/**
 * Tells what a file would let Blocks use, before it is saved.
 */
internal interface KotlinWordMaker {

    /**
     * Whether Blocks can use what the file at [path], from the project's root, declares.
     */
    fun canHaveWords(path: String): Boolean

    /**
     * The project's functions Blocks could use if the file at [path] held [text], or null if that can't be told.
     */
    suspend fun wordsWith(path: String, text: String): List<KotlinWord>?
}

/**
 * What makes a function one Blocks can use, where the project has types built from them.
 */
internal val LocalKotlinWordMaker = staticCompositionLocalOf<KotlinWordMaker?> { null }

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
    codeFiles: CodeFiles,
    rootDirectory: File,
    selection: SelectionController,
): Array<ProvidedValue<*>> = arrayOf(
    LocalComposableOpener provides rememberComposableOpener(resources, rootDirectory, blockTypes?.codeLocation, selection),
    LocalKotlinCodeOpener provides rememberKotlinCodeOpener(codeFiles, selection),
    LocalKotlinWords provides blockTypes?.words?.collectAsState()?.value.orEmpty(),
    LocalKotlinWordMaker provides remember(blockTypes) { blockTypes?.let(::kotlinWordMaker) },
    LocalKotlinWordHistory provides (blockTypes?.wordHistory?.collectAsState()?.value ?: KotlinWordHistory()),
)

private fun kotlinWordMaker(blockTypes: BlockTypes) = object : KotlinWordMaker {
    override fun canHaveWords(path: String) = blockTypes.codeLocation?.let { path.endsWith(".kt") && path.startsWith("${it.sourceDirectory}/") && !it.isGenerated(path) } == true

    override suspend fun wordsWith(path: String, text: String) = try {
        blockTypes.wordsWith(path, text)
    } catch (_: IOException) {
        null
    }
}

/**
 * What opens the Kotlin of the project whose files are [codeFiles] through [selection], looking for the line off the main thread.
 */
@Composable
private fun rememberKotlinCodeOpener(codeFiles: CodeFiles, selection: SelectionController): KotlinCodeOpener {
    val scope = rememberCoroutineScope()
    return remember(codeFiles, selection) {
        KotlinCodeOpener { path, lineIn ->
            scope.launch {
                val line = withContext(Dispatchers.IO) { (codeFiles.read(path) as? CodeFile.Text)?.let { lineIn(it.text) } }
                selection.openCode(path, line)
            }
        }
    }
}
