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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.code.CodeFile
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.FollowKotlinWords
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCustomBlockKotlinBody
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetParent
import com.pandulapeter.kubrikoCreator.commands.cast.CreateCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.DeleteCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.RenameCastMember
import com.pandulapeter.kubrikoCreator.commands.code.CreateFile
import com.pandulapeter.kubrikoCreator.commands.code.DeleteFile
import com.pandulapeter.kubrikoCreator.commands.code.RenameFile
import com.pandulapeter.kubrikoCreator.commands.code.WriteCode
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.folders.CreateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.DeleteFolder
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.MoveCustomEventToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveSpriteToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.MoveToFolder
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.commands.folders.foldersOf
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetKotlinUi
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.resources.AddResource
import com.pandulapeter.kubrikoCreator.commands.resources.DeleteResource
import com.pandulapeter.kubrikoCreator.commands.resources.DrawPixels
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DuplicateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActor
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActorOrder
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActor
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActors
import com.pandulapeter.kubrikoCreator.commands.scenes.RemoveActor
import com.pandulapeter.kubrikoCreator.commands.scenes.RemoveActors
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RestoreActor
import com.pandulapeter.kubrikoCreator.commands.scenes.RestoreActors
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorState
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorStateValue
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorValues
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorsState
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorsValues
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneSettings
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneValues
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreateDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeleteDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeletePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.EditDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.EditPage
import com.pandulapeter.kubrikoCreator.commands.screenplay.MoveDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.project.withUnixLineBreaks
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDescriptions
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

