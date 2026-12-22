/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(EditorMutation::class, ExperimentalCoroutinesApi::class)

package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.foundation.CreatorConfiguration
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles
import com.pandulapeter.kubrikoCreator.template.NewProjectRequest
import com.pandulapeter.kubrikoCreator.template.ProjectGenerator
import com.pandulapeter.kubrikoCreator.template.ProjectTemplate
import com.pandulapeter.kubrikoCreator.template.WrapperInstaller
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File

/**
 * The project of [VillageFixture], made as a user makes one: an empty project from the template, then the commands Kubriko
 * Creator's own screens apply. `:creator:fixture-village` compiles its code, which `:creator:scene-runtime`'s tests play.
 */
public object VillageProject {
    const val PACKAGE_NAME = "com.example.village"

    /**
     * Writes the project into a new folder in the one given, emptied first, for the Gradle module that compiles it.
     */
    @JvmStatic
    fun main(arguments: Array<String>) {
        val parentDirectory = File(arguments.single())
        parentDirectory.deleteRecursively()
        create(parentDirectory, wrapperInstaller = { _, _, _ -> })
    }

    /**
     * Creates the project in a folder of [parentDirectory], built against [configuration]'s Kubriko.
     *
     * @param wrapperInstaller Gradle's by default; a project created without one can't be built on its own.
     * @return The project's folder.
     */
    fun create(parentDirectory: File, configuration: CreatorConfiguration = CreatorConfiguration.load(), wrapperInstaller: WrapperInstaller? = null): File {
        val generator = if (wrapperInstaller == null) ProjectGenerator(configuration) else ProjectGenerator(configuration, wrapperInstaller = wrapperInstaller)
        val directory = generator.create(
            NewProjectRequest(name = "Village", packageName = PACKAGE_NAME, parentDirectory = parentDirectory, template = ProjectTemplate.BLANK, isUnderVersionControl = false),
        )
        runTest { build(directory) }
        KubrikoBuildFiles(directory, configuration.kubrikoVersion, configuration.useMavenLocal).sync()
        return directory
    }

    /**
     * Applies [VillageFixture.changes] to the empty project in [directory].
     *
     * @return What applied them, whose history can take them back.
     */
    suspend fun TestScope.build(directory: File): CommandExecutor {
        val store = checkNotNull(BlockTypeStore.open(directory)) { "The template has no .kubriko/project.json." }
        val blockTypes = blockTypesController(repository = store)
        val executor = CommandExecutor(commandContext(blockTypes = blockTypes, rootDirectory = directory), testScope(), onRejected = { error("A change failed: $it") })
        VillageFixture.changes().forEach { change ->
            executor.dispatchIfValid(change)?.let { error("${change.command.name} was rejected: $it") }
        }
        check(blockTypes.awaitWrites()) { "Not every type was written." }
        return executor
    }
}
