/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.benchmark

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.scenes.MoveActor
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles
import com.pandulapeter.kubrikoCreator.project.ProjectWatcher
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import com.pandulapeter.kubrikoCreator.ui.actorTypes.TypeEditorContextCache
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceController
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import java.io.File
import java.util.concurrent.Executors
import kotlin.io.path.createTempDirectory
import kotlin.test.Test

/**
 * Times what Kubriko Creator does with a GameMaker-sized project ([BenchmarkProject]), without Gradle: opening it, changing
 * an Actor type (and regenerating the code for that alone), typing in the type editor, moving an Actor in Scenes of each size, undoing, and a pass of the file watcher. Each step reports the
 * time the main thread was busy with it, and the time until it was written. Only runs with
 * `KUBRIKO_CREATOR_BENCHMARK=true`, and prints its numbers rather than asserting them, so every change to the data flow can
 * be compared against the last run.
 */
class CreatorBenchmarkTest {

    @Test
    fun timeAGameMakerSizedProject() {
        assumeTrue(System.getenv("KUBRIKO_CREATOR_BENCHMARK") == "true")
        val parentDirectory = createTempDirectory().toFile()
        val executor = Executors.newSingleThreadExecutor { Thread(it, "benchmark-main") }
        val main = executor.asCoroutineDispatcher()
        val scope = CoroutineScope(main + SupervisorJob())
        try {
            // The first round warms the JIT up, so only the second one's numbers are printed.
            listOf(false, true).forEach { isReported ->
                val directory = BenchmarkProject.create(File(parentDirectory, "round-$isReported"))
                runBlocking { withTimeout(TIMEOUT_IN_MILLISECONDS) { measure(directory, scope, main, isReported) } }
            }
        } finally {
            scope.cancel()
            executor.shutdown()
            parentDirectory.deleteRecursively()
        }
    }

