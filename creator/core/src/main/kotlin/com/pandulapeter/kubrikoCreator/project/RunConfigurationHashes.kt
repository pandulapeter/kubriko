/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import java.io.File
import java.io.IOException

/**
 * What IntelliJ's run configurations hold that are in its own folder, which a [FileCheckpoint] otherwise leaves out: a build may
 * run with what one of them passes to it.
 */
internal object RunConfigurationHashes {
    private const val WORKSPACE_FILE = ".idea/workspace.xml"
    private const val SHARED_FOLDER = ".idea/runConfigurations"
    private const val ATTRIBUTES = """(?:\s+[\w.:-]+\s*=\s*(?:"[^"]*"|'[^']*'))*+"""
    private val configuration = Regex("""<configuration\b($ATTRIBUTES)\s*(?:/>|>[\s\S]*?</configuration\s*>)""")
    private val attribute = Regex("""([\w.:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")

    /**
     * The hash of what each of the files holds of them, by its path from [rootDirectory], or an empty text where it can't be read.
     * IntelliJ writes the rest of its workspace whenever it likes, and makes a configuration by itself for a click beside the
     * code, so neither counts. Reads the disk.
     */
    fun of(rootDirectory: File): Map<String, String> = buildMap {
        val shared = File(rootDirectory, SHARED_FOLDER).listFiles { file -> file.isFile && file.extension.equals("xml", ignoreCase = true) }.orEmpty()
        shared.forEach { put("$SHARED_FOLDER/${it.name}", hashOf(it) { text -> text }) }
        val workspace = File(rootDirectory, WORKSPACE_FILE)
        if (workspace.isFile) put(WORKSPACE_FILE, hashOf(workspace, ::keptIn))
    }

    private fun hashOf(file: File, contentOf: (String) -> String) = try {
        contentHashOf(contentOf(file.readText()).encodeToByteArray())
    } catch (_: IOException) {
        ""
    }

    /**
     * The configurations in the workspace holding [text] that the user keeps, whatever order they are in, or all of [text] where
     * one can't be told from the rest.
     */
    private fun keptIn(text: String): String {
        // What isn't an element may hide where one begins or ends.
        if ("<!" in text || text.indexOf("<?", startIndex = 1) >= 0) return text
        val found = configuration.findAll(text).toList()
        if ("<configuration" in configuration.replace(text, "")) return text
        return found.filterNot { match -> attribute.findAll(match.groupValues[1]).any { it.groupValues[1] in ownKinds && "true" in it.groupValues.drop(2) } }.map { it.value }.sorted().joinToString("\n")
    }

    /**
     * The attributes marking the configurations IntelliJ made by itself.
     */
    private val ownKinds = setOf("default", "temporary")
}
