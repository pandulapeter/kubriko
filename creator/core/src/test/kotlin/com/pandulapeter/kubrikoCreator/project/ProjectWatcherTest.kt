/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import com.pandulapeter.kubrikoCreator.foundation.ATOMIC_WRITE_SUFFIX
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectWatcherTest {
    private val root = createTempDirectory().toFile()
    private val generated = "src/commonMain/kotlin/game/generated"
    private val scenes = "src/commonMain/composeResources/files/scenes"

    private fun write(path: String, text: String = "") = File(root, path).apply { parentFile.mkdirs(); writeText(text) }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun filesAreSortedIntoTheAreaTheyBelongTo() {
        assertEquals(ProjectChange.BLOCK_TYPE_DEFINITIONS, ProjectWatcher.areaOf(".kubriko/actors/Ball.json"))
        assertEquals(ProjectChange.BLOCK_TYPE_DEFINITIONS, ProjectWatcher.areaOf(".kubriko/converted/Spark.json"))
        assertEquals(ProjectChange.BLOCK_TYPE_DEFINITIONS, ProjectWatcher.areaOf(".kubriko/blocks/wobble.json"))
        assertEquals(ProjectChange.SETTINGS, ProjectWatcher.areaOf(".kubriko/project.json"))
        assertEquals(ProjectChange.FONT_FOLDERS, ProjectWatcher.areaOf(".kubriko/fonts/titles/pixel.json"))
        assertEquals(ProjectChange.SCREENPLAY, ProjectWatcher.areaOf(".kubriko/screenplay.json"))
        assertEquals(ProjectChange.SCENE_DESCRIPTIONS, ProjectWatcher.areaOf(".kubriko/scenes.json"))
        assertEquals(ProjectChange.ENTRY_POINTS, ProjectWatcher.areaOf(".kubriko/entry-points.json"))
        assertEquals(ProjectChange.ENTRY_POINTS, ProjectWatcher.areaOf(".run/Desktop.run.xml"))
        assertEquals(ProjectChange.BLOCK_TYPE_DEFINITIONS, ProjectWatcher.areaOf(".kubriko/saves.json"))
        assertEquals(ProjectChange.DOCUMENTS, ProjectWatcher.areaOf("README.md"))
        assertEquals(ProjectChange.DOCUMENTS, ProjectWatcher.areaOf("docs/guide.md"))
        assertEquals(ProjectChange.SCREENPLAY, ProjectWatcher.areaOf("screenplay/README.md"))
        assertEquals(ProjectChange.SCENES, ProjectWatcher.areaOf("src/commonMain/composeResources/files/scenes/main.json"))
        assertEquals(ProjectChange.SCREENPLAY, ProjectWatcher.areaOf("screenplay/levels/cave.md"))
        assertEquals(ProjectChange.SOURCES, ProjectWatcher.areaOf("src/commonMain/kotlin/game/Game.kt"))
        assertEquals(ProjectChange.SOURCES, ProjectWatcher.areaOf("app/src/commonMain/composeResources/drawable/ball.png"))
        assertEquals(ProjectChange.MODULES, ProjectWatcher.areaOf("shared/build.gradle.kts"))
        assertEquals(ProjectChange.MODULES, ProjectWatcher.areaOf("build.gradle"))
        assertEquals(ProjectChange.MODULES, ProjectWatcher.areaOf("settings.gradle.kts"))
        assertEquals(ProjectChange.MODULES, ProjectWatcher.areaOf("gradle/libs.versions.toml"), "The catalog decides which modules use Kubriko")
        assertEquals(ProjectChange.MODULES, ProjectWatcher.areaOf("iosApp/iosApp.xcodeproj/project.pbxproj"))
        assertEquals(ProjectChange.MODULES, ProjectWatcher.areaOf("iosApp/iosApp.xcodeproj/xcshareddata/xcschemes/Game.xcscheme"))
        assertEquals(ProjectChange.GAME_SETTINGS, ProjectWatcher.areaOf("gradle.properties"))
        assertEquals(ProjectChange.OTHER_FILES, ProjectWatcher.areaOf("shared/gradle.properties"))
        assertEquals(ProjectChange.OTHER_FILES, ProjectWatcher.areaOf("shared/settings.gradle.kts"))
        assertNull(ProjectWatcher.areaOf(".DS_Store"))
        assertNull(ProjectWatcher.areaOf(".kubriko/local/window.json"))
        assertNull(ProjectWatcher.areaOf(".kubriko/actors/.Ball.json.1a2b3c4d$ATOMIC_WRITE_SUFFIX"))
        assertNull(ProjectWatcher.areaOf("src/commonMain/kotlin/game/generated/.Ball.kt.1a2b3c4d$ATOMIC_WRITE_SUFFIX"))
    }

    @Test
    fun aFileNothingReadsCountsOnlyAsItComesAndGoes() {
        val before = ProjectWatcher.snapshot(root, generated)
        write("logs/game.log", "started")
        val added = ProjectWatcher.snapshot(root, generated)
        assertEquals(setOf(ProjectChange.OTHER_FILES), ProjectWatcher.changedAreas(before, added))
        write("logs/game.log", "started, then went on")
        val written = ProjectWatcher.snapshot(root, generated)
        assertEquals(emptySet(), ProjectWatcher.changedAreas(added, written))
        assertEquals(setOf(ProjectChange.OTHER_FILES), ProjectWatcher.changedAreas(written, before))
    }

    @Test
    fun onlyTheAreaThatChangedIsReported() {
        write(".kubriko/actors/Ball.json", "{}")
        write("src/commonMain/kotlin/game/Game.kt", "fun main() = Unit")
        val before = ProjectWatcher.snapshot(root, generated)
        write("src/commonMain/kotlin/game/Game.kt", "fun main() = println()")
        assertEquals(setOf(ProjectChange.SOURCES), ProjectWatcher.changedAreas(before, ProjectWatcher.snapshot(root, generated)))
        File(root, ".kubriko/actors/Ball.json").delete()
        assertEquals(setOf(ProjectChange.BLOCK_TYPE_DEFINITIONS), ProjectWatcher.changedAreas(before, ProjectWatcher.snapshot(root, generated)) - ProjectChange.SOURCES)
    }

    /**
     * What the watcher reports of [changes], each made half a second after a look.
     */
    private fun reported(ownWrites: OwnWrites, vararg changes: () -> Unit): List<Set<ProjectChange>> {
        val reported = mutableListOf<Set<ProjectChange>>()
        runTest {
            val dispatcher = UnconfinedTestDispatcher(testScheduler)
            val watching = ProjectWatcher(root, generated, CoroutineScope(backgroundScope.coroutineContext + dispatcher), dispatcher, intervalInMilliseconds = 1_000, ownWrites = ownWrites)
                .start { change, _ -> reported += change }
            advanceTimeBy(500)
            changes.forEach {
                it()
                advanceTimeBy(1_000)
            }
            advanceTimeBy(3_000)
            watching.close()
        }
        return reported
    }

    @Test
    fun filesAsCreatorLeftThemDoNotCountAsChanged() {
        val ownWrites = OwnWrites()
        val scene = write("$scenes/main.json", "[]")
        assertEquals(
            listOf(setOf(ProjectChange.SCENES)),
            reported(
                ownWrites,
                { ownWrites.record(write("$scenes/main.json", "[ ]")) },
                { ownWrites.record(write("$scenes/new.json", "[ ]")) },
                {
                    assertTrue(scene.delete())
                    ownWrites.record(scene)
                },
                { write("$scenes/new.json", "[  ]") },
            ),
        )
    }

    @Test
    fun aFileCreatorDeletedThatComesBackAndIsDeletedAgainIsReportedBothTimes() {
        val ownWrites = OwnWrites()
        val ball = write(".kubriko/actors/Ball.json", "{}")
        val reported = reported(
            ownWrites,
            {
                assertTrue(ball.delete())
                ownWrites.record(ball)
            },
            { ball.writeText("{}") },
            { assertTrue(ball.delete()) },
        )
        assertEquals(List(2) { setOf(ProjectChange.BLOCK_TYPE_DEFINITIONS) }, reported)
    }

    @Test
    fun whatCreatorWroteAndSomeoneElseRemovedOrPutBackBeforeTheNextLookIsReported() {
        val ownWrites = OwnWrites()
        val main = write("$scenes/main.json", "[]")
        val modified = main.lastModified()
        val reported = reported(
            ownWrites,
            {
                val ghost = write(".kubriko/actors/Ghost.json", "{}")
                ownWrites.record(ghost)
                assertTrue(ghost.delete())
            },
            {
                ownWrites.record(write("$scenes/main.json", "[ ]"))
                write("$scenes/main.json", "[]")
                assertTrue(main.setLastModified(modified))
            },
        )
        assertEquals(listOf(setOf(ProjectChange.BLOCK_TYPE_DEFINITIONS), setOf(ProjectChange.SCENES)), reported)
    }

    @Test
    fun whatIsLeftToTheWatcherIsReportedOnceEvenIfItIsGoneBeforeAnyLookSawIt() {
        val ownWrites = OwnWrites()
        write("notes.txt", "Notes")
        val reported = reported(
            ownWrites,
            {
                val ghost = write(".kubriko/actors/Ghost.json", "{}")
                ownWrites.recordForWatcher(ghost)
                assertTrue(ghost.delete())
            },
            { ownWrites.recordForWatcher(write("$scenes/main.json", "[]")) },
            {
                val ghost = write(".kubriko/actors/Ghost.json", "{}")
                ownWrites.recordPutBack(ghost, isUsers = true)
                assertTrue(ghost.delete())
            },
            // Another tool may keep writing a file nothing reads.
            { ownWrites.recordForWatcher(write("notes.txt", "Other notes")) },
        )
        assertEquals(listOf(setOf(ProjectChange.BLOCK_TYPE_DEFINITIONS), setOf(ProjectChange.SCENES), setOf(ProjectChange.BLOCK_TYPE_DEFINITIONS)), reported)
    }

    @Test
    fun whatCreatorWritesWhereTheWatcherDoesNotLookIsNotReported() {
        val ownWrites = OwnWrites()
        val reported = reported(
            ownWrites,
            { ownWrites.record(write("$generated/Ball.kt", "class Ball")) },
            { assertTrue(File(root, "$generated/Ball.kt").delete()) },
            { ownWrites.record(write("build/notes.md", "Notes")) },
            { ownWrites.record(write(".kubriko/local/window.json", "{}")) },
        )
        assertEquals(emptyList(), reported)
    }

    /**
     * On a disk that ignores case, as Windows' and macOS's do, both names are one file, and on Windows both [File]s are equal.
     */
    @Test
    fun aFileCreatorNamesDifferentlyOnlyInCapitalLettersStaysItsOwn() {
        val ownWrites = OwnWrites()
        write("$scenes/level.json", "[]")
        write(".kubriko/actors/ball.json", "{}")
        fun save(path: String, text: String) = ownWrites.record(write(path, text))
        fun rename(from: String, to: String) {
            assertTrue(File(root, from).moveWithoutReplacing(File(root, to)))
            ownWrites.record(File(root, from))
            ownWrites.record(File(root, to))
        }
        val reported = reported(
            ownWrites,
            { rename("$scenes/level.json", "$scenes/Level.json") },
            { save("$scenes/Level.json", "[ ]") },
            { save("$scenes/Level.json", "[  ]") },
            {
                rename(".kubriko/actors/ball.json", ".kubriko/actors/Ball.json")
                save(".kubriko/actors/Ball.json", "{ }")
            },
            { save(".kubriko/actors/Ball.json", "{  }") },
            {
                assertTrue(File(root, ".kubriko/actors/Ball.json").delete())
                ownWrites.record(File(root, ".kubriko/actors/Ball.json"))
                save(".kubriko/actors/ball.json", "{   }")
            },
            { save(".kubriko/actors/ball.json", "{    }") },
            { write("$scenes/Level.json", "[   ]") },
        )
        assertEquals(listOf(setOf(ProjectChange.SCENES)), reported)
    }

    /**
     * A walk may pass a file before or after Creator writes it, whatever number the walk began with.
     */
    @Test
    fun aFileCreatorWritesDuringALookWaitsForTheNextOne() {
        val ownWrites = OwnWrites()
        fun changed(last: ProjectSnapshot, current: ProjectSnapshot) =
            ProjectWatcher.changedAreas(last, current, ownWrites.recordedSince(last.ownWriteGeneration).mapKeys { (file, _) -> file.relativeTo(root.absoluteFile).invariantSeparatorsPath })
        val scene = write("$scenes/main.json", "[]")
        val before = ProjectWatcher.snapshot(root, generated, ownWrites.generation)
        val missing = ProjectWatcher.snapshot(root, generated, ownWrites.generation)
        scene.writeText("[ ]")
        ownWrites.record(scene)
        val seeing = ProjectWatcher.snapshot(root, generated, before.ownWriteGeneration)
        val after = ProjectWatcher.snapshot(root, generated, ownWrites.generation)
        listOf(before to missing, missing to after, before to seeing, seeing to after).forEach { (last, current) -> assertEquals(emptySet(), changed(last, current)) }
        scene.writeText("[  ]")
        val changedMeanwhile = ProjectWatcher.snapshot(root, generated, before.ownWriteGeneration)
        assertEquals(emptySet(), changed(before, changedMeanwhile))
        assertEquals(setOf(ProjectChange.SCENES), changed(changedMeanwhile, ProjectWatcher.snapshot(root, generated, ownWrites.generation)))
    }

    @Test
    fun whatChangedSinceTheFilesWereReadIsReportedByTheFirstLook() = runTest {
        val ownWrites = OwnWrites()
        write(".kubriko/actors/Ball.json", "{}")
        val before = ProjectWatcher.snapshot(root, generated, ownWrites.generation)
        write(".kubriko/actors/Wall.json", "{}")
        ownWrites.record(write("$scenes/main.json", "[]"))
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val changes = mutableListOf<Set<ProjectChange>>()
        val watching = ProjectWatcher(root, generated, CoroutineScope(backgroundScope.coroutineContext + dispatcher), dispatcher, ownWrites = ownWrites, since = before)
            .start { change, _ -> changes += change }
        advanceTimeBy(5_000)
        assertEquals(listOf(setOf(ProjectChange.BLOCK_TYPE_DEFINITIONS)), changes)
        watching.close()
    }

    @Test
    fun creatorsOwnGeneratedCodeAndBuildOutputsAreIgnored() {
        write("src/commonMain/kotlin/game/Game.kt")
        val before = ProjectWatcher.snapshot(root, generated)
        write("$generated/Ball.kt", "class Ball")
        write("build/classes/Game.class", "binary")
        write("Pods/src/Pod.kt", "class Pod")
        assertEquals(before, ProjectWatcher.snapshot(root, generated))
    }

    @Test
    fun aSourcePackageNamedLikeAToolsFolderIsWatched() {
        write("src/commonMain/kotlin/game/Game.kt")
        val before = ProjectWatcher.snapshot(root, generated)
        write("src/commonMain/kotlin/game/out/Foo.kt", "class Foo")
        assertEquals(setOf(ProjectChange.SOURCES), ProjectWatcher.changedAreas(before, ProjectWatcher.snapshot(root, generated)))
    }

    @Test
    fun aChangeIsReportedOnTheNextCheck() = runTest {
        write(".kubriko/actors/Ball.json", "{}")
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val changes = mutableListOf<Set<ProjectChange>>()
        val watching = ProjectWatcher(root, generated, CoroutineScope(backgroundScope.coroutineContext + dispatcher), dispatcher, intervalInMilliseconds = 1_000)
            .start { change, _ -> changes += change }
        advanceTimeBy(1_500)
        assertTrue(changes.isEmpty())
        write(".kubriko/actors/Wall.json", "{}")
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf(setOf(ProjectChange.BLOCK_TYPE_DEFINITIONS)), changes)
        watching.close()
        write(".kubriko/actors/Paddle.json", "{}")
        advanceTimeBy(5_000)
        assertEquals(1, changes.size)
    }

    @Test
    fun aChangeInAPackageNamedBuildIsSeen() = runTest {
        write("src/commonMain/kotlin/com/game/build/Level.kt", "class Level")
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val changes = mutableListOf<Set<ProjectChange>>()
        val snapshots = mutableListOf<ProjectSnapshot>()
        val watching = ProjectWatcher(root, generated, CoroutineScope(backgroundScope.coroutineContext + dispatcher), dispatcher, intervalInMilliseconds = 1_000)
            .start { change, snapshot ->
                changes += change
                snapshots += snapshot
            }
        advanceTimeBy(500)
        write("src/commonMain/kotlin/com/game/build/Level.kt", "class Level(val number: Int)")
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf(setOf(ProjectChange.SOURCES)), changes)
        assertEquals(ProjectWatcher.snapshot(root, generated), snapshots.single())
        watching.close()
    }

    @Test
    fun aSnapshotKnowsWhichOfCreatorsOwnWritesItCameAfter() = runTest {
        val ownWrites = OwnWrites()
        ownWrites.record(write("scenes/main.json", "{}"))
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val snapshots = mutableListOf<ProjectSnapshot>()
        val watching = ProjectWatcher(root, generated, CoroutineScope(backgroundScope.coroutineContext + dispatcher), dispatcher, intervalInMilliseconds = 1_000, ownWrites = ownWrites)
            .start { _, snapshot -> snapshots += snapshot }
        advanceTimeBy(500)
        write("src/commonMain/kotlin/game/Game.kt", "fun main() = Unit")
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(ownWrites.generation, snapshots.single().ownWriteGeneration)
        watching.close()
    }

    @Test
    fun aRootThatIsGoneIsReportedOnceAndChangesNothing() = runTest {
        val project = File(root, "game").apply { mkdirs() }
        File(project, ".kubriko/actors/Ball.json").apply { parentFile.mkdirs() }.writeText("{}")
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val changes = mutableListOf<Set<ProjectChange>>()
        val presence = mutableListOf<Boolean>()
        val watching = ProjectWatcher(project, generated, CoroutineScope(backgroundScope.coroutineContext + dispatcher), dispatcher, intervalInMilliseconds = 1_000)
            .start(onRootPresence = { presence += it }) { change, _ -> changes += change }
        advanceTimeBy(500)
        assertTrue(project.renameTo(File(root, "moved")))
        advanceTimeBy(3_000)
        runCurrent()
        assertEquals(listOf(false), presence)
        assertEquals(emptyList(), changes)
        assertFalse(project.exists())
        watching.close()
    }

    @Test
    fun aRootThatComesBackIsDiffedAgainstTheLastSnapshot() = runTest {
        val project = File(root, "game").apply { mkdirs() }
        File(project, ".kubriko/actors/Ball.json").apply { parentFile.mkdirs() }.writeText("{}")
        File(project, "src/commonMain/kotlin/game/Game.kt").apply { parentFile.mkdirs() }.writeText("fun main() = Unit")
        val moved = File(root, "moved")
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val changes = mutableListOf<Set<ProjectChange>>()
        val presence = mutableListOf<Boolean>()
        val watching = ProjectWatcher(project, generated, CoroutineScope(backgroundScope.coroutineContext + dispatcher), dispatcher, intervalInMilliseconds = 1_000)
            .start(onRootPresence = { presence += it }) { change, _ -> changes += change }
        advanceTimeBy(500)
        assertTrue(project.renameTo(moved))
        advanceTimeBy(1_000)
        File(moved, "src/commonMain/kotlin/game/Game.kt").writeText("fun main() = println()")
        assertTrue(moved.renameTo(project))
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf(false, true), presence)
        assertEquals(listOf(setOf(ProjectChange.SOURCES)), changes)
        watching.close()
    }

    @Test
    fun aFailureWhileHandlingAChangeDoesNotStopTheWatching() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val changes = mutableListOf<Set<ProjectChange>>()
        var failures = 0
        val reported = mutableListOf<Throwable>()
        val scope = CoroutineScope(backgroundScope.coroutineContext + dispatcher + CoroutineExceptionHandler { _, exception -> reported += exception })
        val watching = ProjectWatcher(root, generated, scope, dispatcher, intervalInMilliseconds = 1_000)
            .start { change, _ ->
                if (failures++ == 0) throw StackOverflowError("Unexpected.")
                changes += change
            }
        advanceTimeBy(500)
        write(".kubriko/actors/Ball.json", "{}")
        advanceTimeBy(1_000)
        runCurrent()
        write(".kubriko/actors/Wall.json", "{}")
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf(setOf(ProjectChange.BLOCK_TYPE_DEFINITIONS)), changes)
        assertEquals(listOf("Unexpected."), reported.map { it.message })
        watching.close()
    }
}
