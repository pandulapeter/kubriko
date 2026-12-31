/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeRepository
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.code.CodeFile
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.code.CreateFile
import com.pandulapeter.kubrikoCreator.commands.code.RenameFile
import com.pandulapeter.kubrikoCreator.commands.code.WriteCode
import com.pandulapeter.kubrikoCreator.commands.folders.CreateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.MoveToFolder
import com.pandulapeter.kubrikoCreator.commands.git.Commit
import com.pandulapeter.kubrikoCreator.commands.git.DiscardChanges
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.resources.AddResource
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreateDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeleteDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeletePage
import com.pandulapeter.kubrikoCreator.commands.screenplay.MoveDocument
import com.pandulapeter.kubrikoCreator.commands.screenplay.MovePage
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.git.JGitRepository
import com.pandulapeter.kubrikoCreator.gradle.GradleBuildEvent
import com.pandulapeter.kubrikoCreator.gradle.ProjectBuild
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectWatcher
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * Interleaves what the user does in Kubriko Creator with what git and other tools do to the same files, on a real project
 * in a real repository, with the real watcher and stores: before the writes land, between two writes of one batch, and
 * before the watcher looked. Whoever wrote a file last has it, nothing shown stays unwritten, every build starts from
 * what is shown, and once everything settled, what is shown is what is on the disk. `KUBRIKO_STRESS=1` tries many more seeds.
 */
@OptIn(ExperimentalCoroutinesApi::class, EditorMutation::class)
class ProjectOrderRandomTest {

    @Test
    fun whatIsShownIsWhatIsOnTheDiskHoweverTheChangesInterleave() {
        assumeGitIsInstalled()
        val failures = (0 until SEED_COUNT).mapNotNull { seed ->
            val log = ArrayList<String>()
            try {
                runTest { Run(this, seed, log).play() }
                null
            } catch (failure: Throwable) {
                "Seed $seed: ${failure.message}\n  ${log.joinToString("\n  ")}"
            }
        }
        if (failures.isNotEmpty()) fail("${failures.size} of $SEED_COUNT seeds failed.\n${failures.joinToString("\n") { it.substringBefore('\n').take(300) }}\n\n${failures.sortedBy { it.length }.take(REPORTED_FAILURES).joinToString("\n\n")}")
    }

    private class Run(private val test: TestScope, seed: Int, private val log: MutableList<String>) {
        private val random = Random(seed)
        private val root = createTempDirectory("project-order").toFile()
        private val dispatcher = UnconfinedTestDispatcher(test.testScheduler)

        /** Every type as it was last changed, by a command or outside, whichever came later. */
        private val expected = HashMap<String, BlockTypeDefinition>()

        /** What a command left of each type that Creator hasn't written yet, null for one it deleted. */
        private val unwritten = HashMap<String, BlockTypeDefinition?>()
        private var unwrittenAtPlay = emptyMap<String, BlockTypeDefinition?>()

        /** What was shown but not written when a build started, which the build's own coroutine can't fail the test with. */
        private val missedByBuilds = ArrayList<String>()
        private var betweenWrites: (() -> Unit)? = null
        private var version = 0

        /** Whether a commit or a discard still waits for the writes before it. */
        private var isWaiting = false

        /** Whether a build still waits for the writes before it, which every command given meanwhile waits for too. */
        private var isBuildWaiting = false
        private lateinit var controller: WorkspaceController
        private lateinit var store: BlockTypeStore

        fun play() {
            try {
                prepare()
                open()
                advance(3_000)
                repeat(STEP_COUNT) {
                    // Two changes this close would leave a file with the same modification time.
                    Thread.sleep(FILE_TIME_IN_MILLISECONDS)
                    step()
                    advance(listOf(0L, 0L, 50L, 150L, 400L, 1_000L, 1_500L).random(random))
                }
                File(root, INDEX_LOCK).delete()
                settle()
                check()
                close()
            } finally {
                root.deleteRecursively()
            }
        }

        private fun prepare() {
            write(BlockTypeStore.SETTINGS_FILE, """{"packageName":"com.example.game","sourceDirectory":"src/commonMain/kotlin","templateVersion":0,"formatVersion":1}""")
            write("build.gradle.kts", "")
            write("settings.gradle.kts", "")
            writeType("Coin")
            writeType("Wall")
            write("$SCENES/a.json", "[]")
            write(SOUND_SOURCE, "RIFF0000WAVE")
            BlockTypeStore.open(root)!!.regenerateAll()
            git("init", "--quiet", "--initial-branch=main")
            // Creator reads this computer's own git configuration too, which on Windows changes the line breaks.
            listOf("user.name" to "Test", "user.email" to "test@example.com", "commit.gpgsign" to "false", "core.hooksPath" to "/dev/null", "core.autocrlf" to "false").forEach { (key, value) -> git("config", key, value) }
            git("add", "-A")
            git("commit", "--quiet", "-m", "Start.")
            git("branch", "feature")
            expected += onDisk()
        }

