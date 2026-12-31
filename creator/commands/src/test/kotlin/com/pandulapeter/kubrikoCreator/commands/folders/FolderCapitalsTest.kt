/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.folders

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.code.CreateFile
import com.pandulapeter.kubrikoCreator.commands.code.RenameFile
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.AddResource
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.resources.newResourcePathsOf
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DuplicateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.AddDocumentToScreenplay
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreateDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.MoveDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Nothing new is put in a folder named like one that is there but for its capitals, whichever kind it is.
 */
class FolderCapitalsTest {
    private val root = testDirectory()

    private fun write(path: String, text: String = "") = File(root, path).apply { parentFile.mkdirs() }.writeText(text)

    private fun TestScope.context(documents: List<String> = emptyList()) = commandContext(
        ActorTypeDefinition(name = "Bat", folder = "foes"),
        ActorTypeDefinition(name = "Wall"),
        rootDirectory = root,
        spriteFiles = SpriteFiles(emptyMap()),
        audioFiles = AudioFiles(sounds = listOf("files/Sounds/hit.wav")),
        resources = ResourceScanner.scan(root),
        documents = documents,
    ).apply {
        scenes.refresh()
        screenplay.refresh()
    }

    private fun <I> CommandContext.rejection(command: WriteCommand<I>, input: I) = Invocation(command, input).validate(this)

    private fun taken(folder: String) = Rejection(CommandProblem.FOLDER_EXISTS, folder)

