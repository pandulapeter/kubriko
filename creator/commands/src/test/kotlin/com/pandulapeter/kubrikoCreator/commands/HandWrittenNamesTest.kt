/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.FontFiles
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.EditCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RemoveCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.SetCustomEventDetails
import com.pandulapeter.kubrikoCreator.commands.folders.CreateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.DeleteFolder
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.MoveFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RelocateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.commands.folders.foldersOf
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.DeleteResource
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.AddDocumentToScreenplay
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeleteDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeletePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.MoveDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePageToDocument
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * A project whose every name was given outside Kubriko Creator, in a way it wouldn't: each thing can be renamed, moved, and
 * deleted, and undoing that brings its name back, its files byte for byte.
 */
@OptIn(EditorMutation::class)
class HandWrittenNamesTest {

    private fun TestScope.project(): CommandContext {
        val root = testDirectory()
        val resources = File(root, "src/commonMain/composeResources")
        fun written(file: File) = file.apply { parentFile.mkdirs() }.also { it.writeText(it.name) }
        listOf(SPRITE, FONT, SOUND, MUSIC).forEach { written(File(resources, it)) }
        listOf("screenplay/$PAGE.md", DOCUMENT).forEach { written(File(root, it)) }
        fun audio(extension: String) = File(resources, "files").walkTopDown().filter { it.extension == extension }.map { it.relativeTo(resources).invariantSeparatorsPath }.sorted().toList()
        return commandContext(
            blockTypes = blockTypesController(
                repository = FakeBlockTypeRepository(listOf(ActorTypeDefinition("EnemyBase", folder = INNER), ManagerTypeDefinition("GameBase", folder = INNER))),
            ),
            rootDirectory = root,
            scannedAudioFiles = { AudioFiles(sounds = audio("wav"), music = audio("mp3")) },
            spriteFiles = SpriteFiles(mapOf(SPRITE to File(resources, SPRITE))),
            fontFiles = FontFiles(mapOf(FONT to File(resources, FONT))),
            documents = listOf(DOCUMENT),
        ).also { context ->
            context.scenes.write(SCENE, listOf(SceneActorEntry("EnemyBase", "{}", "a")))
            context.scenes.descriptions.set(SCENE, "The first one.")
            context.spriteFolders.move("ship (1)", INNER)
            context.fontFolders.move("pixel (1)", INNER)
            context.screenplay.refresh()
            context.blockTypes!!.putCustomEvent(CustomEventDefinition("CollisionWithWall", parameters = listOf(PropertyDefinition.Number("class"))))
            context.blockTypes.putCustomEvent(CustomEventDefinition("EnemyBase", folder = INNER))
        }
    }

    private fun CommandContext.snapshot(): Map<String, Any?> = mapOf(
        "types" to blockTypes!!.types.value,
        "custom Events" to blockTypes.customEvents.value,
        "folders" to FolderGroup.entries.associateWith { foldersOf(it) },
    ) + project.rootDirectory.walkTopDown().filter { it.isFile }.associate { it.relativeTo(project.rootDirectory).invariantSeparatorsPath to it.readText() }

    @Test
    fun whatIsNamedOutsideCreatorIsRenamedMovedAndDeletedAndGetsItsNameBack() = runTest {
        val invocations = listOf<Invocation<*>>(
            Invocation(RenameActorType, RenameActorType.Input("EnemyBase", "Enemy")),
            Invocation(DeleteActorType, DeleteActorType.Input("EnemyBase")),
            Invocation(RenameManagerType, RenameManagerType.Input("GameBase", "Game")),
            Invocation(DeleteManagerType, DeleteManagerType.Input("GameBase")),
            Invocation(RenameScene, RenameScene.Input(SCENE, "plain")),
            Invocation(DeleteScene, DeleteScene.Input(SCENE)),
            Invocation(MovePage, MovePage.Input(PAGE, "plain")),
            Invocation(DeletePage, DeletePage.Input(PAGE)),
            Invocation(MovePageToDocument, MovePageToDocument.Input(PAGE, "docs/plain.md")),
            Invocation(MoveDocument, MoveDocument.Input(DOCUMENT, "docs/plain.md")),
            Invocation(DeleteDocument, DeleteDocument.Input(DOCUMENT)),
            Invocation(AddDocumentToScreenplay, AddDocumentToScreenplay.Input(DOCUMENT, "plain")),
            Invocation(RenameResource, RenameResource.Input(SPRITE, "drawable/ship.png")),
            Invocation(RenameResource, RenameResource.Input(FONT, "font/pixel.ttf")),
            Invocation(RenameResource, RenameResource.Input(SOUND, "files/sounds/hit.wav")),
            Invocation(RenameResource, RenameResource.Input(MUSIC, "files/music/theme.mp3")),
        ) + listOf(SPRITE, FONT, SOUND, MUSIC).map { Invocation(DeleteResource, DeleteResource.Input(it)) }
        invocations.forEach { invocation -> project().run { assertRoundTrip<Any?>(invocation) { snapshot() } } }
    }

    @Test
    fun aCustomEventNamedOutsideCreatorIsChangedAndDeletedAndGetsItsNameBack() = runTest {
        assertEquals(Rejection(NameProblem.CUSTOM_EVENT_RESERVED), CreateCustomEvent.validate(project(), CreateCustomEvent.Input("CollisionWithFloor")))
        listOf("CollisionWithWall", "EnemyBase").flatMap { name ->
            listOf<Invocation<*>>(
                Invocation(RenameCustomEvent, RenameCustomEvent.Input(name, "Alarm")),
                Invocation(DeleteCustomEvent, DeleteCustomEvent.Input(name)),
                Invocation(SetCustomEventDetails, SetCustomEventDetails.Input(name, description = "Rings.")),
            )
        }.plus(
            listOf<Invocation<*>>(
                Invocation(EditCustomEventParameter, EditCustomEventParameter.Input("CollisionWithWall", "class", PropertyDefinition.Number("power"))),
                Invocation(RemoveCustomEventParameter, RemoveCustomEventParameter.Input("CollisionWithWall", "class")),
            ),
        ).forEach { invocation -> project().run { assertRoundTrip<Any?>(invocation) { snapshot() } } }
    }

    @Test
    fun aFolderNamedOutsideCreatorIsRenamedMovedAndDeletedAndGetsItsNameBack() = runTest {
        FolderGroup.entries.forEach { group ->
            val folder = if (group == FolderGroup.MUSIC) "Odd (two)" else "Odd (one)"
            assertNotNull(CreateFolder.validate(project(), CreateFolder.Input(group, "Odd (three)")), "$group")
            listOf<Invocation<*>>(
                Invocation(RenameFolder, RenameFolder.Input(group, folder, "plain")),
                Invocation(MoveFolder, MoveFolder.Input(group, "$folder/inner", "")),
                Invocation(RelocateFolder, RelocateFolder.Input(group, "$folder/inner", "plain")),
                Invocation(DeleteFolder, DeleteFolder.Input(group, folder)),
            ).forEach { invocation -> project().run { assertRoundTrip<Any?>(invocation) { snapshot() } } }
        }
    }

    private companion object {
        const val INNER = "Odd (one)/inner"
        const val SPRITE = "drawable/ship (1).png"
        const val FONT = "font/pixel (1).ttf"
        const val SOUND = "files/$INNER/hit (1).wav"
        const val MUSIC = "files/Odd (two)/inner/theme (1).mp3"
        const val SCENE = "$INNER/a (b)"
        const val PAGE = "$INNER/a (b)"
        const val DOCUMENT = "Odd (one)/notes (b).md"
    }
}