        private fun open() {
            val ownWrites = OwnWrites()
            store = checkNotNull(BlockTypeStore.open(root, ownWrites))
            val repository = object : BlockTypeRepository by store {
                override fun save(definition: BlockTypeDefinition, isReplacing: Boolean) {
                    interrupt()
                    store.save(definition, isReplacing)
                    log += "  Creator saves ${definition.name}"
                    tidy(kept = File(root, listOf(TYPES, definition.folder, "${definition.name}.json").filter { it.isNotEmpty() }.joinToString("/")))
                    if (unwritten[definition.name] == definition) unwritten -= definition.name
                }

                override fun renameCase(kind: BlockTypeKind, oldName: String, newName: String) {
                    interrupt()
                    store.renameCase(kind, oldName, newName)
                    log += "  Creator renames $oldName to $newName"
                    if (oldName in unwritten && unwritten[oldName] == null) unwritten -= oldName
                }

                override fun delete(name: String) {
                    interrupt()
                    store.delete(name)
                    log += "  Creator deletes $name"
                    if (name !in unwritten || unwritten[name] != null) return
                    unwritten -= name
                    // A file someone else made that Creator never read is left alone.
                    onDisk()[name]?.let { expected[name] = it }
                }
            }
            val before = ProjectWatcher.snapshot(root, store.generatedPath, ownWrites.generation)
            controller = workspaceController(
                project = CreatorProject(rootDirectory = root, name = "game"),
                parentScope = CoroutineScope(test.backgroundScope.coroutineContext + dispatcher),
                ioDispatcher = dispatcher,
                build = object : ProjectBuild {
                    override suspend fun run(taskPath: String, arguments: List<String>, onEvent: (GradleBuildEvent) -> Unit): Boolean {
                        log += "a build starts"
                        isBuildWaiting = false
                        val missed = unwrittenAtPlay.filter { (name, definition) -> name in unwritten && unwritten[name] == definition }
                        if (missed.isNotEmpty()) missedByBuilds += missed.keys
                        return false
                    }

                    override fun close() = Unit
                },
                findEntryPoints = { desktopEntryPoints(":", root = root) },
                ownWrites = ownWrites,
                startWatching = { onChange, onRootPresence ->
                    if (random.nextBoolean()) outside(random.nextInt(6))
                    ProjectWatcher(root, store.generatedPath, CoroutineScope(test.backgroundScope.coroutineContext + dispatcher), dispatcher, ownWrites = ownWrites, since = before).start(onRootPresence, onChange)
                },
                blockTypeRepository = repository,
                generatedPath = store.generatedPath,
                writeDelayInMilliseconds = 100,
            )
        }

        private fun interrupt() {
            betweenWrites?.also { betweenWrites = null }?.invoke()
        }