    @Test
    fun aTypeGoesOnlyToAFolderThatIsThere() = runTest {
        val context = context()
        assertEquals(LookupProblem.FOLDER_MISSING_SIMILAR, context.rejection(MoveToFolder, MoveToFolder.Input("Wall", "Foes"))?.reason)
        assertEquals(CommandProblem.FOLDER_EXISTS, context.rejection(CreateFolder, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "Foes"))?.reason)
        assertEquals(null, context.rejection(MoveToFolder, MoveToFolder.Input("Wall", "foes")))
    }

    @Test
    fun aNewTypeGoesToTheFolderThatIsThere() = runTest {
        val context = context()
        CreateFolder.apply(context, CreateFolder.Input(FolderGroup.MANAGER_TYPES, "rules"))
        assertEquals(taken("foes"), context.rejection(CreateActorType, ActorTypeDefinition("Cat", folder = "Foes")))
        assertEquals(taken("rules"), context.rejection(CreateManagerType, ManagerTypeDefinition("Score", folder = "Rules")))
        assertEquals(null, context.rejection(CreateActorType, ActorTypeDefinition("Cat", folder = "foes")))
        assertEquals(null, context.rejection(CreateManagerType, ManagerTypeDefinition("Score", folder = "rules")))
    }

    @Test
    fun aSceneGoesToTheFolderThatIsThere() = runTest {
        write("$FILES/scenes/levels/cave/1.json", "[]")
        write("$FILES/scenes/main.json", "[]")
        val context = context()
        assertEquals(taken("levels"), context.rejection(CreateScene, CreateScene.Input("Levels/2")))
        assertEquals(taken("levels/cave"), context.rejection(CreateScene, CreateScene.Input("levels/Cave/deep/2")))
        assertEquals(taken("levels"), context.rejection(RenameScene, RenameScene.Input("main", "LEVELS/2")))
        assertEquals(taken("levels"), context.rejection(DuplicateScene, DuplicateScene.Input("main", "LEVELS/2")))
        listOf("levels/2", "levels/cave/2", "worlds/2", "2").forEach { assertEquals(null, context.rejection(CreateScene, CreateScene.Input(it)), it) }
    }

    @Test
    fun aPageGoesToTheFolderThatIsThere() = runTest {
        write("screenplay/people/hero.md", "# Hero\n")
        write("notes.md", "# Notes\n")
        val context = context(documents = listOf("notes.md"))
        assertEquals(taken("people"), context.rejection(CreatePage, CreatePage.Input("People/villain", "")))
        assertEquals(taken("people"), context.rejection(MovePage, MovePage.Input("people/hero", "People/hero")))
        assertEquals(taken("people"), context.rejection(AddDocumentToScreenplay, AddDocumentToScreenplay.Input("notes.md", "People/notes")))
        assertEquals(null, context.rejection(CreatePage, CreatePage.Input("people/villain", "")))
    }

    @Test
    fun aDocumentAndAnyOtherFileGoToTheFolderThatIsThere() = runTest {
        write("docs/data/numbers.txt", "1")
        write("notes.md", "# Notes\n")
        write("plan.txt", "2")
        val context = context(documents = listOf("notes.md"))
        assertEquals(taken("docs"), context.rejection(CreateDocument, CreateDocument.Input("Docs/combat.md", "")))
        assertEquals(taken("docs/data"), context.rejection(MoveDocument, MoveDocument.Input("notes.md", "docs/Data/notes.md")))
        assertEquals(taken("docs"), context.rejection(CreateFile, CreateFile.Input("Docs/combat.txt", "")))
        assertEquals(taken("docs"), context.rejection(RenameFile, RenameFile.Input("plan.txt", "Docs/plan.txt")))
        assertEquals(null, context.rejection(CreateDocument, CreateDocument.Input("docs/combat.md", "")))
        assertEquals(null, context.rejection(CreateFile, CreateFile.Input("docs/data/combat.txt", "")))
    }

    @Test
    fun aFolderNoDocumentOrOtherFileIsKnownInIsThereToo() = runTest {
        write("screenplay/hero.md", "# Hero\n")
        File(root, "empty").mkdirs()
        val context = context()
        assertEquals(taken("screenplay"), CreateDocument.apply(context, CreateDocument.Input("Screenplay/notes.md", "")).failure)
        assertEquals(taken("empty"), CreateDocument.apply(context, CreateDocument.Input("Empty/notes.md", "")).failure)
        assertEquals(null, CreateDocument.apply(context, CreateDocument.Input("notes.md", "")).failure)
        assertEquals(taken("empty"), MoveDocument.apply(context, MoveDocument.Input("notes.md", "Empty/notes.md")).failure)
        assertEquals(null, CreateFile.apply(context, CreateFile.Input("lists/first.txt", "")).failure)
        assertEquals(taken("lists"), CreateFile.apply(context, CreateFile.Input("Lists/second.txt", "")).failure)
        assertEquals(taken("empty"), RenameFile.apply(context, RenameFile.Input("lists/first.txt", "Empty/first.txt")).failure)
        assertEquals(null, CreateFile.apply(context, CreateFile.Input("lists/second.txt", "")).failure)
    }

    /**
     * Nothing tells of an empty folder made outside Kubriko Creator, so validating accepts what applying refuses.
     */
    @Test
    fun aSceneAPageAndASoundFindAFolderMadeOutsideSinceTheLastScan() = runTest {
        write("$FILES/scenes/main.json", "[]")
        write("$FILES/music/hit.wav", "RIFF....WAVE")
        write("screenplay/hero.md", "# Hero\n")
        write("notes.md", "# Notes\n")
        val context = context(documents = listOf("notes.md"))
        context.audioFolders.refresh()
        listOf("$FILES/scenes/Levels/Cave", "$FILES/Sounds", "screenplay/People").forEach { File(root, it).mkdirs() }
        val source = File(root, "$FILES/music/hit.wav").path
        suspend fun <I> assertRefused(folder: String, command: WriteCommand<I>, input: I) {
            assertEquals(null, context.rejection(command, input), "${command.name} was refused before it looked on the disk.")
            assertEquals(taken(folder), command.apply(context, input).failure, command.name)
        }
        assertRefused("Levels", CreateScene, CreateScene.Input("levels/1"))
        assertRefused("Sounds", AddResource, AddResource.Input(source, "files/sounds/hit.wav"))
        assertRefused("People", CreatePage, CreatePage.Input("people/villain", ""))
        File(root, "$FILES/scenes/Worlds").mkdirs()
        assertRefused("Worlds", RenameScene, RenameScene.Input("main", "worlds/main"))
        File(root, "$FILES/scenes/Realms").mkdirs()
        assertRefused("Realms", DuplicateScene, DuplicateScene.Input("main", "realms/main"))
        File(root, "screenplay/Places").mkdirs()
        assertRefused("Places", MovePage, MovePage.Input("hero", "places/hero"))
        File(root, "screenplay/Plans").mkdirs()
        assertRefused("Plans", AddDocumentToScreenplay, AddDocumentToScreenplay.Input("notes.md", "plans/notes"))
        File(root, "$FILES/Effects").mkdirs()
        assertRefused("Effects", RenameResource, RenameResource.Input("files/music/hit.wav", "files/effects/hit.wav"))
        File(root, "$FILES/scenes/Deserts").mkdirs()
        assertRefused("deserts", CreateFolder, CreateFolder.Input(FolderGroup.SCENES, "deserts"))
        assertEquals(null, CreateScene.apply(context, CreateScene.Input("Levels/Cave/1")).failure)
        assertEquals(null, CreateScene.restore(context, CreateScene.Input("levels/2")).failure)
    }

    @Test
    fun aSoundGoesToTheFolderThatIsThereAndOneAddedByItsNameTakesItsSpelling() = runTest {
        write("$FILES/Sounds/hit.wav")
        val context = context()
        assertEquals(taken("Sounds"), context.rejection(AddResource, AddResource.Input("boom.wav", "files/sounds/boom.wav")))
        assertEquals(taken("Sounds"), context.rejection(RenameResource, RenameResource.Input("files/Sounds/hit.wav", "files/sounds/boom.wav")))
        assertEquals(null, context.rejection(AddResource, AddResource.Input("boom.wav", "files/Sounds/boom.wav")))
        assertEquals(listOf("files/Sounds/boom.wav", "files/Sounds/hit-2.wav", "files/music/theme.mp3"), context.newResourcePathsOf(listOf("boom.wav", "hit.wav", "theme.mp3")))
    }

    @Test
    fun theFolderMadeForASoundIsThereBeforeTheNextScan() = runTest {
        write("$FILES/Sounds/hit.wav")
        write("added/boom.wav", "RIFF\u0000\u0000\u0000\u0000WAVEfmt ")
        val context = context().apply { refreshKeptFiles() }
        assertEquals(null, AddResource.apply(context, AddResource.Input(File(root, "added/boom.wav").path, "files/foes/boom.wav")).failure)
        assertEquals(taken("Foes"), context.rejection(CreateFolder, CreateFolder.Input(FolderGroup.SOUNDS, "Foes")))
        assertEquals(null, RenameResource.apply(context, RenameResource.Input("files/foes/boom.wav", "files/bosses/boom.wav")).failure)
        assertEquals(taken("Bosses"), context.rejection(CreateFolder, CreateFolder.Input(FolderGroup.SOUNDS, "Bosses")))
    }

    private companion object {
        const val FILES = "src/commonMain/composeResources/files"
    }
}
