/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.pandulapeter.kubrikoCreator.commands
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.FontFiles
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeRepository
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesListener
import com.pandulapeter.kubrikoCreator.actors.store.FailedWrite
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.git.GitController
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.scenes.HandWrittenActorTypes
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.template.GameTargets
import com.pandulapeter.kubrikoCreator.template.ProjectOptIn
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.FakeGitRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

public fun TestScope.testScope() = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))

public fun TestScope.blockTypesController(
    vararg definitions: BlockTypeDefinition,
    repository: BlockTypeRepository = FakeBlockTypeRepository(definitions.toList()),
    writeDelayInMilliseconds: Long = 0,
    ioDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
) = BlockTypesController(
    repository = repository,
    scope = testScope(),
    ioDispatcher = ioDispatcher,
    listener = object : BlockTypesListener {
        override fun onSaved(haveTypesChanged: Boolean) = Unit

        override fun onSaveFailed(failure: FailedWrite) = Unit
    },
    writeDelayInMilliseconds = writeDelayInMilliseconds,
)

public fun TestScope.gitController(repository: FakeGitRepository?, ioDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler)) = GitController(
    openRepository = { repository },
    createRepository = { FakeGitRepository() },
    generatedPath = null,
    scope = testScope(),
    ioDispatcher = ioDispatcher,
    report = {},
)

public fun TestScope.commandContext(
    vararg definitions: BlockTypeDefinition,
    blockTypes: BlockTypes? = blockTypesController(*definitions),
    git: GitController = gitController(repository = null),
    rootDirectory: File = testDirectory(),
    console: List<ConsoleEntry> = emptyList(),
    runner: ProjectRunner = FakeProjectRunner(),
    audioFiles: AudioFiles? = null,
    scannedAudioFiles: () -> AudioFiles? = { audioFiles },
    rescan: suspend () -> Unit = {},
    spriteFiles: SpriteFiles? = null,
    scannedSpriteFiles: () -> SpriteFiles? = { spriteFiles },
    fontFiles: FontFiles? = null,
    resources: Map<ResourceGroup, List<ProjectResource>>? = null,
    scannedResources: () -> Map<ResourceGroup, List<ProjectResource>>? = { resources },
    documents: List<String> = emptyList(),
    report: (ConsoleEntry) -> Unit = {},
    onProjectUpgraded: () -> Unit = {},
    projectUpgrade: () -> TemplateUpgrade = { TemplateUpgrade.UpToDate },
    targets: GameTargets? = null,
    optIn: ProjectOptIn? = null,
    rejectChanges: () -> Rejection? = { null },
    ioDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
    sceneWriteText: (File, String) -> Unit = { file, text -> file.writeTextAtomically(text) },
    sceneReadText: (File) -> String = { file -> file.readText() },
    sceneHomeDirectory: File? = null,
    sceneResources: () -> List<ProjectResource> = { emptyList() },
    handWrittenActorTypes: HandWrittenActorTypes = HandWrittenActorTypes.None,
    ownWrites: OwnWrites = OwnWrites(),
    myBlocks: MyBlocksLibrary = MyBlocksLibrary(File(testDirectory(), "blocks")),
) = CommandContext(
    project = CreatorProject(rootDirectory = rootDirectory, name = "game"),
    console = ProjectConsole(MutableStateFlow(ConsoleLines(entries = console)), report),
    blockTypes = blockTypes,
    git = git,
    scenes = SceneStore(rootDirectory, ownWrites = ownWrites, writeText = sceneWriteText, readText = sceneReadText, homeDirectory = sceneHomeDirectory, sceneResources = sceneResources),
    runner = runner,
    ioDispatcher = ioDispatcher,
    scannedFiles = ScannedFiles(audioFiles = scannedAudioFiles, spriteFiles = scannedSpriteFiles, fontFiles = { fontFiles }, resources = scannedResources, rescan = rescan),
    buildFiles = object : ProjectBuildFiles {
        override fun current() = projectUpgrade()

        override fun onUpgraded() = onProjectUpgraded()

        override val targets = targets

        override val optIn = optIn
    },
    rejectChanges = rejectChanges,
    handWrittenActorTypes = handWrittenActorTypes,
    myBlocks = myBlocks,
).also { it.documents.refresh(documents) }

/**
 * Checks that Creator knows of every file [change] changes in the project that it wrote it, so that the change isn't taken
 * for an agent's.
 */
public suspend fun <T> CommandContext.assertWritesAreItsOwn(change: suspend () -> T): T {
    val before = checkpoints.take()
    val result = change()
    val changed = before.changesUntil(checkpoints.take())
    assertNotEquals(emptyList(), changed, "Nothing changed.")
    val root = project.rootDirectory.absoluteFile
    val written = scenes.ownWrites.writersSince(before.ownWritesGeneration, root).keys
    assertEquals(emptyList(), changed.filter { it !in written || !scenes.ownWrites.isAsLastWritten(File(root, it)) })
    return result
}

/**
 * Applies [invocation], checks that its inverse reverts it and that the inverse of the inverse makes it again, and
 * returns what [snapshot] says after the change. As the last expression of a block that returns nothing it is called with
 * `<Any?>`, or the compiler takes [snapshot] for one that returns nothing either.
 */
public suspend fun <T> CommandContext.assertRoundTrip(invocation: Invocation<*>, snapshot: () -> T): T {
    val before = snapshot()
    assertNull(invocation.validate(this), "${invocation.command.name} was rejected.")
    val inverse = assertNotNull(invocation.apply(this).inverse).copy(isRestoring = true)
    val after = snapshot()
    assertNotEquals(before, after, "${invocation.command.name} changed nothing.")
    assertNull(inverse.validate(this), "The inverse of ${invocation.command.name} was rejected.")
    val reapply = assertNotNull(inverse.apply(this).inverse).copy(isRestoring = true)
    assertEquals(before, snapshot(), "The inverse of ${invocation.command.name} didn't revert it.")
    assertNull(reapply.validate(this))
    reapply.apply(this)
    assertEquals(after, snapshot(), "The inverse of the inverse of ${invocation.command.name} didn't make the change again.")
    return after
}
