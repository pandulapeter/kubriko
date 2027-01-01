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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.RestoreType
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.SetCustomEventDetails
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.AddResource
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FolderCommandsTest {
    private val bat = ActorTypeDefinition(name = "Bat", folder = "enemies/flying")
    private val wall = ActorTypeDefinition(name = "Wall")
    private val game = ManagerTypeDefinition(name = "Game")

    private fun <I> CommandContext.rejection(command: WriteCommand<I>, input: I) = command.validate(this, input)

    private fun CommandContext.actorFolders() = blockTypes!!.folders.value[BlockTypeKind.ACTOR].orEmpty()

    @Test
    fun foldersComeFromTheTypesInThemAndFromDisk() = runTest {
        val repository = FakeBlockTypeRepository(listOf(bat, wall, game)).apply { folders[BlockTypeKind.MANAGER] = mutableSetOf("rules") }
        val context = commandContext(blockTypes = blockTypesController(repository = repository))
        assertEquals(setOf("enemies", "enemies/flying"), context.actorFolders())
        assertEquals(setOf("rules"), context.blockTypes!!.folders.value[BlockTypeKind.MANAGER])
    }

    @Test
    fun foldersAreCreatedAndDeleted() = runTest {
        val context = commandContext(bat, wall, game)
        val created = context.assertRoundTrip(Invocation(CreateFolder, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "enemies/walking"))) { context.actorFolders() }
        assertEquals(setOf("enemies", "enemies/flying", "enemies/walking"), created)
        assertEquals(Rejection(CommandProblem.FOLDER_EXISTS, "Enemies"), context.rejection(CreateFolder, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "Enemies")))
        assertEquals(Rejection(LookupProblem.FOLDER_MISSING, "props"), context.rejection(CreateFolder, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "props/walls")))
        assertEquals(Rejection(NameProblem.PATH_PART_EMPTY), context.rejection(CreateFolder, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "a//b")))
        assertEquals(Rejection(CommandProblem.FOLDER_NOT_EMPTY, "enemies"), context.rejection(DeleteFolder, DeleteFolder.Input(FolderGroup.ACTOR_TYPES, "enemies", keepsContents = true)))
        assertEquals(Rejection(CommandProblem.FOLDER_TOP), context.rejection(DeleteFolder, DeleteFolder.Input(FolderGroup.ACTOR_TYPES, "")))
        assertEquals(setOf("enemies", "enemies/flying"), context.assertRoundTrip(Invocation(DeleteFolder, DeleteFolder.Input(FolderGroup.ACTOR_TYPES, "enemies/walking"))) { context.actorFolders() })
        assertEquals(Rejection(CommandProblem.NO_ACTOR_TYPES), commandContext(blockTypes = null).rejection(CreateFolder, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "x")))
    }

    @Test
    fun typesMoveBetweenFoldersAndFoldersAreRenamedWithEverythingInThem() = runTest {
        val context = commandContext(bat, wall, game)
        assertEquals("enemies", context.assertRoundTrip(Invocation(MoveToFolder, MoveToFolder.Input("Wall", "enemies"))) { context.blockTypes!!["Wall"]!!.folder })
        assertEquals(Rejection(LookupProblem.FOLDER_MISSING, "rules"), context.rejection(MoveToFolder, MoveToFolder.Input("Game", "rules")))
        val renamed = context.assertRoundTrip(Invocation(RenameFolder, RenameFolder.Input(FolderGroup.ACTOR_TYPES, "enemies", "monsters"))) {
            context.actorFolders() to context.blockTypes!!.types.value.map { it.name to it.folder }
        }
        assertEquals(setOf("monsters", "monsters/flying"), renamed.first)
        assertEquals(listOf("Bat" to "monsters/flying", "Game" to "", "Wall" to "monsters"), renamed.second)
        assertEquals(Rejection(NameProblem.FOLDER_CHARACTERS), context.rejection(RenameFolder, RenameFolder.Input(FolderGroup.ACTOR_TYPES, "monsters", "a/b")))
        assertEquals(Rejection(CommandProblem.FOLDER_TOP), context.rejection(RenameFolder, RenameFolder.Input(FolderGroup.ACTOR_TYPES, "", "monsters")))
        assertNull(context.rejection(MoveToFolder, MoveToFolder.Input("Bat", "")))
    }

    @Test
    fun undoingTheRenameOfAFolderOfScenesLeavesWhatNamedTheNewNameBeforeIt() = runTest {
        val user = ActorTypeDefinition(name = "User", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.GoToScene("new/one"), BlockDefinition.GoToScene("old/one")))))
        val context = commandContext(user)
        File(context.project.rootDirectory, "src/commonMain/composeResources/files/scenes/old/one.json").apply { parentFile.mkdirs() }.writeText("[]")
        File(context.project.rootDirectory, "build.gradle.kts").writeText("val gameFirstScene = providers.gradleProperty(\"game.firstScene\")\n")
        val properties = File(context.project.rootDirectory, "gradle.properties").apply { writeText("game.name=Game\ngame.firstScene=new/one\n") }
        context.scenes.refresh()
        fun scenesNamed() = context.blockTypes!!["User"]!!.events.single().blocks.map { ((it as BlockDefinition.GoToScene).scene as SceneValue.Fixed).name }
        val after = context.assertRoundTrip(Invocation(RenameFolder, RenameFolder.Input(FolderGroup.SCENES, "old", "new"))) { listOf(scenesNamed(), context.scenes.names(), properties.readText()) }
        assertEquals(listOf(listOf("new/one", "new/one"), listOf("new/one"), "game.name=Game\ngame.firstScene=new/one\n"), after)
    }

    /**
     * Nothing tells of an empty folder made outside Kubriko Creator, which only its maker may take away.
     */
    @Test
    fun emptyFoldersMadeOutsideSinceTheLastScanStayWhenWhatWasPutInThemIsUndoneAndMoveWithTheirParent() = runTest {
        val context = storedContext()
        val files = File(context.project.rootDirectory, "src/commonMain/composeResources/files").apply { mkdirs() }
        val sound = File(context.project.rootDirectory, "hit.wav").apply { writeText("RIFF....WAVE") }
        suspend fun check(group: FolderGroup, directory: File, top: String, adding: (folder: String) -> Invocation<*>) {
            suspend fun made() = directory.also { context.blockTypes!!.awaitWrites() }.walk().filter { it.isDirectory && it != directory }.map { it.relativeTo(directory).invariantSeparatorsPath }.filterTo(sortedSetOf()) { FolderPaths.isWithin(it, top) || FolderPaths.isWithin(it, "moved") }
            File(directory, "$top/kept").mkdirs()
            context.scenes.refresh()
            context.screenplay.refresh()
            context.refreshKeptFiles()
            context.blockTypes!!.reload()
            File(directory, "$top/outside").mkdirs()
            val undoing = checkNotNull(adding("$top/outside/made").apply(context).inverse).copy(isRestoring = true)
            assertEquals(setOf(top, "$top/kept", "$top/outside", "$top/outside/made"), made())
            assertNull(undoing.apply(context).failure)
            assertEquals(setOf(top, "$top/kept", "$top/outside"), made(), "Undone in $group.")
            val undoingBeside = checkNotNull(adding("$top/new/made").apply(context).inverse).copy(isRestoring = true)
            File(directory, "$top/new/theirs").mkdirs()
            assertNull(undoingBeside.apply(context).failure)
            assertEquals(setOf(top, "$top/kept", "$top/new", "$top/new/theirs", "$top/outside"), made(), "Undone beside another one in $group.")
            File(directory, "$top/late").mkdirs()
            val movingBack = checkNotNull(RenameFolder.apply(context, RenameFolder.Input(group, top, "moved")).inverse).copy(isRestoring = true)
            assertEquals(setOf("moved", "moved/kept", "moved/late", "moved/new", "moved/new/theirs", "moved/outside"), made(), "Moved in $group.")
            File(directory, "moved/later").mkdirs()
            assertNull(movingBack.apply(context).failure)
            val all = setOf(top, "$top/kept", "$top/late", "$top/later", "$top/new", "$top/new/theirs", "$top/outside")
            assertEquals(all, made(), "Moved back in $group.")
            File(directory, "$top/last").mkdirs()
            val undoingDelete = checkNotNull(DeleteFolder.apply(context, DeleteFolder.Input(group, top)).inverse).copy(isRestoring = true)
            assertEquals(emptySet<String>(), made())
            assertNull(undoingDelete.apply(context).failure)
            assertEquals(all + "$top/last", made(), "Back in $group.")
        }
        check(FolderGroup.SCENES, File(files, "scenes"), "levels") { Invocation(CreateScene, CreateScene.Input("$it/one")) }
        check(FolderGroup.PAGES, File(context.project.rootDirectory, "screenplay"), "people") { Invocation(CreatePage, CreatePage.Input("$it/hero", "")) }
        check(FolderGroup.SOUNDS, files, "sounds") { Invocation(AddResource, AddResource.Input(sound.path, "files/$it/hit.wav")) }
        check(FolderGroup.ACTOR_TYPES, File(context.project.rootDirectory, ".kubriko/actors"), "foes") { Invocation(CreateActorType, bat.copy(folder = it)) }
        check(FolderGroup.MANAGER_TYPES, File(context.project.rootDirectory, ".kubriko/managers"), "rules") { Invocation(CreateManagerType, game.copy(folder = it)) }
    }

    /**
     * A project on the disk, whose definitions are written there.
     */
    private fun TestScope.storedContext(writeDelayInMilliseconds: Long = 0): CommandContext {
        val root = testDirectory()
        File(root, BlockTypeStore.SETTINGS_FILE).apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        return commandContext(
            blockTypes = blockTypesController(repository = checkNotNull(BlockTypeStore.open(root)), writeDelayInMilliseconds = writeDelayInMilliseconds),
            rootDirectory = root,
        )
    }

    /**
     * Where the folders of each group are.
     */
    private fun CommandContext.directories(): Map<FolderGroup, File> {
        val definitions = File(project.rootDirectory, ".kubriko")
        val files = File(project.rootDirectory, "src/commonMain/composeResources/files")
        return mapOf(
            FolderGroup.SCENES to File(files, "scenes"),
            FolderGroup.PAGES to File(project.rootDirectory, "screenplay"),
            FolderGroup.SOUNDS to files,
            FolderGroup.MUSIC to files,
            FolderGroup.ACTOR_TYPES to File(definitions, "actors"),
            FolderGroup.MANAGER_TYPES to File(definitions, "managers"),
            FolderGroup.CUSTOM_EVENTS to File(definitions, "events"),
            FolderGroup.SPRITES to File(definitions, "sprites"),
            FolderGroup.FONTS to File(definitions, "fonts"),
        ).also { assertEquals(FolderGroup.entries.toSet(), it.keys) }
    }

    @Test
    fun whatASystemLeftInAnEmptyFolderGoesWithIt() = runTest {
        val context = storedContext()
        context.directories().forEach { (group, directory) ->
            listOf("empty", "empty/inner").forEach { assertNull(CreateFolder.apply(context, CreateFolder.Input(group, it)).failure) }
            context.blockTypes!!.awaitWrites()
            listOf("empty/.DS_Store", "empty/inner/Thumbs.db", "empty/inner/desktop.ini").forEach { File(directory, it).writeText("left") }
            assertNull(DeleteFolder.apply(context, DeleteFolder.Input(group, "empty", keepsContents = true)).failure)
            context.blockTypes.awaitWrites()
            assertFalse(File(directory, "empty").exists(), "$group")
            context.refreshFolders(group)
            assertFalse("empty" in context.foldersOf(group), "$group")
            assertNull(CreateFolder.apply(context, CreateFolder.Input(group, "empty")).failure, "$group")
            context.blockTypes.awaitWrites()
            listOf(".DS_Store", "theirs.txt").forEach { File(directory, "empty/$it").writeText("left") }
            DeleteFolder.apply(context, DeleteFolder.Input(group, "empty", keepsContents = true))
            context.blockTypes.awaitWrites()
            assertEquals(setOf(".DS_Store", "theirs.txt"), File(directory, "empty").list().orEmpty().toSet(), "$group")
            File(directory, "empty").deleteRecursively()
        }
    }

    @Test
    fun whatASystemLeavesInARenamedFolderSinceDoesntStopItsUndo() = runTest {
        val context = storedContext()
        CreatePage.apply(context, CreatePage.Input("levels/cave", "# Cave\n"))
        val pages = File(context.project.rootDirectory, "screenplay")
        File(pages, "levels/.DS_Store").writeText("left")
        val executor = CommandExecutor(context, testScope())
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(RenameFolder, RenameFolder.Input(FolderGroup.PAGES, "levels", "places"))))
        File(pages, "places/.DS_Store").writeText("left again")
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(listOf("levels/cave"), context.screenplay.scanNames())
        assertFalse(File(pages, "places").exists())
    }

    @Test
    fun anEmptyFolderGoesAndComesBackWithTheEmptyOnesInIt() = runTest {
        val context = storedContext()
        context.directories().forEach { (group, directory) ->
            suspend fun there() = directory.also { context.blockTypes!!.awaitWrites() }.walk().filter { it.isDirectory }.map { it.relativeTo(directory).invariantSeparatorsPath }.filterTo(sortedSetOf()) { FolderPaths.isWithin(it, "empty") }
            listOf("empty", "empty/inner").forEach { assertNull(CreateFolder.apply(context, CreateFolder.Input(group, it)).failure) }
            assertEquals(setOf("empty", "empty/inner"), there())
            File(directory, "empty/outside/deep").mkdirs()
            val all = there()
            val undoing = checkNotNull(DeleteFolder.apply(context, DeleteFolder.Input(group, "empty", keepsContents = true)).inverse).copy(isRestoring = true)
            assertEquals(emptySet<String>(), there(), "$group")
            val redoing = checkNotNull(undoing.apply(context).inverse).copy(isRestoring = true)
            assertEquals(all, there(), "Back in $group.")
            assertNull(redoing.apply(context).failure)
            assertEquals(emptySet<String>(), there(), "Deleted again in $group.")
            val undoingCreation = checkNotNull(CreateFolder.apply(context, CreateFolder.Input(group, "empty")).inverse).copy(isRestoring = true)
            assertEquals(setOf("empty"), there())
            File(directory, "empty/theirs").mkdirs()
            assertNull(undoingCreation.apply(context).failure)
            assertEquals(setOf("empty", "empty/theirs"), there(), "Someone else's folder in one whose creation is undone in $group.")
            assertNull(DeleteFolder.apply(context, DeleteFolder.Input(group, "empty", keepsContents = true)).failure)
        }
    }

    @Test
    fun aTypeFindsAFolderMadeOutsideSinceTheTypesWereRead() = runTest {
        val context = storedContext()
        val actors = File(context.project.rootDirectory, ".kubriko/actors")
        File(actors, "Foes").mkdirs()
        val taken = Rejection(CommandProblem.FOLDER_EXISTS, "Foes")
        assertNull(context.rejection(CreateActorType, bat.copy(folder = "foes")))
        assertEquals(taken, CreateActorType.apply(context, bat.copy(folder = "foes")).failure)
        File(actors, "Beasts").mkdirs()
        assertEquals(Rejection(CommandProblem.FOLDER_EXISTS, "Beasts"), CreateFolder.apply(context, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "Beasts")).failure)
        assertNull(RestoreType.apply(context, RestoreType.Input(bat.copy(folder = "foes"), wasNameTakenElsewhere = false)).failure)
    }

    @Test
    fun whatWasMadeInAFolderIsRedoneThoughOneInOtherCapitalsWasMadeOutsideMeanwhile() = runTest {
        val context = storedContext()
        val root = context.project.rootDirectory
        val files = "src/commonMain/composeResources/files"
        val sound = File(root, "hit.wav").apply { writeText("RIFF....WAVE") }
        val executor = CommandExecutor(context, backgroundScope)
        listOf(
            Triple(Invocation(CreatePage, CreatePage.Input("foes/bat", "# Bat\n")), "screenplay", "bat.md"),
            Triple(Invocation(CreateScene, CreateScene.Input("foes/cave")), "$files/scenes", "cave.json"),
            Triple(Invocation(AddResource, AddResource.Input(sound.path, "files/foes/hit.wav")), files, "hit.wav"),
        ).forEach { (making, directory, name) ->
            listOf(false, true).forEach { isThereBefore ->
                val message = "${making.commandName}, there before: $isThereBefore"
                val folder = File(root, "$directory/foes")
                if (isThereBefore) folder.mkdirs()
                assertIs<CommandOutcome.Success>(executor.execute(making), message)
                assertIs<CommandOutcome.Success>(executor.step(isUndo = true), message)
                folder.delete()
                File(root, "$directory/Foes").mkdirs()
                context.scenes.refresh()
                context.screenplay.refresh()
                context.refreshKeptFiles()
                assertIs<CommandOutcome.Success>(executor.step(isUndo = false), message)
                assertTrue(File(folder, name).isFile, message)
                listOf("foes", "Foes").forEach { File(root, "$directory/$it").deleteRecursively() }
                context.scenes.refresh()
                context.screenplay.refresh()
                context.refreshKeptFiles()
            }
        }
    }

    /**
     * It is on the disk until then, with the ones in it.
     */
    @Test
    fun aFolderOfTypesStillToBeDeletedDoesNotComeBack() = runTest {
        val context = storedContext(writeDelayInMilliseconds = 100)
        val actors = File(context.project.rootDirectory, ".kubriko/actors")
        File(actors, "foes/flying").mkdirs()
        context.blockTypes!!.reload()
        assertEquals(setOf("foes", "foes/flying"), context.actorFolders())
        assertNull(DeleteFolder.apply(context, DeleteFolder.Input(FolderGroup.ACTOR_TYPES, "foes", keepsContents = true)).failure)
        val undoing = checkNotNull(CreateActorType.apply(context, bat.copy(folder = "foes")).inverse).copy(isRestoring = true)
        assertTrue(File(actors, "foes/flying").isDirectory, "It was deleted already.")
        assertEquals(setOf("foes"), context.actorFolders())
        assertNull(undoing.apply(context).failure)
        assertEquals(emptySet(), context.actorFolders())
        context.blockTypes!!.awaitWrites()
        assertFalse(File(actors, "foes").exists())
    }

    @Test
    fun foldersMoveIntoOtherFoldersWithEverythingInThem() = runTest {
        val context = commandContext(bat, wall, game)
        CreateFolder.apply(context, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "cave"))
        val moved = context.assertRoundTrip(Invocation(MoveFolder, MoveFolder.Input(FolderGroup.ACTOR_TYPES, "enemies", "cave"))) {
            context.actorFolders() to context.blockTypes!!["Bat"]!!.folder
        }
        assertEquals(setOf("cave", "cave/enemies", "cave/enemies/flying") to "cave/enemies/flying", moved)
        val outOfAll = context.assertRoundTrip(Invocation(MoveFolder, MoveFolder.Input(FolderGroup.ACTOR_TYPES, "cave/enemies/flying", ""))) { context.actorFolders() }
        assertEquals(setOf("cave", "cave/enemies", "flying"), outOfAll)
    }

    @Test
    fun aFolderDoesNotMoveIntoItselfWhereItIsOrOntoAnother() = runTest {
        val context = commandContext(bat, wall, game)
        CreateFolder.apply(context, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "Flying"))
        assertEquals(Rejection(CommandProblem.FOLDER_INTO_ITSELF, "enemies"), context.rejection(MoveFolder, MoveFolder.Input(FolderGroup.ACTOR_TYPES, "enemies", "enemies")))
        assertEquals(Rejection(CommandProblem.FOLDER_INTO_ITSELF, "enemies"), context.rejection(MoveFolder, MoveFolder.Input(FolderGroup.ACTOR_TYPES, "enemies", "enemies/flying")))
        assertEquals(Rejection(CommandProblem.FOLDER_ALREADY_THERE, "enemies/flying"), context.rejection(MoveFolder, MoveFolder.Input(FolderGroup.ACTOR_TYPES, "enemies/flying", "enemies")))
        assertEquals(Rejection(CommandProblem.FOLDER_EXISTS, "flying"), context.rejection(MoveFolder, MoveFolder.Input(FolderGroup.ACTOR_TYPES, "enemies/flying", "")))
        assertEquals(Rejection(CommandProblem.FOLDER_TOP), context.rejection(MoveFolder, MoveFolder.Input(FolderGroup.ACTOR_TYPES, "", "enemies")))
        assertEquals(Rejection(LookupProblem.FOLDER_MISSING, "props"), context.rejection(MoveFolder, MoveFolder.Input(FolderGroup.ACTOR_TYPES, "enemies", "props")))
        assertEquals(Rejection(CommandProblem.NO_ACTOR_TYPES), commandContext(blockTypes = null).rejection(MoveFolder, MoveFolder.Input(FolderGroup.ACTOR_TYPES, "a", "")))
    }

    @Test
    fun everyMoveOfAFolderIsToldBeforeItHappensUndoAndRedoToo() = runTest {
        val context = commandContext(bat, wall, game)
        val told = mutableListOf<Pair<FolderMove, Set<String>>>()
        val listening = context.folderMoves.listen { move -> told += move to context.actorFolders() }
        CreateFolder.apply(context, CreateFolder.Input(FolderGroup.ACTOR_TYPES, "cave"))
        context.assertRoundTrip(Invocation(MoveFolder, MoveFolder.Input(FolderGroup.ACTOR_TYPES, "enemies", "cave"))) { context.actorFolders() }
        RenameFolder.apply(context, RenameFolder.Input(FolderGroup.ACTOR_TYPES, "cave", "den"))
        listening.close()
        RenameFolder.apply(context, RenameFolder.Input(FolderGroup.ACTOR_TYPES, "den", "lair"))
        val before = setOf("cave", "enemies", "enemies/flying")
        val after = setOf("cave", "cave/enemies", "cave/enemies/flying")
        assertEquals(
            listOf(
                FolderMove(FolderGroup.ACTOR_TYPES, "enemies", "cave/enemies") to before,
                FolderMove(FolderGroup.ACTOR_TYPES, "cave/enemies", "enemies") to after,
                FolderMove(FolderGroup.ACTOR_TYPES, "enemies", "cave/enemies") to before,
                FolderMove(FolderGroup.ACTOR_TYPES, "cave", "den") to after,
            ),
            told,
        )
    }

    @OptIn(EditorMutation::class)
    @Test
    fun customEventsMoveBetweenFoldersWhichAreMadeRenamedMovedAndDeletedLikeThoseOfTypes() = runTest {
        val context = commandContext(bat)
        val hit = CustomEventDefinition("Hit", folder = "combat/melee")
        listOf(hit, CustomEventDefinition("Won")).forEach { context.blockTypes!!.putCustomEvent(it) }
        fun state() = context.blockTypes!!.folders.value[DefinitionKinds.CUSTOM_EVENTS] to context.blockTypes.customEvents.value.map { it.name to it.folder }
        val group = FolderGroup.CUSTOM_EVENTS
        assertEquals(
            setOf("combat", "combat/melee", "story") to listOf("Hit" to "combat/melee", "Won" to ""),
            context.assertRoundTrip(Invocation(CreateFolder, CreateFolder.Input(group, "story"))) { state() },
        )
        assertEquals(
            setOf("combat", "combat/melee", "story") to listOf("Hit" to "combat/melee", "Won" to "story"),
            context.assertRoundTrip(Invocation(MoveCustomEventToFolder, MoveCustomEventToFolder.Input("Won", "story"))) { state() },
        )
        assertEquals(
            setOf("fights", "fights/melee", "story") to listOf("Hit" to "fights/melee", "Won" to "story"),
            context.assertRoundTrip(Invocation(RenameFolder, RenameFolder.Input(group, "combat", "fights"))) { state() },
        )
        assertEquals(
            setOf("fights", "story", "story/melee") to listOf("Hit" to "story/melee", "Won" to "story"),
            context.assertRoundTrip(Invocation(MoveFolder, MoveFolder.Input(group, "fights/melee", "story"))) { state() },
        )
        assertEquals(setOf("fights") to emptyList(), context.assertRoundTrip(Invocation(DeleteFolder, DeleteFolder.Input(group, "story"))) { state() })
        assertEquals(setOf("enemies", "enemies/flying"), context.actorFolders())
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aCustomEventMovesOnlyWhereThereIsAFolder() = runTest {
        val context = commandContext(bat)
        context.blockTypes!!.putCustomEvent(CustomEventDefinition("Hit", folder = "combat"))
        assertEquals(Rejection(LookupProblem.FOLDER_MISSING, "enemies"), context.rejection(MoveCustomEventToFolder, MoveCustomEventToFolder.Input("Hit", "enemies")))
        assertEquals(Rejection(LookupProblem.CUSTOM_EVENT_UNKNOWN, "Nope"), context.rejection(MoveCustomEventToFolder, MoveCustomEventToFolder.Input("Nope", "combat")))
        assertNull(context.rejection(MoveCustomEventToFolder, MoveCustomEventToFolder.Input("Hit", "")))
        assertEquals(Rejection(CommandProblem.NO_ACTOR_TYPES), commandContext(blockTypes = null).rejection(CreateFolder, CreateFolder.Input(FolderGroup.CUSTOM_EVENTS, "x")))
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aCustomEventKeepsItsFolderWhenItIsRenamedOrChanged() = runTest {
        val context = commandContext(bat)
        context.blockTypes!!.putCustomEvent(CustomEventDefinition("Hit", folder = "combat"))
        SetCustomEventDetails.apply(context, SetCustomEventDetails.Input("Hit", description = "Ouch."))
        RenameCustomEvent.apply(context, RenameCustomEvent.Input("Hit", "Strike"))
        assertEquals(listOf(CustomEventDefinition("Strike", description = "Ouch.", folder = "combat")), context.blockTypes.customEvents.value)
    }
}