        private fun step() {
            when (random.nextInt(35)) {
                in 0..2 -> dispatch(CreateActorType, ActorTypeDefinition(name = NAMES.random(random), description = "Creator ${version++}"))
                in 3..4 -> shownName()?.let { dispatch(DeleteActorType, DeleteActorType.Input(it)) }
                5 -> shownName()?.let { dispatch(RenameActorType, RenameActorType.Input(it, NAMES.random(random))) }
                in 6..7 -> shownName()?.let { dispatch(SetDescription, SetDescription.Input(type = it, description = "Creator ${version++}")) }
                8 -> dispatch(CreateScene, CreateScene.Input(SCENE_NAMES.random(random)))
                9 -> controller.scenes.names().randomOrNull(random)?.let { dispatch(DeleteScene, DeleteScene.Input(it)) }
                10 -> changing("undo") { controller.commands.undo() }
                11 -> changing("redo") { controller.commands.redo() }
                12 -> commit()
                13 -> (controller.git.state.value as? GitState.Ready)?.changes?.randomOrNull(random)?.let { discard(it.paths) }
                14 -> {
                    unwrittenAtPlay = unwritten.toMap()
                    changing("play") {
                        isBuildWaiting = true
                        controller.playing.play()
                    }
                }
                15 -> reopen()
                16 -> {
                    log += "the next write is interrupted"
                    betweenWrites = { outside(random.nextInt(6)) }
                }
                17 -> dispatch(CreatePage, CreatePage.Input(TEXT_NAMES.random(random), "# Creator ${version++}\n"))
                18 -> dispatch(CreateDocument, CreateDocument.Input("docs/${TEXT_NAMES.random(random)}.md", "# Creator ${version++}\n"))
                19 -> controller.commands.context.screenplay.names().randomOrNull(random)?.let { dispatch(DeletePage, DeletePage.Input(it)) }
                20 -> controller.commands.context.documents.paths().randomOrNull(random)?.let { dispatch(DeleteDocument, DeleteDocument.Input(it)) }
                21 -> controller.scenes.names().randomOrNull(random)?.let { dispatch(RenameScene, RenameScene.Input(it, SCENE_NAMES.random(random))) }
                25 -> dispatch(CreateFolder, CreateFolder.Input(FolderGroup.ACTOR_TYPES, TYPE_FOLDERS.random(random)))
                26 -> shown().values.randomOrNull(random)?.let { dispatch(MoveToFolder, MoveToFolder.Input(it.name, (TYPE_FOLDERS + "" - it.folder).random(random))) }
                27 -> dispatch(CreateFile, CreateFile.Input("$FILES/${TEXT_NAMES.random(random)}.txt", "Creator ${version++}\n"))
                28 -> filesShown().randomOrNull(random)?.let { dispatch(RenameFile, RenameFile.Input(it, "$FILES/${TEXT_NAMES.random(random)}.txt")) }
                29 -> controller.commands.context.screenplay.names().randomOrNull(random)?.let { dispatch(MovePage, MovePage.Input(it, TEXT_NAMES.random(random))) }
                30 -> controller.commands.context.documents.paths().randomOrNull(random)?.let { dispatch(MoveDocument, MoveDocument.Input(it, "docs/${TEXT_NAMES.random(random)}.md")) }
                31 -> filesShown().randomOrNull(random)?.let(::writeCode)
                32 -> generatedPath()?.let(::writeCode)
                33 -> dispatch(AddResource, AddResource.Input(File(root, SOUND_SOURCE).path, "files/sounds/${SOUND_NAMES.random(random)}.wav"))
                34 -> soundsShown().randomOrNull(random)?.let { dispatch(RenameResource, RenameResource.Input(it.removePrefix("$RESOURCES/"), "files/sounds/${SOUND_NAMES.random(random)}.wav")) }
                else -> outside(random.nextInt(11))
            }
        }

        /**
         * Changes the file at [path] as the code editor does, which changes a generated one by hand.
         */
        private fun writeCode(path: String) {
            val text = (controller.commands.context.codeFiles.read(path) as? CodeFile.Text)?.text ?: return
            dispatch(WriteCode, WriteCode.Input(path, "$text// Creator ${version++}\n", known = text))
        }

        private fun generatedPath() = File(root, GENERATED).list().orEmpty().sorted().randomOrNull(random)?.let { "$GENERATED/$it" }

        private fun soundsShown() = controller.resources.value[ResourceGroup.SOUNDS].orEmpty().map { it.relativePath }.sorted()

        private fun filesShown() = controller.resources.value[ResourceGroup.OTHER].orEmpty().map { it.relativePath }.filter { it.startsWith("$FILES/") }.sorted()

        private fun shownName() = controller.blockTypes!!.types.value.randomOrNull(random)?.name

        private fun <I> dispatch(command: WriteCommand<I>, input: I) = changing("${command.name} $input") {
            controller.commands.dispatchIfValid(Invocation(command, input))?.let { log += "  refused: ${it.reason}" }
        }

        /**
         * Runs [change], after which every type shown otherwise than before has to be written so.
         */
        private fun changing(name: String, change: () -> Unit) {
            finishWaiting()
            log += name
            val before = shown()
            val isMadeLater = isBuildWaiting
            change()
            if (isMadeLater) awaitBuild()
            val after = shown()
            // What was read from the disk meanwhile is no change of the command's.
            val read = if (isMadeLater) onDisk() else null
            (before.keys + after.keys).filter { before[it] != after[it] && (read == null || read[it] != after[it]) }.forEach { type ->
                val definition = after[type]
                unwritten[type] = definition
                if (definition == null) expected -= type else expected[type] = definition
            }
        }