/**
 * Makes, undoes, and redoes long random runs of commands on a small project, whose few names make most of them meet one
 * another. Every step has to put every file back byte for byte, a refused one has to change nothing, none may be
 * refused since nothing changes outside Creator but the names of Kotlin functions, which the Blocks follow, and, in every
 * other run where the disk tells capitals apart, empty folders, which no undo may delete, and which only a step putting
 * back or moving a folder may be refused for, and reading the project again has to find what is in memory. In half of the
 * runs a system leaves files of its own in the folders, which no step may notice, and in others a type is written outside
 * while a command runs, which has to be taken or kept once it is made, and is deleted again.
 * `KUBRIKO_STRESS=1` runs many more seeds.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CommandHistoryRandomTest {
    /**
     * What the Kotlin functions were called before the last rename, as the Blocks call them until they follow it.
     */
    private var namesBefore = emptyMap<String, String>()

    /**
     * What the last resource scan found, and the one before it.
     */
    private var scanned = emptyMap<ResourceGroup, List<ProjectResource>>()
    private var scannedBefore = scanned

    /**
     * Whether folders were made outside in this walk, which are found late, and keep those they are in from going.
     */
    private var hasFoldersMadeOutside = false

    /**
     * Elsewhere what is put back takes the capitals of the folder it finds, so not everything is as it was.
     */
    private val hasCaseSensitiveDisk = testDirectory().let { directory ->
        File(directory, "a").mkdirs()
        !File(directory, "A").exists()
    }

    /**
     * The type to write outside at the next look on the disk, by its file, which counts from when a command is being made.
     */
    private var typeToWriteOutside: Pair<File, String>? = null
    private var isCommandBeingMade = false
    private var typesWrittenOutsideCount = 0
    private val triedCommands = HashSet<String>()
    private val madeCommands = HashSet<String>()

    /**
     * What is added to the project from elsewhere on the disk, by its extension.
     */
    private val addedFiles = testDirectory().let { directory ->
        mapOf("wav" to "RIFF\u0000\u0000\u0000\u0000WAVEfmt ".toByteArray(), "mp3" to "ID3".toByteArray(), "png" to PixelImage(2, 2).toPng())
            .mapValues { (extension, bytes) -> File(directory, "added.$extension").apply { writeBytes(bytes) }.path }
    }

    @Test
    fun everyUndoAndRedoPutsEveryFileBackWhateverWasMadeBefore() = runTest(timeout = 2.hours) {
        val isStress = System.getenv("KUBRIKO_STRESS") == "1"
        val seedCount = if (isStress) STRESS_SEED_COUNT else SEED_COUNT
        val problems = (0 until seedCount).mapNotNull { seed -> walk(seed)?.let { "Seed $seed: $it" } }
        assertEquals("", problems.joinToString("\n\n"))
        assertTrue(typesWrittenOutsideCount > 0, "No type was written outside while a command ran.")
        if (isStress) assertEquals(emptySet(), triedCommands - madeCommands, "These were refused every time.")
    }

    /**
     * @return What went wrong and the steps leading to it, or null if nothing did.
     */
    private suspend fun TestScope.walk(seed: Int): String? {
        val random = Random(seed)
        val context = project()
        val executor = CommandExecutor(context, testScope())
        val states = arrayListOf(context.contents())
        var position = 0
        val steps = ArrayList<String>()
        var madeCount = 0
        val beginning = ArrayDeque(BEGINNING)
        var isFollowing = true
        hasFoldersMadeOutside = false
        while (madeCount < COMMAND_COUNT) {
            if (!isFollowing && random.nextInt(4) == 0) {
                isFollowing = true
                executor.followKotlinFunctions()
                steps += "The Blocks followed."
                differences(states[position], context.contents())?.let { return "Following them late changed $it\n${steps.joinToString("\n")}" }
            }
            if (isFollowing && beginning.isEmpty() && random.nextInt(12) == 0) {
                val renameCount = random.nextInt(1, 4)
                repeat(renameCount) { index ->
                    steps += "The Kotlin functions became ${context.renameKotlinFunction(random)}."
                    // The Blocks follow a while after the last one, and more may be done until then.
                    isFollowing = index < renameCount - 1 || random.nextBoolean()
                    if (isFollowing) executor.followKotlinFunctions()
                    differences(states[position], context.contents())?.let { return "Following them changed $it\n${steps.joinToString("\n")}" }
                }
            }
            if (seed % 2 == 1 && hasCaseSensitiveDisk && beginning.isEmpty() && random.nextInt(8) == 0) steps += makeOrDeleteFolderOutside(context.project.rootDirectory, random)
            if (seed % 4 >= 2 && beginning.isEmpty() && random.nextInt(2) == 0) steps += leaveSystemFiles(context.project.rootDirectory, random)
            if (random.nextInt(4) == 0) scanned = scannedBefore
            val choice = if (beginning.isEmpty()) random.nextInt(20) else 0
            val problem = if (choice < 16) {
                val invocation = beginning.removeFirstOrNull() ?: context.randomInvocation(random)
                val before = executor.history.value.undoable
                if (seed % 3 == 0 && beginning.isEmpty() && random.nextInt(3) == 0) typeToWriteOutside = context.typeOutside(invocation, random)
                val typeOutside = typeToWriteOutside
                val outcome = executor.execute(invocation)
                isCommandBeingMade = false
                if (typeOutside != null && typeToWriteOutside == null) {
                    steps += "${typeOutside.first.name} was written outside during the next one."
                    context.deleteTypeOutside(typeOutside)?.let { return "$it\n${steps.joinToString("\n")}\n${invocation.commandName} ${invocation.input} -> $outcome" }
                }
                typeToWriteOutside = null
                val now = context.contents()
                steps += "${invocation.commandName} ${invocation.input} -> ${if (outcome is CommandOutcome.Success) "made" else outcome}"
                triedCommands += invocation.commandName
                if (outcome is CommandOutcome.Success) madeCommands += invocation.commandName
                val after = executor.history.value.undoable
                if (outcome is CommandOutcome.Success && after !== before) {
                    madeCount++
                    if (after.size > position) position++
                    while (states.size > position) states.removeAt(states.lastIndex)
                    states += now
                    if (after.size != position) "The history has ${after.size} steps rather than $position." else null
                } else {
                    differences(states[position], now)?.let { "It changed $it without a step." }
                }
            } else {
                val isUndo = choice < 19
                val name = executor.history.value.run { if (isUndo) nextUndoCommandName else nextRedoCommandName }
                val outsideCount = foldersMadeOutside(context.project.rootDirectory).size
                val outcome = executor.step(isUndo)
                if (isFollowing) executor.followKotlinFunctions()
                if (outcome != null) steps += "${if (isUndo) "Undo" else "Redo"} $name -> ${if (outcome is CommandOutcome.Success) "made" else outcome}"
                if (isFolderOutsideInTheWay(outcome)) return differences(states[position], context.contents())?.let { "Refused, it changed $it\n${steps.joinToString("\n")}" }
                if (outcome == null) {
                    null
                } else {
                    position += if (isUndo) -1 else 1
                    if (outcome is CommandOutcome.Rejected) "It was refused." else differences(states[position], context.contents())?.let { "It left other $it" }
                        ?: "It deleted a folder made outside.".takeIf { isUndo && foldersMadeOutside(context.project.rootDirectory).size < outsideCount }
                }
            }
            if (problem != null) return "$problem\n${steps.joinToString("\n")}"
        }
        executor.followKotlinFunctions()
        val made = context.contents()
        differences(states[position], made)?.let { return "Following them at last changed $it\n${steps.joinToString("\n")}" }
        context.blockTypes!!.reload()
        context.refreshKeptFiles()
        context.documents.refresh(scanned[ResourceGroup.DOCUMENTS].orEmpty().map { it.relativePath })
        differences(made, context.contents())?.let { return "Reading the project again made other $it\n${steps.joinToString("\n")}" }
        while (executor.history.value.undoable.isNotEmpty()) {
            val name = executor.history.value.nextUndoCommandName
            val outcome = executor.step(isUndo = true)
            executor.followKotlinFunctions()
            steps += "Undo $name -> ${if (outcome is CommandOutcome.Success) "made" else outcome}"
            if (isFolderOutsideInTheWay(outcome)) return differences(states[position], context.contents())?.let { "Refused, it changed $it\n${steps.joinToString("\n")}" }
            position--
            if (outcome !is CommandOutcome.Success) return "It was refused.\n${steps.joinToString("\n")}"
            differences(states[position], context.contents())?.let { return "It left other $it\n${steps.joinToString("\n")}" }
        }
        return null
    }

    /**
     * As someone does in another editor, to a name that is free, which any of the others may have had. The one no Block calls
     * comes and goes too.
     *
     * @return The names of the functions, by their sentences.
     */
    private suspend fun CommandContext.renameKotlinFunction(random: Random): Map<String, String> {
        namesBefore = kotlinFunctions
        val names = namesBefore.toMutableMap()
        if (UNCALLED in names && random.nextInt(3) == 0) names -= UNCALLED else names[(CALLED + UNCALLED).random(random)] = (FUNCTIONS - names.values.toSet()).random(random)
        declareKotlinFunctions(project.rootDirectory, names)
        blockTypes!!.reload()
        return names
    }

    /**
     * Makes an empty folder in one the commands use, in whatever capitals, or deletes one made so.
     *
     * @return What it did.
     */
    private fun makeOrDeleteFolderOutside(root: File, random: Random): String {
        hasFoldersMadeOutside = true
        val deleted = foldersMadeOutside(root).randomOrNull(random)?.takeIf { random.nextInt(3) == 0 }
        val folder = deleted ?: File(root, listOf(FOLDER_DIRECTORIES.random(random), FOLDERS.random(random), MADE_OUTSIDE).filter { it.isNotEmpty() }.joinToString("/"))
        if (deleted == null) folder.mkdirs() else folder.deleteRecursively()
        return "${folder.relativeTo(root).invariantSeparatorsPath} was ${if (deleted == null) "made" else "deleted"} outside."
    }

    /**
     * Writes what a system writes by itself in every folder of one of those the commands use, as if someone looked through it.
     *
     * @return What it did.
     */
    private fun leaveSystemFiles(root: File, random: Random): String {
        val directory = FOLDER_DIRECTORIES.random(random)
        val name = SYSTEM_FILES.random(random)
        File(root, directory).walk().filter { it.isDirectory }.toList().forEach { File(it, name).writeText("${random.nextInt()}") }
        return "The system left a $name in every folder of $directory."
    }

    /**
     * A type no one has, by its file and what that holds: half of the time the very one [invocation] makes.
     */
    private fun CommandContext.typeOutside(invocation: Invocation<*>, random: Random): Pair<File, String>? {
        val made = when (val input = invocation.input) {
            is ActorTypeDefinition -> input.name
            is RenameActorType.Input -> input.newName
            else -> null
        }
        val name = made?.takeIf { random.nextBoolean() } ?: ACTOR_TYPES.random(random)
        if (blockTypes!!.takenNames.any { it.equals(name, ignoreCase = true) }) return null
        return File(project.rootDirectory, ".kubriko/actors/$name.json") to """{ "name": "$name", "width": ${random.nextInt(1_000, 1_000_000)} }"""
    }

    /**
     * Deletes the type written outside ([typeOutside]) once the command it was written during is over, which nothing is left of
     * then.
     *
     * @return What is wrong, if it was neither taken into memory nor kept.
     */
    private suspend fun CommandContext.deleteTypeOutside(typeOutside: Pair<File, String>): String? {
        val (file, text) = typeOutside
        val types = blockTypes!!
        types.awaitWrites()
        if (!file.isFile || file.readText() != text) {
            val isKept = File(project.rootDirectory, ".kubriko/local/overwritten").walk().any { it.isFile && it.readText() == text }
            return if (isKept) null else "${file.name} written outside was lost."
        }
        val name = file.nameWithoutExtension
        if (types.types.value.none { it.name == name } && types.unreadableFiles.value.none { it.name == name }) return "${file.name} written outside wasn't taken."
        file.delete()
        types.reload()
        return null
    }

    /**
     * Whether a step has to wait since a folder made outside, or one that it keeps from going, is where it puts one back,
     * in whatever capitals, or since one it moves back was deleted outside.
     */
    private fun isFolderOutsideInTheWay(outcome: CommandOutcome?) = hasFoldersMadeOutside && outcome is CommandOutcome.Rejected &&
        outcome.rejection.reason in setOf(CommandProblem.FOLDER_EXISTS, LookupProblem.FOLDER_MISSING, LookupProblem.FOLDER_MISSING_SIMILAR)

    private fun foldersMadeOutside(root: File) = FOLDER_DIRECTORIES.flatMap { directory -> File(root, directory).walk().filter { it.isDirectory && it.name == MADE_OUTSIDE } }.distinct().sorted()

    /**
     * What each hand-written function is called, by its sentence, which stays the same.
     */
    private val CommandContext.kotlinFunctions get() = blockTypes!!.model.value.words.associate { it.sentence to it.qualifiedName }

    private fun declareKotlinFunctions(root: File, names: Map<String, String>) = File(root, WORDS).apply { parentFile.mkdirs() }
        .writeText("package game\n" + names.entries.joinToString("") { (sentence, name) -> "\n@BlockSentence(\"$sentence\")\nfun ${name.substringAfter('.')}() {}\n" })

    private suspend fun CommandExecutor.followKotlinFunctions() {
        if (FollowKotlinWords.isNeeded(context)) assertIs<CommandOutcome.Success>(execute(Invocation(FollowKotlinWords, NoInput)))
    }

    /**
     * Without the generated code when either is from before the Blocks followed a rename, as it calls nothing that is gone, and
     * without folders found on top of those expected once some were made outside ([hasFoldersMadeOutside]).
     */
    private fun differences(expected: Map<String, String>, found: Map<String, String>): String? = (expected.keys + found.keys)
        .filter { path -> expected[path] != found[path] && (!hasFoldersMadeOutside || !path.startsWith(FOLDERS_OF) || (expected.getValue(path).lines() - found.getValue(path).lines().toSet()).any { it.isNotEmpty() && MADE_OUTSIDE !in it }) }
        .filter { GENERATED !in it || listOf(expected, found).all { contents -> contents.keys.any { path -> GENERATED in path } } }
        .ifEmpty { null }
        ?.joinToString("\n") { "$it, expected\n${expected[it]}\nbut found\n${found[it]}" }

    /**
     * Every file, by its path, and what is in memory, with each Kotlin function by its sentence, whatever it is called now, which
     * the checksums of the generated files are made with, and their imports in order of.
     */
    private suspend fun CommandContext.contents(): Map<String, String> {
        val isBehind = FollowKotlinWords.isNeeded(this)
        val sentences = (if (isBehind) namesBefore.entries + kotlinFunctions.entries else kotlinFunctions.entries).associate { (sentence, name) -> name.substringAfter('.') to sentence }
        return (writtenContents() - WORDS).filterKeys { !isBehind || GENERATED !in it }.mapValues { (path, text) ->
            val named = text.replace(FUNCTION_NAME) { sentences[it.value] ?: it.value }.replace(CHECKSUM, "")
            if (GENERATED in path) named.split('\n').partition { it.startsWith("import ") }.let { (imports, others) -> imports.sorted() + others }.joinToString("\n") else named
        }
    }

    private suspend fun CommandContext.writtenContents(): Map<String, String> {
        blockTypes!!.awaitWrites()
        val root = project.rootDirectory
        scannedBefore = scanned
        scanned = scan(root)
        return root.walkTopDown().onEnter { it != File(root, ".kubriko/local") }.filter { it.isFile && it.name !in SYSTEM_FILES }.associate { it.relativeTo(root).invariantSeparatorsPath to it.readBytes().toString(Charsets.ISO_8859_1) } +
            mapOf("the types" to blockTypes.types.value.toString(), "the other definitions" to blockTypes.model.value.definitions.toString(), "the documents" to documents.paths().toString()) +
            FolderGroup.entries.associate { "$FOLDERS_OF$it" to foldersOf(it).sorted().joinToString("\n") }
    }

    private fun scan(root: File) = ResourceScanner.scan(root, hiddenDirectory = BlockTypeStore.open(root)?.generatedPath)

    private suspend fun TestScope.project(): CommandContext {
        val root = testDirectory()
        File(root, BlockTypeStore.SETTINGS_FILE).apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example" }""")
        val drawable = File(root, "src/commonMain/composeResources/drawable").apply { mkdirs() }
        listOf("a.png", "b.png").forEach { File(drawable, it).writeBytes(PixelImage(2, 2).toPng()) }
        // Laid out as neither Creator nor its formatter would, which an undo has to bring back all the same.
        File(root, "src/commonMain/composeResources/files/scenes").apply { mkdirs() }.resolve("two.json")
            .writeText("[ {\"typeId\": \"Ant\",\r\n   \"state\": \"{ \\\"body\\\": {\\\"position\\\":{\\\"x\\\":1,\\\"y\\\":2.50}} }\"} ,\n\n {\"typeId\":\"Bat\",\"state\":\"{\\\"body\\\":{}}\"}]")
        File(root, "src/commonMain/composeResources/files/scenes/three.json").writeText(SceneDocument.format(listOf("Ant", "Bat").map { SceneActorEntry(it, "{}", it) }).replace("\n", "\r\n"))
        declareKotlinFunctions(root, CALLED.zip(FUNCTIONS).toMap())
        listOf(CODE to "package game\r\n\nfun one() = 1\r\nfun two() = 2\nfun three() = 3\n", DOCUMENT to "# Notes\n\nOne.\r\nTwo.\nThree.\r\nFour.").forEach { (path, text) -> File(root, path).apply { parentFile.mkdirs() }.writeText(text) }
        File(root, SceneDescriptions.FILE).writeText("{\"descriptions\":{ \"two\": \"The cave.\",\r\n \"one\": \"\" }}")
        File(root, "screenplay").apply { mkdirs() }.resolve("mixed.md").writeText("# Mixed\r\n\nThe [Ant](../.kubriko/actors/Ant.json) waits.\r\nThe [Bat](../.kubriko/actors/Bat.json) flies.\n")
        scanned = scan(root)
        scannedBefore = scanned
        lateinit var types: BlockTypesController
        val disk = LookedAtDispatcher(UnconfinedTestDispatcher(testScheduler)) {
            // Writing over what the command wrote already would be a change after it, which its undo is rightly refused for.
            typeToWriteOutside?.takeIf { (file) -> isCommandBeingMade && !file.exists() }?.let { (file, text) ->
                typeToWriteOutside = null
                typesWrittenOutsideCount++
                file.writeText(text)
                types.reloadFromDisk()
            }
        }
        types = blockTypesController(repository = checkNotNull(BlockTypeStore.open(root)), ioDispatcher = disk)
        return commandContext(
            blockTypes = types,
            rootDirectory = root,
            rejectChanges = {
                isCommandBeingMade = typeToWriteOutside != null
                null
            },
            ioDispatcher = disk,
            documents = listOf(DOCUMENT),
            scannedSpriteFiles = { SpriteFiles.of(scanned) },
            scannedAudioFiles = { AudioFiles.of(scanned) },
            scannedResources = { scanned },
        ).also {
            it.blockTypes!!.reload()
            it.screenplay.refresh()
            it.refreshKeptFiles()
        }
    }

    /**
     * A command about whatever [random] picks, most of the time something that is there.
     */
    private fun CommandContext.randomInvocation(random: Random): Invocation<*> {
        fun <T> List<T>.pick(): T = this[random.nextInt(size)]
        fun <T> List<T>.pickOr(other: T): T = if (isEmpty() || random.nextInt(12) == 0) other else pick()
        val types = blockTypes!!
        val actorType = types.actorTypes.value.map { it.name }.pickOr("Ant")
        val managerType = types.managerTypes.value.map { it.name }.pickOr("Rules")
        val type = if (random.nextInt(4) == 0) managerType else actorType
        val definition = types[type]
        val scene = scenes.names().pickOr("one")
        val actors = scenes.actors(scene).orEmpty()
        val chosenActors = actors.filter { random.nextBoolean() }.map { it.id }.ifEmpty { listOf("nobody") }
        val page = screenplay.names().pickOr("hero")
        val sprite = spriteFiles()!!.paths.pickOr("drawable/a.png")
        val property = definition?.properties.orEmpty().map { it.name }.pickOr("speed")
        val state = types.actorType(actorType)?.states.orEmpty().pickOr("calm")
        val customEvent = types.customEvents.value.map { it.name }.pickOr("Hit")
        val castMember = types.cast.value.map { it.name }.pickOr("Smith")
        val folder = FOLDERS.pick()
        val number = random.nextInt(1, 9).toFloat()
        val group = listOf(FolderGroup.SCENES, FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES, FolderGroup.PAGES, FolderGroup.SPRITES, FolderGroup.CUSTOM_EVENTS, FolderGroup.SOUNDS, FolderGroup.MUSIC).pick()
        val existingFolder = foldersOf(group).toList().pickOr("wild")
        val newProperty = when (random.nextInt(3)) {
            0 -> PropertyDefinition.Number(PROPERTIES.pick(), number)
            1 -> PropertyDefinition.ActorType(PROPERTIES.pick(), actorType)
            else -> PropertyDefinition.Text(PROPERTIES.pick(), "Hello {$property}")
        }
        val block = when (random.nextInt(12)) {
            0 -> BlockDefinition.AddActor(ActorTypeValue.Fixed(actorType))
            1 -> BlockDefinition.SetNumber(property, NumberValue.Fixed(number))
            2 -> BlockDefinition.SetNumber(property, NumberValue.Property(property))
            3 -> BlockDefinition.GoToScene(scene)
            4 -> BlockDefinition.SwitchState(state)
            5 -> BlockDefinition.Log("{$property} of {${GAME_TYPES.first()}.$property}")
            6 -> BlockDefinition.CallBlock(CUSTOM_BLOCKS.pick())
            7, 8 -> BlockDefinition.CallBlock(kotlinFunctions.getValue(CALLED.pick()))
            9 -> BlockDefinition.If(ConditionDefinition.Number(property, Comparison.LESS_OR_EQUAL, NumberValue.Fixed(number)))
            10 -> BlockDefinition.PlaySound(SoundValue.Fixed(audioFiles()!!.sounds.pickOr(SOUNDS.first())))
            else -> BlockDefinition.SendEvent(customEvent)
        }
        val eventIndex = definition?.events.orEmpty().indices.toList().pickOr(0)
        val blockIndex = definition?.events?.getOrNull(eventIndex)?.blocks.orEmpty().indices.toList().pickOr(0)
        val file = files().pickOr(CODE)
        val document = documents.paths().filter { it in DOCUMENTS }.pickOr(DOCUMENT)
        val writing = "# Page\n\nThe [$actorType](${"../".repeat(page.count { it == '/' } + 1)}.kubriko/actors/${types.actorType(actorType)?.folder?.ifEmpty { null }?.let { "$it/" }.orEmpty()}$actorType.json) waits $number times.\n" + mentioning(page.count { it == '/' } + 1, listOf(file, document))
        return when (random.nextInt(84)) {
            0, 1, 2 -> Invocation(CreateActorType, ActorTypeDefinition(ACTOR_TYPES.pick(), sprite = sprite.takeIf { random.nextBoolean() }).withFolder(folder))
            3, 4 -> Invocation(RenameActorType, RenameActorType.Input(actorType, ACTOR_TYPES.pick()))
            5 -> Invocation(DeleteActorType, DeleteActorType.Input(actorType))
            6 -> Invocation(CreateManagerType, ManagerTypeDefinition(GAME_TYPES.pick()))
            7 -> Invocation(RenameManagerType, RenameManagerType.Input(managerType, GAME_TYPES.pick()))
            8 -> Invocation(DeleteManagerType, DeleteManagerType.Input(managerType))
            9, 10 -> Invocation(SetParent, SetParent.Input(actorType, types.actorTypes.value.map { it.name }.pickOr("Bat").takeIf { random.nextInt(4) > 0 }))
            11, 12, 13 -> Invocation(AddProperty, AddProperty.Input(type, newProperty))
            14, 15 -> Invocation(EditProperty, EditProperty.Input(type, property, newProperty, isTyped = random.nextBoolean()))
            16 -> Invocation(RemoveProperty, RemoveProperty.Input(type, property))
            17, 18 -> Invocation(AddEvent, AddEvent.Input(type, listOf(EventType.ADDED_TO_SCENE, EventType.EVERY_FRAME, EventType.GAME_STARTED).pick()))
            19 -> Invocation(AddEvent, AddEvent.Input(actorType, EventType.COLLISION, otherActorType = types.actorTypes.value.map { it.name }.pickOr("Bat")))
            20 -> Invocation(AddEvent, AddEvent.Input(type, EventType.CUSTOM_BLOCK, name = CUSTOM_BLOCKS.pick()))
            21 -> Invocation(RemoveEvent, RemoveEvent.Input(type, eventIndex))
            22, 23, 24 -> Invocation(AddBlock, AddBlock.Input(type, eventIndex, block))
            25 -> Invocation(RemoveBlock, RemoveBlock.Input(type, eventIndex, blockIndex))
            26 -> Invocation(RenameCustomBlock, RenameCustomBlock.Input(type, CUSTOM_BLOCKS.pick(), CUSTOM_BLOCKS.pick()))
            27 -> Invocation(DeleteCustomBlock, DeleteCustomBlock.Input(type, CUSTOM_BLOCKS.pick()))
            28 -> Invocation(AddState, AddState.Input(actorType, STATES.pick()))
            29 -> Invocation(RenameState, RenameState.Input(actorType, state, STATES.pick()))
            30 -> Invocation(DeleteState, DeleteState.Input(actorType, state))
            31 -> Invocation(
                SetAppearance,
                when (random.nextInt(4)) {
                    0 -> SetAppearance.Input(actorType, sprite = sprite, width = number)
                    1 -> SetAppearance.Input(actorType, sprite = "")
                    2 -> SetAppearance.Input(actorType, color = 0xFF000000 + random.nextInt(4))
                    else -> SetAppearance.Input(actorType, width = number)
                },
            )
            32 -> Invocation(SetDescription, if (random.nextBoolean()) SetDescription.Input(type = type, description = "Is $number.") else SetDescription.Input(scene = scene, description = "Is $number."))
            33, 34 -> Invocation(CreateScene, CreateScene.Input(SCENES.pick()))
            35 -> Invocation(RenameScene, RenameScene.Input(scene, SCENES.pick()))
            36 -> Invocation(if (random.nextBoolean()) return Invocation(DuplicateScene, DuplicateScene.Input(scene, SCENES.pick())) else DeleteScene, DeleteScene.Input(scene))
            37, 38 -> Invocation(PlaceActors, PlaceActors.Input(scene, List(random.nextInt(1, 6)) { PlaceActors.Placement(if (random.nextInt(4) == 0) castMember else types.actorTypes.value.map { it.name }.pickOr("Bat"), it * number, number) }))
            39 -> Invocation(RemoveActors, RemoveActors.Input(scene, chosenActors))
            40, 41 -> Invocation(SetActorsValues, SetActorsValues.Input(scene, chosenActors.map { id -> ActorValueChanges(id, x = number, width = number.takeIf { random.nextBoolean() }) }, isTyped = random.nextBoolean()))
            42 -> Invocation(RestoreActors, RestoreActors.Input(scene, actors.filter { it.id in chosenActors }.map { RestoreActors.Restored(random.nextInt(actors.size + 1).takeIf { random.nextBoolean() }, it.typeId, it.state) }.ifEmpty { listOf(RestoreActors.Restored(null, actorType, "{}")) }))
            43 -> if (random.nextBoolean()) Invocation(MoveActorOrder, MoveActorOrder.Input(scene, chosenActors.pick(), 0)) else Invocation(SetSceneSettings, SetSceneSettings.Input(scene, width = number, height = number))
            44 -> Invocation(SetSceneValues, SetSceneValues.Input(scene, managerType, listOf(ActorValueChanges.PropertyValue(property, number = number))))
            45 -> if (random.nextBoolean()) Invocation(CreatePage, CreatePage.Input(PAGES.pick(), writing)) else Invocation(EditPage, EditPage.Input(page, writing))
            46 -> if (random.nextBoolean()) Invocation(MovePage, MovePage.Input(page, PAGES.pick())) else Invocation(DeletePage, DeletePage.Input(page))
            47 -> when (random.nextInt(3)) {
                0 -> Invocation(CreateCastMember, CreateCastMember.Input(MEMBERS.pick(), actorType))
                1 -> Invocation(RenameCastMember, RenameCastMember.Input(castMember, MEMBERS.pick()))
                else -> Invocation(DeleteCastMember, DeleteCastMember.Input(castMember))
            }
            48 -> when (random.nextInt(3)) {
                0 -> Invocation(CreateCustomEvent, CreateCustomEvent.Input(CUSTOM_EVENTS.pick()))
                1 -> Invocation(RenameCustomEvent, RenameCustomEvent.Input(customEvent, CUSTOM_EVENTS.pick()))
                else -> Invocation(DeleteCustomEvent, DeleteCustomEvent.Input(customEvent))
            }
            49 -> when (random.nextInt(4)) {
                0 -> Invocation(DrawPixels, DrawPixels.Input(sprite, pixels = listOf(DrawPixels.DrawnPixel(random.nextInt(2), random.nextInt(2), 0xFF000000 + random.nextInt(4)))))
                1 -> Invocation(RenameResource, RenameResource.Input(sprite, "drawable/${listOf("a", "b", "c", "C").pick()}.png"))
                2 -> Invocation(MoveSpriteToFolder, MoveSpriteToFolder.Input(sprite, folder))
                else -> Invocation(DeleteResource, DeleteResource.Input(sprite))
            }
            50 -> Invocation(MoveToFolder, MoveToFolder.Input(type, folder))
            51, 52, 53 -> Invocation(MoveActor, MoveActor.Input(scene, chosenActors.pick(), number, -number))
            54 -> Invocation(SetActorValues, SetActorValues.Input(scene, chosenActors.pick(), y = number, name = "Boss".takeIf { random.nextBoolean() }))
            55 -> when (random.nextInt(3)) {
                0 -> Invocation(SetActorState, SetActorState.Input(scene, chosenActors.pick(), STATE_BY_HAND))
                1 -> Invocation(SetActorsState, SetActorsState.Input(scene, chosenActors.map { SetActorsState.ActorState(it, STATE_BY_HAND) }))
                else -> Invocation(SetActorStateValue, SetActorStateValue.Input(scene, chosenActors.pick(), "speed", JsonPrimitive(number)))
            }
            56 -> when (random.nextInt(4)) {
                0 -> Invocation(PlaceActor, PlaceActor.Input(scene, actorType, number, number))
                1 -> Invocation(RemoveActor, RemoveActor.Input(scene, chosenActors.pick()))
                2 -> Invocation(RestoreActor, RestoreActor.Input(scene, random.nextInt(actors.size + 1), actorType, STATE_BY_HAND))
                else -> Invocation(MoveCustomEventToFolder, MoveCustomEventToFolder.Input(customEvent, folder))
            }
            60, 61 -> {
                val known = (codeFiles.read(file) as? CodeFile.Text)?.text
                Invocation(WriteCode, WriteCode.Input(file, if (known != null && random.nextInt(6) == 0) null else withLinesEdited(known ?: "package game\n", random), known, hasWindowsLineBreaks = random.nextBoolean()))
            }
            62 -> Invocation(EditDocument, EditDocument.Input(document, withLinesEdited(documents.read(document).orEmpty().withUnixLineBreaks(), random)))
            63, 64 -> {
                val (owner, customBlock) = types.types.value.flatMap { declaring -> declaring.events.filter { it.type.isCustomBlock }.map { declaring.name to it.name!! } }.pickOr("Rules" to "hop")
                Invocation(SetCustomBlockKotlinBody, SetCustomBlockKotlinBody.Input(owner, customBlock, isKotlin = random.nextInt(3) > 0))
            }
            57, 58 -> Invocation(SetKotlinUi, SetKotlinUi.Input(managerType, if (random.nextInt(4) == 0) "" else "Text(\"$number\")"))
            in 65..79 -> randomFileInvocation(random, file, document)
            80, 81 -> Invocation(CreateFolder, CreateFolder.Input(group, FOLDERS.pick().ifEmpty { "wild" }))
            82, 83 -> Invocation(MoveFolder, MoveFolder.Input(group, existingFolder, (foldersOf(group) + "").toList().pick()))
            else -> if (random.nextBoolean()) Invocation(RenameFolder, RenameFolder.Input(group, existingFolder, listOf("wild", "tame", "Wild").pick())) else Invocation(DeleteFolder, DeleteFolder.Input(group, existingFolder))
        }
    }

    /**
     * One that makes, moves, or deletes a whole file: one without a list of its own, a document, or a resource.
     */
    private fun CommandContext.randomFileInvocation(random: Random, file: String, document: String): Invocation<*> {
        fun <T> List<T>.pick(): T = this[random.nextInt(size)]
        val sound = scanned[ResourceGroup.SOUNDS].orEmpty().map { it.relativePath.substringAfter("composeResources/") }.ifEmpty { SOUNDS }.pick()
        return when (random.nextInt(15)) {
            0, 1, 2 -> Invocation(CreateFile, CreateFile.Input(FILES.pick(), "package game\n\nval number = ${random.nextInt(100)}\n"))
            3, 4 -> Invocation(RenameFile, RenameFile.Input(file, FILES.filter { it.substringAfterLast('.') == file.substringAfterLast('.') }.pick()))
            5, 6 -> DOCUMENTS.pick().let { Invocation(CreateDocument, CreateDocument.Input(it, "# Notes\n\n" + mentioning(it.count { it == '/' }, listOf(file, document)))) }
            7, 8 -> Invocation(MoveDocument, MoveDocument.Input(document, DOCUMENTS.pick()))
            9, 10, 11 -> (SOUNDS + SOUNDS.map { it.replace("wav", "mp3") } + SPRITES).pick().let { Invocation(AddResource, AddResource.Input(addedFiles.getValue(it.substringAfterLast('.')), it)) }
            12 -> Invocation(RenameResource, RenameResource.Input(sound, SOUNDS.pick()))
            13 -> Invocation(DeleteResource, DeleteResource.Input(sound))
            else -> if (random.nextBoolean()) Invocation(DeleteFile, DeleteFile.Input(file)) else Invocation(DeleteDocument, DeleteDocument.Input(document))
        }
    }

    /**
     * The project's [FILES], as they are called on the disk.
     */
    private fun files() = scanned.values.flatten().map { it.relativePath }.filter { it in FILES }

    /**
     * A line linking to [paths], from a file [depth] folders deep.
     */
    private fun mentioning(depth: Int, paths: List<String>) = paths.joinToString(" and ", prefix = "See ", postfix = ".\n") { "[${it.substringAfterLast('/')}](${"../".repeat(depth)}$it)" }

    /**
     * [text] with some of its lines changed, removed, or followed by another.
     */
    private fun withLinesEdited(text: String, random: Random): String = text.split('\n').flatMap { line ->
        when (random.nextInt(8)) {
            0 -> listOf("// ${random.nextInt(100)}")
            1 -> emptyList()
            2 -> listOf(line, "// ${random.nextInt(100)}")
            else -> listOf(line)
        }
    }.joinToString("\n")

    private companion object {
        const val SEED_COUNT = 8
        const val STRESS_SEED_COUNT = 200
        const val COMMAND_COUNT = 60
        const val FOLDERS_OF = "the folders of "

        /**
         * What every folder made outside is called, which nothing else is.
         */
        const val MADE_OUTSIDE = "theirs"
        val SYSTEM_FILES = listOf(".DS_Store", "Thumbs.db", "desktop.ini")
        const val WORDS = "src/commonMain/kotlin/game/Words.kt"
        const val CODE = "src/commonMain/kotlin/game/Loop.kt"
        const val DOCUMENT = "docs/notes.md"
        val FUNCTIONS = List(4) { "game.sing$it" }
        val FUNCTION_NAME = Regex("sing\\d")
        val CALLED = listOf("Sing", "Shout")
        const val UNCALLED = "Rest"
        const val GENERATED = "/generated/"
        val CHECKSUM = Regex("Checksum: [0-9a-f]+")
        const val STATE_BY_HAND = """{ "body": {"position": {"x":3, "y":4.50, "z":1}} }"""

        /**
         * What every walk starts with, so that the commands picked find something to change.
         */
        val BEGINNING = listOf(
            Invocation(CreateManagerType, ManagerTypeDefinition("Rules", properties = listOf(PropertyDefinition.Number("speed")))),
            Invocation(CreateActorType, ActorTypeDefinition("Ant", properties = listOf(PropertyDefinition.Number("speed", 2f)), states = listOf("calm"))),
            Invocation(CreateActorType, ActorTypeDefinition("Bat", parent = "Ant", properties = listOf(PropertyDefinition.ActorType("prey", "Ant")))),
            Invocation(CreateCustomEvent, CreateCustomEvent.Input("Hit")),
            Invocation(CreateScene, CreateScene.Input("one")),
            Invocation(CreateScene, CreateScene.Input("wild/one")),
            Invocation(PlaceActors, PlaceActors.Input("one", List(4) { PlaceActors.Placement(if (it % 2 == 0) "Ant" else "Bat", it * 10f, 5f) })),
            Invocation(PlaceActors, PlaceActors.Input("wild/one", List(3) { PlaceActors.Placement("Bat", it * 10f, 5f) })),
            Invocation(AddEvent, AddEvent.Input("Ant", EventType.EVERY_FRAME)),
            Invocation(AddEvent, AddEvent.Input("Bat", EventType.COLLISION, otherActorType = "Ant")),
            Invocation(AddEvent, AddEvent.Input("Rules", EventType.CUSTOM_BLOCK, name = "hop")),
            Invocation(CreatePage, CreatePage.Input("hero", "# Hero\n\nThe [Ant](../.kubriko/actors/Ant.json) waits.\n")),
            Invocation(CreateCastMember, CreateCastMember.Input("Smith", "Ant")),
        )
        val ACTOR_TYPES = listOf("Ant", "Bat", "Cat", "Dog", "ant")
        val GAME_TYPES = listOf("Rules", "Score")
        val PROPERTIES = listOf("speed", "pace", "prey")
        val CUSTOM_BLOCKS = listOf("hop", "spin")
        val STATES = listOf("calm", "angry", "tired")
        val SCENES = listOf("one", "two", "three", "wild/one", "wild/two", "tame/one", "Wild/one")
        val PAGES = listOf("hero", "wild/hero", "tame/villain", "Wild/hero")
        val MEMBERS = listOf("Smith", "Baker")
        val CUSTOM_EVENTS = listOf("Hit", "Miss")

        /**
         * Two of them differ only in capital letters, which Windows and macOS take for one.
         */
        val FOLDERS = listOf("", "wild", "tame", "wild/tame", "Wild")
        val FOLDER_DIRECTORIES = listOf("src/commonMain/composeResources/files/scenes", "src/commonMain/composeResources/files", "screenplay", ".kubriko/actors", ".kubriko/managers", ".kubriko/events", ".kubriko/sprites")
        val FILES = pathsInFolders("src/commonMain/kotlin/game", "Loop.kt", "loop.kt") + pathsInFolders("docs", "list.json")
        val DOCUMENTS = pathsInFolders("docs", "notes.md", "Notes.md")
        val SOUNDS = pathsInFolders("files", "horn.wav", "Horn.wav") + "files/sounds/horn.wav"
        val SPRITES = listOf("drawable/a.png", "drawable/c.png", "drawable/C.png")

        fun pathsInFolders(parent: String, vararg names: String) = FOLDERS.flatMap { folder -> names.map { name -> listOf(parent, folder, name).filter { it.isNotEmpty() }.joinToString("/") } }
    }
}
