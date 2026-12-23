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

import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.project.FileStamp
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * The Kotlin files of the project in [rootDirectory] outside what Kubriko Creator generates, which it never rewrites, only
 * names. A file whose size and time are as when it was last read isn't read again, since the health check looks through
 * all of them at every pause in editing.
 */
internal class HandWrittenKotlin(
    private val rootDirectory: File,
) {
    private class ReadFile(val stamp: FileStamp, val isSettled: Boolean, val text: String)

    private var lastRead = emptyMap<String, ReadFile>()

    /**
     * The text of each hand-written Kotlin file, by its path from the project's root, leaving out one that can't be read.
     */
    @Synchronized
    fun read(): Map<String, String> {
        val now = System.currentTimeMillis()
        lastRead = ProjectTree.walk(rootDirectory, skipped = creatorDirectories)
            .filter { it.isFile && it.extension == "kt" }
            .mapNotNull { file ->
                val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
                val stamp = FileStamp.of(file)
                val read = lastRead[path]?.takeIf { it.isSettled && it.stamp == stamp } ?: try {
                    ReadFile(stamp, isSettled = now - stamp.lastModified > SETTLING_MILLISECONDS, file.readText())
                } catch (_: IOException) {
                    null
                }
                read?.let { path to it }
            }
            .toMap()
        return lastRead.mapValues { it.value.text }
    }

    private companion object {
        val creatorDirectories = setOf(".kubriko", "generated")

        /**
         * How long after a file was last changed its time still can't tell a second change of the same length apart.
         */
        const val SETTLING_MILLISECONDS = 2_000L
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
    val directory = blockTypes.codeLocation?.directoryOf(ActorTypeCodeGenerator.GENERATED_PACKAGE) ?: return emptyMap()
    return (blockTypes.changedByHand.value + blockTypes.supportFilesChangedByHand.value).mapNotNull { name ->
        val path = "$directory/$name.kt"
        try {
            path to File(project.rootDirectory, path).readText()
        } catch (_: IOException) {
            null
        }
    }.toMap()
}
