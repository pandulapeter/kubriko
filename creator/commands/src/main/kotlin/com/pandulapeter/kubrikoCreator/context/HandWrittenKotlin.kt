/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * The Kotlin files of the project in [rootDirectory] outside what Kubriko Creator generates, which it never rewrites, only
 * names.
 */
internal class HandWrittenKotlin(
    private val rootDirectory: File,
) {
    private val texts = KnownTexts(rootDirectory) { path ->
        try {
            File(rootDirectory, path).readText()
        } catch (_: IOException) {
            null
        }
    }

    /**
     * The text of each hand-written Kotlin file, by its path from the project's root, leaving out one that can't be read.
     */
    fun read(): Map<String, String> = texts.read(
        ProjectTree.walk(rootDirectory, skipped = creatorDirectories)
            .filter { it.isFile && it.extension == "kt" }
            .map { it.relativeTo(rootDirectory).invariantSeparatorsPath }
            .toList(),
    )

    private companion object {
        val creatorDirectories = setOf(".kubriko", "generated")
    }
}

/**
 * The project's hand-written Kotlin ([HandWrittenKotlin.read]), or what [withKotlinFilesHeld] holds. Reads the disk.
 */
internal fun CommandContext.handWrittenKotlin(): Map<String, String> = heldKotlinFiles ?: handWrittenKotlinFiles.read()

/**
 * Runs [block], which rewrites none of the hand-written Kotlin, with that read once for all of it.
 */
internal suspend fun <T> CommandContext.withKotlinFilesHeld(block: suspend () -> T): T {
    if (heldKotlinFiles != null) return block()
    heldKotlinFiles = withContext(ioDispatcher) { handWrittenKotlinFiles.read() }
    try {
        return block()
    } finally {
        heldKotlinFiles = null
    }
}

/**
 * The text of each generated file that was changed by hand (a type's, or one every project has), which Kubriko Creator
 * leaves as it is, by its path from the project's root. Reads the disk.
 */
internal fun CommandContext.generatedKotlinChangedByHand(): Map<String, String> {
    val blockTypes = blockTypes ?: return emptyMap()
    val location = blockTypes.codeLocation ?: return emptyMap()
    return (blockTypes.changedByHand.value + blockTypes.supportFilesChangedByHand.value - GeneratedNames.TEXTS).mapNotNull { name ->
        val path = location.generatedPathOf(name)
        try {
            path to File(project.rootDirectory, path).readText()
        } catch (_: IOException) {
            null
        }
    }.toMap()
}
