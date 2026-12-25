/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import java.io.File

/**
 * Writes a fixture project and generates its code, for the Gradle modules that compile it (`creator/fixture-<fixture>`):
 * `<fixture> <directory>`, the directory emptied first. The fixtures are `every-block` ([EveryBlockProject]) and `playable`
 * ([PlayableProject]).
 */
object FixtureProjectWriter {

    @JvmStatic
    fun main(arguments: Array<String>) {
        require(arguments.size == 2) { "Expected a fixture and a directory, got ${arguments.toList()}." }
        val (fixture, path) = arguments
        val directory = File(path).apply {
            deleteRecursively()
            mkdirs()
        }
        when (fixture) {
            EVERY_BLOCK -> EveryBlockProject.create(directory)
            PLAYABLE -> PlayableProject.create(directory)
            else -> throw IllegalArgumentException("There is no fixture called $fixture.")
        }
    }

    /**
     * Makes [directory] a project whose game is in [packageName], and opens it.
     */
    fun openProject(directory: File, packageName: String): BlockTypeStore {
        File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "$packageName" }""")
        return checkNotNull(BlockTypeStore.open(directory)) { "No project in ${directory.absolutePath}." }
    }

    /**
     * Generates the code of the project of [store], which generates none while one of its files can't be read.
     */
    fun generate(store: BlockTypeStore) {
        val unreadable = store.load().unreadableFiles
        check(unreadable.isEmpty()) { "The fixture can't be read back: $unreadable" }
        store.regenerateAll()
    }

    const val EVERY_BLOCK = "every-block"
    const val PLAYABLE = "playable"
}
