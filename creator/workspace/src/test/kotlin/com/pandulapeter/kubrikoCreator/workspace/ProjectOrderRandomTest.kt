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
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.git.Commit
import com.pandulapeter.kubrikoCreator.commands.git.DiscardChanges
import com.pandulapeter.kubrikoCreator.commands.project.SetDescription
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.git.JGitRepository
import com.pandulapeter.kubrikoCreator.gradle.GradleBuildEvent
import com.pandulapeter.kubrikoCreator.gradle.ProjectBuild
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectWatcher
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
        assumeTrue("The git program is needed.", runCatching { ProcessBuilder("git", "--version").start().waitFor() == 0 }.getOrDefault(false))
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
        private lateinit var controller: WorkspaceController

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
            BlockTypeStore.open(root)!!.regenerateAll()
            git("init", "--quiet", "--initial-branch=main")
            listOf("user.name" to "Test", "user.email" to "test@example.com", "commit.gpgsign" to "false", "core.hooksPath" to "/dev/null").forEach { (key, value) -> git("config", key, value) }
            git("add", "-A")
            git("commit", "--quiet", "-m", "Start.")
            git("branch", "feature")
            expected += onDisk()
        }

        private fun open() {
            val ownWrites = OwnWrites()
            val store = checkNotNull(BlockTypeStore.open(root, ownWrites))
            val repository = object : BlockTypeRepository by store {
                override fun save(definition: BlockTypeDefinition, isReplacing: Boolean) {
                    interrupt()
                    store.save(definition, isReplacing)
                    log += "  Creator saves ${definition.name}"
                    if (unwritten[definition.name] == definition) unwritten -= definition.name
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
                        val missed = unwrittenAtPlay.filter { (name, definition) -> name in unwritten && unwritten[name] == definition }
                        if (missed.isNotEmpty()) missedByBuilds += missed.keys
                        return false
                    }

                    override fun close() = Unit
                },
                findEntryPoints = { desktopEntryPoints(":", root = root) },
                ownWrites = ownWrites,
                startWatching = { onChange, onRootPresence ->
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
            when (random.nextInt(20)) {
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
                    changing("play") { controller.playing.play() }
                }
                15 -> reopen()
                16 -> {
                    log += "the next write is interrupted"
                    betweenWrites = { outside(random.nextInt(6)) }
                }
                else -> outside(random.nextInt(7))
            }
        }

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
            change()
            val after = shown()
            (before.keys + after.keys).filter { before[it] != after[it] }.forEach { type ->
                val definition = after[type]
                unwritten[type] = definition
                if (definition == null) expected -= type else expected[type] = definition
            }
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
                val onDisk = onDisk()
                paths.filter { it.startsWith("$TYPES/") }.map { it.removePrefix("$TYPES/").removeSuffix(".json") }.forEach { name ->
                    unwritten -= name
                    val definition = onDisk[name]
                    if (definition == null) expected -= name else expected[name] = definition
                }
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
                    git("commit", "--quiet", "-m", "Outside ${version++}.")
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
                3 -> NAMES.random(random).let { name ->
                    log += "outside: delete type $name"
                    File(root, "$TYPES/$name.json").delete()
                }
                4 -> NAMES.random(random).let { name ->
                    log += "outside: write type $name"
                    writeType(name)
                }
                5 -> SCENE_NAMES.random(random).let { name ->
                    val file = File(root, "$SCENES/$name.json")
                    log += "outside: ${if (file.exists()) "delete" else "write"} Scene $name"
                    if (!file.delete()) write("$SCENES/$name.json", "[]")
                }
                6 -> {
                    log += "outside: index.lock comes or goes"
                    File(root, INDEX_LOCK).let { if (!it.delete()) it.writeText("") }
                }
            }
            expected.clear()
            expected += onDisk()
            unwritten.forEach { (name, definition) -> if (definition == null) expected -= name else expected[name] = definition }
        }

        private fun settle() {
            advance(10_000)
            betweenWrites = null
            controller.git.refresh()
            advance(1_000)
        }

        private fun check() {
            assertEquals(emptyMap(), unwritten.toMap(), "Shown, but never written.")
            assertEquals(expected.toMap(), onDisk(), "The disk holds other types than were changed last.")
            assertEquals(onDisk(), shown(), "Other types are shown than are on the disk.")
            val sceneFiles = File(root, SCENES).listFiles().orEmpty().filter { it.extension == "json" }.map { it.nameWithoutExtension }.sorted()
            assertEquals(sceneFiles, controller.scenes.names(), "Other Scenes are shown than are on the disk.")
            val repository = checkNotNull(JGitRepository.open(root)).status()
            val state = controller.git.state.value as GitState.Ready
            assertEquals(repository.branch, state.branch)
            assertEquals(repository.changes.map { it.path }.sorted(), state.changes.flatMap { it.paths }.sorted(), "Version control shows other changes than there are.")
            val generated = generatedCode()
            BlockTypeStore.open(root)!!.regenerateAll()
            assertEquals(generatedCode(), generated, "The generated code isn't that of the types on the disk.")
            val problems = controller.console.value.entries.filterIsInstance<ConsoleEntry.Status>().filter { it.text == WorkspaceStatus.UNEXPECTED_PROBLEM }
            assertEquals(emptyList(), problems)
        }

        private fun shown() = controller.blockTypes!!.types.value.associateBy { it.name }

        private fun onDisk() = checkNotNull(BlockTypeStore.open(root)).load().types.associateBy { it.name }

        private fun generatedCode() = File(root, GENERATED).walkTopDown().filter { it.isFile }.associate { it.name to it.readText() }

        private fun writeType(name: String) = write("$TYPES/$name.json", """{"name":"$name","description":"Outside ${version++}"}""")

        private fun write(path: String, text: String) = File(root, path).apply { parentFile.mkdirs() }.writeText(text)

        private fun advance(milliseconds: Long) {
            log += "+$milliseconds ms"
            test.advanceTimeBy(milliseconds)
            test.runCurrent()
        }

        private fun git(vararg arguments: String): String = gitIn(root, *arguments)
    }

    internal companion object {
        private val SEED_COUNT = if (System.getenv("KUBRIKO_STRESS") == "1") 400 else 40
        private const val STEP_COUNT = 25

        /**
         * What a file system may round a modification time to, on Linux a tick of its kernel.
         */
        private const val FILE_TIME_IN_MILLISECONDS = 10L
        private const val REPORTED_FAILURES = 6
        private const val INDEX_LOCK = ".git/index.lock"
        private const val SCENES = "src/commonMain/composeResources/files/scenes"
        private const val GENERATED = "src/commonMain/kotlin/com/example/game/generated"
        private val TYPES = BlockTypeKind.ACTOR.directory
        private val NAMES = listOf("Coin", "Wall", "Door", "Ghost")
        private val SCENE_NAMES = listOf("a", "b", "c")

        /**
         * What the git program prints for [arguments] in [directory], with none of this computer's own git configuration.
         */
        fun gitIn(directory: File, vararg arguments: String): String {
            val process = ProcessBuilder(listOf("git") + arguments).directory(directory).redirectErrorStream(true).apply {
                environment().keys.removeAll { it.startsWith("GIT_") }
                environment()["GIT_CONFIG_GLOBAL"] = "/dev/null"
                environment()["GIT_CONFIG_NOSYSTEM"] = "1"
            }.start()
            process.outputStream.close()
            return process.inputStream.bufferedReader().readText().also { if (process.waitFor() < 0) throw IOException(it) }
        }
    }
}