    @Test
    fun timeSavingEveryTypeOfALargeProject() {
        assumeTrue(System.getenv("KUBRIKO_CREATOR_BENCHMARK") == "true")
        val directory = createTempDirectory().toFile()
        try {
            File(directory, BlockTypeStore.SETTINGS_FILE).apply { parentFile.mkdirs() }.writeText("""{ "packageName": "${BenchmarkProject.PACKAGE_NAME}" }""")
            val store = checkNotNull(BlockTypeStore.open(directory))
            val types = List(SAVED_TYPE_COUNT) { index -> ActorTypeDefinition(name = BenchmarkProject.actorTypeName(index)).withFolder("folder${index % 10}") }
            types.forEach(store::save)
            store.load()
            // The first rounds warm the JIT up, so only the last one's time is printed.
            repeat(SAVE_ROUND_COUNT) { round ->
                val start = System.nanoTime()
                types.forEach(store::save)
                val time = System.nanoTime() - start
                if (round == SAVE_ROUND_COUNT - 1) println("BENCHMARK %-80s total %8.1f ms".format("Save $SAVED_TYPE_COUNT types in a project of $SAVED_TYPE_COUNT", time / 1e6))
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    private suspend fun measure(directory: File, scope: CoroutineScope, main: CoroutineDispatcher, isReported: Boolean) {
        fun report(step: String, mainThreadNanos: Long, totalNanos: Long) {
            if (isReported) println("BENCHMARK %-80s main thread %8.1f ms, total %8.1f ms".format(step, mainThreadNanos / 1e6, totalNanos / 1e6))
        }
        val store = checkNotNull(BlockTypeStore.open(directory))
        var mainTime = 0L
        var totalStart = System.nanoTime()
        val controller = withContext(main) {
            timed({ mainTime = it }) {
                workspaceController(
                    project = CreatorProject(rootDirectory = directory, name = "Benchmark"),
                    build = FakeProjectBuild(),
                    sessionChannel = FakeSessionChannel(),
                    parentScope = scope,
                    ioDispatcher = Dispatchers.IO,
                    scanResources = { root, snapshot -> ResourceScanner.scan(root, hiddenDirectory = store.generatedPath, snapshot = snapshot) },
                    blockTypeRepository = store,
                    syncBuildFiles = KubrikoBuildFiles(directory, "1.0.0", useMavenLocal = false)::sync,
                    generatedPath = store.generatedPath,
                )
            }
        }
        val blockTypes = checkNotNull(controller.blockTypes)
        blockTypes.types.first { it.size == BenchmarkProject.ACTOR_TYPE_COUNT + BenchmarkProject.MANAGER_TYPE_COUNT }
        controller.resources.first { it[ResourceGroup.SCENES].orEmpty().size > BenchmarkProject.SCENE_SIZES.size }
        blockTypes.awaitWrites()
        report("Open the project (types loaded, resources scanned, code generated)", mainTime, System.nanoTime() - totalStart)

        val type = BenchmarkProject.actorTypeName(42)
        totalStart = System.nanoTime()
        mainTime = withContext(main) { timed { controller.commands.dispatch(Invocation(AddBlock, AddBlock.Input(type, eventIndex = 1, block = BlockDefinition.Stop()))) } }
        awaitHistorySize(controller, 1)
        blockTypes.awaitWrites()
        report("Add a Block to an Actor type (until its code is written)", mainTime, System.nanoTime() - totalStart)

        val typesWithABlockMore = blockTypes.types.value.map { definition ->
            if (definition.name != type) definition else definition.withEvents(definition.events.mapIndexed { index, event -> if (index == 1) event.copy(blocks = event.blocks + BlockDefinition.Stop()) else event })
        }
        val regenerationTime = timed { store.regenerate(ProjectCustomBlocks.mergedInto(typesWithABlockMore, blockTypes.projectBlocks.value), projectDefinitions = DefinitionSets.EMPTY.with(DefinitionKinds.CUSTOM_EVENTS, blockTypes.customEvents.value)) }
        report("Regenerate the code alone after a Block is added to an Actor type", regenerationTime, regenerationTime)

        val wideFamilyMember = BenchmarkProject.actorTypeName(BenchmarkProject.WIDE_FAMILY_ROOT + 50)
        totalStart = System.nanoTime()
        mainTime = withContext(main) { timed { controller.commands.dispatch(Invocation(AddBlock, AddBlock.Input(wideFamilyMember, eventIndex = 1, block = BlockDefinition.Stop()))) } }
        awaitHistorySize(controller, 2)
        blockTypes.awaitWrites()
        report("Add a Block to a member of a family of ${BenchmarkProject.ACTOR_TYPE_COUNT - BenchmarkProject.WIDE_FAMILY_ROOT} (until written)", mainTime, System.nanoTime() - totalStart)

        totalStart = System.nanoTime()
        mainTime = 0L
        repeat(TYPING_COUNT) { index ->
            mainTime += withContext(main) {
                timed { controller.commands.dispatch(Invocation(AddBlock, AddBlock.Input(type, eventIndex = 1, block = BlockDefinition.Log("Typed $index")))) }
            }
        }
        awaitHistorySize(controller, 2 + TYPING_COUNT)
        blockTypes.awaitWrites()
        report("$TYPING_COUNT quick changes to one Actor type, as typing makes (until written)", mainTime, System.nanoTime() - totalStart)

        measureTypeEditor(blockTypes.types.value, ::report)

        var historySize = 2 + TYPING_COUNT
        BenchmarkProject.SCENE_SIZES.forEach { size ->
            totalStart = System.nanoTime()
            mainTime = withContext(main) {
                timed { controller.commands.dispatch(Invocation(MoveActor, MoveActor.Input(BenchmarkProject.sceneName(size), actorId = "a7", x = 1f, y = 2f))) }
            }
            awaitHistorySize(controller, ++historySize)
            blockTypes.awaitWrites()
            report("Move an Actor in a Scene of $size Actors (until written)", mainTime, System.nanoTime() - totalStart)
        }

        totalStart = System.nanoTime()
        mainTime = withContext(main) { timed { controller.commands.undo() } }
        awaitHistorySize(controller, historySize - 1)
        blockTypes.awaitWrites()
        report("Undo the move in the largest Scene (until written)", mainTime, System.nanoTime() - totalStart)

        totalStart = System.nanoTime()
        ProjectWatcher.snapshot(directory, store.generatedPath)
        report("One pass of the file watcher", 0L, System.nanoTime() - totalStart)
        withContext(main) { controller.close() }.join()
    }

    /**
     * Times what the type editor works out on the main thread for a member of the wide family: once when the type is
     * selected, and again after each keystroke into one of its Blocks, which should cost next to nothing.
     */
    private fun measureTypeEditor(types: List<BlockTypeDefinition>, report: (String, Long, Long) -> Unit) {
        val cache = TypeEditorContextCache()
        val name = BenchmarkProject.actorTypeName(BenchmarkProject.WIDE_FAMILY_ROOT + 50)
        val definition = types.first { it.name == name }
        val audioFiles = AudioFiles()
        val selectionTime = timed { cache.contextOf(definition, types, emptyList(), audioFiles) }
        report("Select a member of the wide family in the type editor", selectionTime, selectionTime)
        var typingTime = 0L
        repeat(TYPING_COUNT) { index ->
            val typed = definition.withEvents(definition.events.mapIndexed { eventIndex, event -> if (eventIndex == 0) event.copy(blocks = event.blocks + BlockDefinition.Log("Typed $index")) else event })
            val typesAfter = types.map { if (it.name == name) typed else it }
            typingTime += timed { cache.contextOf(typed, typesAfter, emptyList(), audioFiles) }
        }
        report("$TYPING_COUNT keystrokes into its Blocks, in the type editor", typingTime, typingTime)
    }

    private suspend fun awaitHistorySize(controller: WorkspaceController, size: Int) {
        controller.commands.history.first { it.undoable.size == size }
    }

    private inline fun <T> timed(onTime: (Long) -> Unit, block: () -> T): T {
        val start = System.nanoTime()
        return block().also { onTime(System.nanoTime() - start) }
    }

    private inline fun timed(block: () -> Unit): Long {
        val start = System.nanoTime()
        block()
        return System.nanoTime() - start
    }

    private companion object {
        const val TYPING_COUNT = 10
        const val SAVED_TYPE_COUNT = 200
        const val SAVE_ROUND_COUNT = 3
        const val TIMEOUT_IN_MILLISECONDS = 15 * 60 * 1000L
    }
}