        /**
         * Goes on until the build starts, in steps too short for what a command waiting for that changes to be written.
         */
        private fun awaitBuild() {
            repeat(50) {
                if (!isBuildWaiting) return
                advance(10)
            }
            fail("A build never started.")
        }

        /**
         * A command given while another one waits only shows once that is done, which would hide what it changed from [changing].
         */
        private fun finishWaiting() {
            if (isWaiting) advance(500)
            assertEquals(false, isWaiting, "A commit or a discard never ended.")
        }

        /**
         * The files are git's from the moment they are discarded, whatever a command or anything outside left in them.
         */
        private fun discard(paths: List<String>) {
            finishWaiting()
            log += "discard $paths"
            isWaiting = true
            val onEnd = {
                paths.filter { it.startsWith("$TYPES/") }.forEach { unwritten -= File(it).nameWithoutExtension }
                tidy()
                expectWhatIsOnTheDisk()
                isWaiting = false
            }
            if (controller.commands.dispatchIfValidWatching(Invocation(DiscardChanges, DiscardChanges.Input(paths)), onEnd, onEnd) != null) isWaiting = false
        }

        private fun commit() {
            finishWaiting()
            log += "commit"
            var isCommitted = false
            isWaiting = true
            val onSuccess = {
                isCommitted = true
                isWaiting = false
            }
            if (controller.commands.dispatchIfValidWatching(Invocation(Commit, Commit.Input("Commit ${version++}.")), onSuccess) { isWaiting = false } != null) isWaiting = false
            val isLocked = File(root, INDEX_LOCK).exists()
            if (betweenWrites != null) return
            advance(150)
            if (isCommitted && !isLocked) assertEquals("", git("status", "--porcelain", "--", ".kubriko", SCENES), "The commit left something out.")
        }

        private fun reopen() {
            log += "close and open"
            close()
            open()
        }

        private fun close() {
            finishWaiting()
            betweenWrites = null
            val closing = controller.close()
            advance(20_000)
            assertEquals(true, closing.isCompleted, "The project didn't close.")
            assertEquals(emptyList(), missedByBuilds, "A build started before what was shown was written.")
            assertEquals(emptyMap(), unwritten.toMap(), "Closing left changes unwritten.")
            assertEquals(expected.toMap(), onDisk(), "Closing left other types on the disk than were changed last.")
        }

        private fun outside(kind: Int) {
            when (kind) {
                0 -> {
                    git("add", "-A")
                    log += "outside: commit"
                    git("commit", "--quiet", "--allow-empty", "-m", "Outside ${version++}.")
                }
                1 -> {
                    val branch = if (git("rev-parse", "--abbrev-ref", "HEAD").trim() == "main") "feature" else "main"
                    log += "outside: switch to $branch"
                    git("checkout", "--quiet", "-f", branch)
                }
                2 -> {
                    log += "outside: reset"
                    git("reset", "--quiet", "--hard")
                }
                3 -> nameOnDisk(TYPES, typePathOnDisk(NAMES.random(random))).let { path ->
                    log += "outside: delete type $path"
                    File(root, "$TYPES/$path.json").delete()
                }
                4 -> nameOnDisk(TYPES, typePathOnDisk(NAMES.random(random))).let { path ->
                    log += "outside: write type $path"
                    writeType(path)
                }
                5 -> SCENE_NAMES.random(random).let { nameOnDisk(SCENES, it) }.let { name ->
                    val file = File(root, "$SCENES/$name.json")
                    log += "outside: ${if (file.exists()) "delete" else "write"} Scene $name"
                    if (!file.delete()) write("$SCENES/$name.json", "[]")
                }
                9 -> generatedPath()?.let { path ->
                    log += "outside: change $path by hand"
                    File(root, path).appendText("// Outside ${version++}\n")
                }
                8 -> listOf("screenplay", "docs", FILES).random(random).let { "$it/${nameOnDisk(it, TEXT_NAMES.random(random))}.${if (it == FILES) "txt" else "md"}" }.let { path ->
                    log += "outside: ${if (File(root, path).exists()) "delete" else "write"} $path"
                    if (!File(root, path).delete()) write(path, "# Outside ${version++}\n")
                }
                7 -> {
                    log += "outside: put the generated code back"
                    git("checkout", "--quiet", "HEAD", "--", GENERATED)
                }
                10 -> EMPTY_FOLDERS.random(random).let { path ->
                    log += "outside: ${if (File(root, path).exists()) "delete, if it is empty," else "make"} folder $path"
                    File(root, path).let { if (!it.delete()) it.mkdirs() }
                }
                6 -> {
                    log += "outside: index.lock comes or goes"
                    File(root, INDEX_LOCK).let { if (!it.delete()) it.writeText("") }
                }
            }
            tidy()
            expectWhatIsOnTheDisk()
        }

        /**
         * But for what Creator still has to write.
         */
        private fun expectWhatIsOnTheDisk() {
            expected.clear()
            expected += onDisk()
            unwritten.forEach { (name, definition) -> if (definition == null) expected -= name else expected[name] = definition }
        }

        private fun filesIn(directory: String) = File(root, directory).walkTopDown().filter { it.isFile && it.extension in setOf("json", "md", "txt", "wav") }.sortedBy { it.path }.toList()

        private fun namesOnDisk(directory: String) = filesIn(directory).map { it.relativeTo(File(root, directory)).invariantSeparatorsPath.substringBeforeLast('.') }.sorted()

        /**
         * [name] as it is on the disk, or in the folder that is there, in whatever capitals.
         */
        private fun nameOnDisk(directory: String, name: String): String = namesOnDisk(directory).firstOrNull { it.equals(name, ignoreCase = true) } ?: run {
            val folders = File(root, directory).listFiles().orEmpty().filter { it.isDirectory }.map { it.name }
            val folder = name.substringBeforeLast('/', "").let { wanted -> if (wanted in folders) wanted else folders.firstOrNull { it.equals(wanted, ignoreCase = true) } ?: wanted }
            if (folder.isEmpty()) name else "$folder/${name.substringAfterLast('/')}"
        }

        private fun typePathOnDisk(name: String) = namesOnDisk(TYPES).firstOrNull { File(it).name.equals(name, ignoreCase = true) }
            ?: listOf((TYPE_FOLDERS + "").random(random), name).filter { it.isNotEmpty() }.joinToString("/")

        /**
         * Deletes what no one could go on with, as whoever made it would: files whose names differ only in capital letters, all but
         * [kept] or the first, a type's whatever folder they are in, and a type in a file of another name, which git leaves behind
         * where the disk ignores case.
         */
        private fun tidy(kept: File? = null) {
            filesIn(TYPES).filter { "\"name\":\"${it.nameWithoutExtension}\"" !in it.readText().replace(" ", "") }.forEach { it.delete() }
            val twins = filesIn(TYPES).groupBy { it.name.lowercase() }.values + listOf(SCENES, "screenplay", "docs", FILES, SOUNDS).flatMap { directory -> filesIn(directory).groupBy { it.path.lowercase() }.values }
            twins.forEach { files ->
                val left = files.firstOrNull { it == kept } ?: files.first()
                (files - left).forEach { file ->
                    log += "  ${file.relativeTo(root)} is deleted, having the name of another"
                    file.delete()
                    if (file.name != left.name) expected -= file.nameWithoutExtension
                }
            }
        }

        private fun settle() {
            advance(10_000)
            betweenWrites = null
            unwrittenAtPlay = unwritten.toMap()
            // Generated code put back outside is followed by the next build.
            controller.playing.play()
            advance(1_000)
            controller.git.refresh()
            advance(1_000)
        }

        private fun check() {
            assertEquals(emptyMap(), unwritten.toMap(), "Shown, but never written.")
            assertEquals(expected.toMap(), onDisk(), "The disk holds other types than were changed last.")
            assertEquals(onDisk(), shown(), "Other types are shown than are on the disk.")
            assertEquals(namesOnDisk(SCENES), controller.scenes.names().sorted(), "Other Scenes are shown than are on the disk.")
            assertEquals(namesOnDisk("screenplay"), controller.commands.context.screenplay.names().sorted(), "Other pages are shown than are on the disk.")
            assertEquals(namesOnDisk("docs").map { "docs/$it.md" }, controller.commands.context.documents.paths().sorted(), "Other documents are shown than are on the disk.")
            assertEquals(namesOnDisk(FILES).map { "$FILES/$it.txt" }, filesShown(), "Other files are shown than are on the disk.")
            assertEquals(namesOnDisk(SOUNDS).map { "$SOUNDS/$it.wav" }, soundsShown(), "Other sounds are shown than are on the disk.")
            val repository = checkNotNull(JGitRepository.open(root)).status()
            val state = controller.git.state.value as GitState.Ready
            assertEquals(repository.branch, state.branch)
            assertEquals(repository.changes.map { it.path }.sorted(), state.changes.flatMap { it.paths }.sorted(), "Version control shows other changes than there are.")
            // Nothing is generated while a type can't be read, such as one whose name starts with a small letter.
            if (controller.blockTypes!!.unreadableFiles.value.isEmpty()) {
                assertEquals(true, store.isGeneratedCodeAsLeft(), "Every build would generate the code again.")
                val generated = generatedCode()
                BlockTypeStore.open(root)!!.regenerateAll()
                assertEquals(generatedCode(), generated, "The generated code isn't that of the types on the disk.")
            }
            val problems = controller.console.value.entries.filterIsInstance<ConsoleEntry.Status>().filter { it.text == WorkspaceStatus.UNEXPECTED_PROBLEM }
            assertEquals(emptyList(), problems)
        }

        private fun shown() = controller.blockTypes!!.types.value.associateBy { it.name }

        private fun onDisk() = checkNotNull(BlockTypeStore.open(root)).load().types.associateBy { it.name }

        private fun generatedCode() = File(root, GENERATED).walkTopDown().filter { it.isFile }.associate { it.name to it.readText() }

        private fun writeType(path: String) = write("$TYPES/$path.json", """{"name":"${File(path).name}","description":"Outside ${version++}"}""")

        private fun write(path: String, text: String) = File(root, path).apply { parentFile.mkdirs() }.writeText(text)

        private fun advance(milliseconds: Long) {
            log += "+$milliseconds ms"
            test.advanceTimeBy(milliseconds)
            test.runCurrent()
        }

        /**
         * While someone else holds the index, git refuses to change anything.
         */
        private fun git(vararg arguments: String): String = gitIn(root, *arguments, mayFail = File(root, INDEX_LOCK).exists())
    }

    internal companion object {
        private val SEED_COUNT = if (System.getenv("KUBRIKO_STRESS") == "1") 400 else 40
        private const val STEP_COUNT = 25

        /**
         * What a file system may round a modification time to, on Linux a tick of its kernel.
         */
        private const val FILE_TIME_IN_MILLISECONDS = 10L
        private const val REPORTED_FAILURES = 6
        private const val FILES = "lists"
        private const val INDEX_LOCK = ".git/index.lock"
        private const val RESOURCES = "src/commonMain/composeResources"
        private const val SCENES = "$RESOURCES/files/scenes"
        private const val SOUNDS = "$RESOURCES/files/sounds"
        private const val SOUND_SOURCE = "recorded.wav"
        private const val GENERATED = "src/commonMain/kotlin/com/example/game/generated"
        private val TYPES = BlockTypeKind.ACTOR.directory
        private val NAMES = listOf("Coin", "Wall", "Door", "Ghost", "coin", "GHOST")
        private val TYPE_FOLDERS = listOf("foes", "Foes")
        private val SCENE_NAMES = listOf("a", "b", "c", "A", "B", "levels/a", "levels/b", "Levels/B", "Levels/c")
        private val SOUND_NAMES = listOf("hit", "Hit", "boom", "foes/hit", "Foes/boom")
        private val EMPTY_FOLDERS = listOf("$TYPES/foes", "$TYPES/Foes", "$SCENES/levels", "$SCENES/Levels", "$SOUNDS/foes", "$SOUNDS/Foes", "screenplay/notes", "screenplay/Notes", "docs/notes", "docs/Notes")
        private val TEXT_NAMES = listOf("hero", "guide", "HERO", "notes/hero", "Notes/guide")

        /**
         * What the git program prints for [arguments] in [directory], with none of this computer's own git configuration.
         *
         * @throws IOException If it fails, unless it [mayFail].
         */
        fun gitIn(directory: File, vararg arguments: String, mayFail: Boolean = false): String {
            val process = ProcessBuilder(listOf("git") + arguments).directory(directory).redirectErrorStream(true).apply {
                environment().keys.removeAll { it.startsWith("GIT_") }
                environment()["GIT_CONFIG_GLOBAL"] = "/dev/null"
                environment()["GIT_CONFIG_NOSYSTEM"] = "1"
            }.start()
            process.outputStream.close()
            return process.inputStream.bufferedReader().readText().also { if (process.waitFor() != 0 && !mayFail) throw IOException("git ${arguments.joinToString(" ")}: $it") }
        }

        fun assumeGitIsInstalled() =
            assumeTrue("The git program is needed.", runCatching { ProcessBuilder("git", "--version").start().waitFor() == 0 }.getOrDefault(false))
    }
}
