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

import com.pandulapeter.kubrikoCreator.actors.store.UnsavedWrites
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.gradle.GradleBuildEvent
import com.pandulapeter.kubrikoCreator.gradle.IncrementalCompilationPolicy
import com.pandulapeter.kubrikoCreator.gradle.ProjectInspectionException
import com.pandulapeter.kubrikoCreator.project.ExpectDeclarations
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class CreatorTaskRunnerTest {
    private val rootDirectory = File("/projects/game")
    private val build = FakeProjectBuild()
    private val console = ConsoleLog()

    private lateinit var entryPoints: EntryPointChoice

    private fun TestScope.createRunner(
        rootDirectory: File = this@CreatorTaskRunnerTest.rootDirectory,
        findDesktopModulePath: suspend () -> String = { ":" },
        hasExpectDeclarations: suspend () -> Boolean = { false },
        awaitWrites: suspend () -> UnsavedWrites? = { null },
        currentTimeMillis: () -> Long = { 0L },
        areBuildFilesChanged: suspend () -> Boolean = { false },
    ): CreatorTaskRunner {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        entryPoints = EntryPointChoice(
            rootDirectory = rootDirectory,
            scope = CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext[Job]) + dispatcher),
            ioDispatcher = dispatcher,
            findEntryPoints = { desktopEntryPoints(findDesktopModulePath()) },
            onDesktopChosen = {},
        )
        return CreatorTaskRunner(
            rootDirectory = rootDirectory,
            build = build,
            entryPoints = entryPoints,
            incrementalCompilation = IncrementalCompilationPolicy(hasExpectDeclarations),
            console = console,
            awaitWrites = awaitWrites,
            currentTimeMillis = currentTimeMillis,
            areBuildFilesChanged = areBuildFilesChanged,
        )
    }

    private fun TestScope.start(runner: CreatorTaskRunner, taskName: String = SessionInitScript.CLASSPATH_TASK_NAME, properties: Map<String, String> = emptyMap()) =
        backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { runner.holding { it.runTask(taskName, properties) } }

    private val statuses get() = console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().map { it.text }

    @Test
    fun commonCodeCompilesIncrementallyUnlessTheProjectDeclaresExpectsAndAFailedBuildIsFollowedByACleanOne() = runTest {
        val root = testDirectory()
        val declarations = ExpectDeclarations(root)
        val runner = createRunner(rootDirectory = root, hasExpectDeclarations = { declarations.any() })
        val property = "-P${SessionInitScript.INCREMENTAL_COMMON_CODE_PROPERTY}"
        start(runner)
        assertContains(build.currentRun.arguments, "$property=true")
        assertFalse("--rerun-tasks" in build.currentRun.arguments)
        build.currentRun.finish(isSuccessful = false)
        start(runner)
        assertContains(build.currentRun.arguments, "$property=true")
        assertContains(build.currentRun.arguments, "--rerun-tasks")
        build.currentRun.finish(isSuccessful = true)
        start(runner)
        assertFalse("--rerun-tasks" in build.currentRun.arguments)
        build.currentRun.finish(isSuccessful = true)
        root.resolve("src/commonMain/kotlin/Platform.kt").apply { parentFile.mkdirs() }.writeText("expect fun name(): String\n")
        start(runner)
        assertContains(build.currentRun.arguments, "$property=false")
    }

    @Test
    fun aProjectWithoutADesktopModuleSaysWhyItCantBuild() = runTest {
        val result = start(createRunner(findDesktopModulePath = { throw ProjectInspectionException(ProjectProblem.NO_DESKTOP_MODULE) }))
        assertFalse(result.await())
        assertEquals(
            listOf(ConsoleEntry.Status(WorkspaceStatus.BUILDING), ConsoleEntry.Status(ProjectProblem.NO_DESKTOP_MODULE, isError = true)),
            console.lines.value.entries,
        )
        assertTrue(build.runs.isEmpty())
    }

    @Test
    fun anEntryPointTheBuildDoesntHaveIsSaidToBeMissing() = runTest {
        assertNull(createRunner().holding { it.entryPoint(EntryPoint.Kind.WEB) })
        assertEquals(ConsoleEntry.Status(WorkspaceStatus.ENTRY_POINT_MISSING, isError = true), console.lines.value.entries.last())
    }

    @Test
    fun aLookupFailingWithAnUnexpectedExceptionSaysItIsNotAGradleProject() = runTest {
        val result = start(createRunner(findDesktopModulePath = { throw IllegalStateException("Broken.") }))
        assertFalse(result.await())
        assertEquals(
            listOf(ConsoleEntry.Status(WorkspaceStatus.BUILDING), ConsoleEntry.Status(ProjectProblem.NOT_A_GRADLE_PROJECT, isError = true)),
            console.lines.value.entries,
        )
        assertTrue(build.runs.isEmpty())
    }

    @Test
    fun theGamesModuleIsntAskedFromGradleAgainWhileABuildRuns() = runTest {
        var lookupCount = 0
        val runner = createRunner(findDesktopModulePath = { ":".also { lookupCount++ } })
        val first = start(runner)
        entryPoints.onBuildFilesChanged()
        val second = start(runner)
        val warmUp = backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { runner.warmUpCompiler() }
        assertEquals(1, lookupCount, "the build that runs asked, and the others wait for it")
        build.currentRun.finish(isSuccessful = true)
        assertTrue(first.await())
        assertEquals(2, lookupCount)
        build.currentRun.finish(isSuccessful = true)
        assertTrue(second.await())
        build.currentRun.finish(isSuccessful = true)
        warmUp.await()
        assertEquals(2, lookupCount)
    }

    @Test
    fun whereTheGameIsIsAskedFromGradleOnce() = runTest {
        val lookups = mutableListOf<CompletableDeferred<String>>()
        val runner = createRunner(findDesktopModulePath = { CompletableDeferred<String>().also(lookups::add).await() })
        val path = backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { runner.holding { it.entryPoint(EntryPoint.Kind.DESKTOP)?.modulePath } }
        assertFalse(path.isCompleted)
        lookups.single().complete(":app:desktop")
        assertEquals(":app:desktop", path.await())
        assertEquals(":app:desktop", runner.holding { it.entryPoint(EntryPoint.Kind.DESKTOP)?.modulePath })
        assertEquals(1, lookups.size)
    }

    @Test
    fun buildFilesAnAgentChangedAreSaidOnlyIfItDid() = runTest {
        var areChanged = false
        val runner = createRunner(areBuildFilesChanged = { areChanged })
        runner.holding { it.reportBuildChanges() }
        assertFalse(WorkspaceStatus.BUILD_FILES_CHANGED in statuses)
        areChanged = true
        runner.holding { it.reportBuildChanges() }
        assertEquals(WorkspaceStatus.BUILD_FILES_CHANGED, statuses.last())
    }

    @Test
    fun aBuildWaitsUntilWhatTheOneBeforeItMadeIsUsedWhichNoLongerCountsAsBuilding() = runTest {
        val runner = createRunner()
        val isUsed = CompletableDeferred<Unit>()
        backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) {
            runner.holding { hold ->
                hold.runTask(SessionInitScript.CLASSPATH_TASK_NAME, emptyMap())
                hold.onBuilt()
                isUsed.await()
            }
        }
        assertEquals(1, runner.runningBuilds.value)
        build.currentRun.finish(isSuccessful = true)
        assertEquals(0, runner.runningBuilds.value)
        start(runner)
        assertEquals(1, build.runs.size)
        isUsed.complete(Unit)
        assertEquals(2, build.runs.size)
        assertEquals(1, runner.runningBuilds.value)
    }

    @Test
    fun whereTheGameIsIsntAskedFromGradleBesideABuild() = runTest {
        var lookupCount = 0
        val runner = createRunner(findDesktopModulePath = { if (++lookupCount == 1) throw IOException("Offline.") else ":app:desktop" })
        assertFalse(start(runner).await())
        val isBuilt = CompletableDeferred<Unit>()
        backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { runner.holding { isBuilt.await() } }
        val path = backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { runner.holding { it.entryPoint(EntryPoint.Kind.DESKTOP)?.modulePath } }
        assertEquals(1, lookupCount)
        isBuilt.complete(Unit)
        assertEquals(":app:desktop", path.await())
        assertEquals(2, lookupCount)
    }

    @Test
    fun cancellingDuringTheLookupIsNotReportedAsAFailure() = runTest {
        val lookup = CompletableDeferred<String>()
        val result = start(createRunner(findDesktopModulePath = { lookup.await() }))
        result.cancel()
        assertTrue(result.isCancelled)
        assertEquals(listOf(ConsoleEntry.Status(WorkspaceStatus.BUILDING)), console.lines.value.entries)
        assertTrue(build.runs.isEmpty())
    }

    @Test
    fun aBuildWaitsForTheChangesThatAreStillBeingWritten() = runTest {
        val writes = CompletableDeferred<Unit>()
        start(
            createRunner(
                awaitWrites = {
                    writes.await()
                    null
                },
            ),
        )
        assertTrue(build.runs.isEmpty())
        writes.complete(Unit)
        assertEquals(1, build.runs.size)
    }

    @Test
    fun aBuildThatWaitedForAnotherWaitsForWhatWasChangedMeanwhileToo() = runTest {
        var writes = CompletableDeferred<UnsavedWrites?>(value = null)
        val runner = createRunner(awaitWrites = { writes.await() })
        start(runner)
        start(runner)
        writes = CompletableDeferred()
        build.currentRun.finish(isSuccessful = true)
        assertEquals(1, build.runs.size, "a change made during the first build is still being written")
        writes.complete(null)
        assertEquals(2, build.runs.size)
    }

    @Test
    fun aBuildGoesAheadWithAWarningNamingWhatIsNotSaved() = runTest {
        start(createRunner(awaitWrites = { UnsavedWrites(subjects = "Ball, Wall", reason = "Locked.") }))
        assertEquals(1, build.runs.size)
        assertEquals(
            ConsoleEntry.Status(WorkspaceStatus.BUILDING_WITH_UNSAVED_TYPES, isError = true, arguments = listOf("Ball, Wall", "Locked.")),
            console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>()[1],
        )
        build.currentRun.finish(isSuccessful = true)
        start(createRunner(awaitWrites = { UnsavedWrites(subjects = null, reason = "Broken.") }))
        assertContains(
            console.lines.value.entries,
            ConsoleEntry.Status(WorkspaceStatus.BUILDING_WITH_UNWRITTEN_GENERATED_CODE, isError = true, arguments = listOf("Broken.")),
        )
    }

    @Test
    fun theBuildsTheConsoleReportsAreCountedWhileTheyRunOrWaitButNotTheWarmUp() = runTest {
        val runner = createRunner()
        start(runner)
        start(runner)
        assertEquals(2, runner.runningBuilds.value, "the second build counts while it waits for the first")
        build.currentRun.finish(isSuccessful = true)
        assertEquals(1, runner.runningBuilds.value)
        build.currentRun.finish(isSuccessful = false)
        assertEquals(0, runner.runningBuilds.value, "a failed build stops counting too")
        backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { runner.warmUpCompiler() }
        assertEquals(0, runner.runningBuilds.value, "the warm-up is silent")
    }

    @Test
    fun aCancelledBuildStopsCounting() = runTest {
        val runner = createRunner()
        val classpath = start(runner)
        assertEquals(1, runner.runningBuilds.value)
        classpath.cancel()
        assertEquals(0, runner.runningBuilds.value)
    }

    @Test
    fun twoClasspathBuildsDontOverlap() = runTest {
        val runner = createRunner()
        start(runner)
        start(runner)
        assertEquals(1, build.runs.size)
        build.currentRun.finish(isSuccessful = true)
        assertEquals(2, build.runs.size)
    }

    @Test
    fun aTaskOfAnotherModuleRunsByItsPathAfterTheClasspathBuildAndFailsLikeAnyOther() = runTest {
        val runner = createRunner(findDesktopModulePath = { ":game" })
        start(runner)
        val android = backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { runner.holding { it.runOwnTask("assembleDebug", entryPoint(EntryPoint.Kind.ANDROID, ":androidApp")) } }
        assertEquals(1, build.runs.size, "the task waits for the classpath build")
        build.currentRun.finish(isSuccessful = true)
        assertEquals(":androidApp:assembleDebug", build.currentRun.taskPath)
        build.currentRun.finish(isSuccessful = false)
        assertFalse(android.await())
        assertEquals(WorkspaceStatus.BUILD_FAILED, statuses.last())
    }

    @Test
    fun theUsersOwnPropertiesComeBeforeKubrikoCreatorsWhichTheyDoNotReplace() = runTest {
        val runner = createRunner()
        val own = listOf("-Pcheats=true", "-PkubrikoCreatorMode=other")
        val setup = entryPoint(EntryPoint.Kind.DESKTOP, ":game").copy(setup = EntryPoint.Setup("With cheats", own))
        backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { runner.holding { it.runTask("classes", mapOf("kubrikoCreatorMode" to "play"), setup) } }
        assertEquals(":game:classes", build.currentRun.taskPath)
        assertEquals(own, build.currentRun.arguments.take(2))
        assertTrue(build.currentRun.arguments.lastIndexOf("-PkubrikoCreatorMode=play") > 1)
    }

    @Test
    fun aBuildOutsideGradleWaitsForTheWritesAndTheClasspathBuild() = runTest {
        val writes = CompletableDeferred<UnsavedWrites?>()
        val runner = createRunner(awaitWrites = { writes.await() })
        val events = mutableListOf<String>()
        val outside = backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { runner.holding { events += "built"; true } }
        assertEquals(emptyList(), events, "the build waits for the writes")
        writes.complete(null)
        assertTrue(outside.await())
        assertEquals(listOf("built"), events)
        assertEquals(listOf(WorkspaceStatus.BUILDING), statuses)
    }

    @Test
    fun aProblemKeepsItsPathLineAndColumnRelativeToTheProject() = runTest {
        val outside = File.listRoots().first().resolve("outside.gradle.kts")
        start(createRunner())
        build.currentRun.onEvent(GradleBuildEvent.Problem("Unresolved reference", File(rootDirectory, "src/Ball.kt"), line = 3, column = 5))
        build.currentRun.onEvent(GradleBuildEvent.Problem("Outside", outside, line = null, column = null))
        build.currentRun.onEvent(GradleBuildEvent.Problem("Somewhere else", file = null, line = null, column = null))
        assertEquals(
            listOf(
                ConsoleEntry.Problem("Unresolved reference", "src/Ball.kt:3:5", path = "src/Ball.kt", line = 3, column = 5),
                ConsoleEntry.Problem("Outside", outside.invariantSeparatorsPath, path = outside.invariantSeparatorsPath),
                ConsoleEntry.Problem("Somewhere else", null),
            ),
            console.lines.value.entries.filterIsInstance<ConsoleEntry.Problem>(),
        )
    }

    @Test
    fun aProblemOfAProjectOpenedThroughALinkIsRelativeToTheProjectToo() = runTest {
        val directory = testDirectory().canonicalFile
        val project = File(directory, "game").apply { mkdirs() }
        val link = File(directory, "link")
        assumeTrue(runCatching { Files.createSymbolicLink(link.toPath(), project.toPath()) }.isSuccess)
        start(createRunner(rootDirectory = link))
        build.currentRun.onEvent(GradleBuildEvent.Problem("Through the link", File(link, "src/Ball.kt"), line = null, column = null))
        build.currentRun.onEvent(GradleBuildEvent.Problem("The file itself", File(project, "src/Ball.kt"), line = null, column = null))
        assertEquals(listOf("src/Ball.kt", "src/Ball.kt"), console.lines.value.entries.filterIsInstance<ConsoleEntry.Problem>().map { it.path })
    }

    @Test
    fun aCancelledBuildGradleDoesNotStopIsSaid() = runTest {
        start(createRunner())
        build.currentRun.onEvent(GradleBuildEvent.NotStopped(30.seconds))
        assertEquals(ConsoleEntry.Status(WorkspaceStatus.BUILD_NOT_STOPPED, isError = true, arguments = listOf("30")), console.lines.value.entries.last())
    }

    @Test
    fun aFailedBuildWithoutProblemsShowsTheTailOfItsOutput() = runTest {
        val result = start(createRunner())
        repeat(40) { build.currentRun.onEvent(GradleBuildEvent.Output("line $it", isError = it % 2 == 0)) }
        build.currentRun.finish(isSuccessful = false)
        assertFalse(result.await())
        assertEquals(WorkspaceStatus.BUILD_FAILED, statuses.last())
        assertEquals((10 until 40).map { "line $it" }, console.lines.value.entries.filterIsInstance<ConsoleEntry.BuildOutput>().map { it.line })
    }

    @Test
    fun onlyTheLast30OutputLinesAreShown() = runTest {
        start(createRunner())
        (1..35).forEach { build.currentRun.onEvent(GradleBuildEvent.Output("line $it", isError = false)) }
        build.currentRun.finish(isSuccessful = false)
        assertEquals(
            listOf(ConsoleEntry.Status(WorkspaceStatus.BUILDING), ConsoleEntry.Status(WorkspaceStatus.BUILD_FAILED, isError = true)) +
                (6..35).map { ConsoleEntry.BuildOutput("line $it") },
            console.lines.value.entries,
        )
    }

    @Test
    fun aFailedBuildWithProblemsShowsOnlyTheProblems() = runTest {
        start(createRunner())
        build.currentRun.onEvent(GradleBuildEvent.Output("e: noise", isError = true))
        build.currentRun.onEvent(GradleBuildEvent.Problem("Unresolved reference", file = null, line = null, column = null))
        build.currentRun.finish(isSuccessful = false)
        assertTrue(console.lines.value.entries.none { it is ConsoleEntry.BuildOutput })
    }

    @Test
    fun everyBuildCountsItsOwnProblemsWhateverTheConsoleSaysBetweenThem() = runTest {
        val runner = createRunner()
        fun report(message: String) = build.currentRun.onEvent(GradleBuildEvent.Problem(message, file = null, line = null, column = null))
        start(runner)
        report("Unresolved reference")
        report("Type mismatch")
        build.currentRun.finish(isSuccessful = false)
        console.append(ConsoleEntry.Status(WorkspaceStatus.SESSION_STOPPED))
        assertEquals(2, console.lines.value.problemCount)
        start(runner)
        assertEquals(0, console.lines.value.problemCount)
        report("Type mismatch")
        build.currentRun.finish(isSuccessful = false)
        assertEquals(1, console.lines.value.problemCount)
        assertTrue(runner.holding { true })
        assertEquals(0, console.lines.value.problemCount)
    }

    @Test
    fun aBuildWaitingForAnotherLeavesTheProblemsOfTheOneThatRunsUntilItStarts() = runTest {
        val runner = createRunner()
        fun report(message: String) = build.currentRun.onEvent(GradleBuildEvent.Problem(message, file = null, line = null, column = null))
        start(runner)
        report("Unresolved reference")
        start(runner)
        val outside = CompletableDeferred<Unit>()
        backgroundScope.async(UnconfinedTestDispatcher(testScheduler)) { runner.holding { outside.await() } }
        assertEquals(1, console.lines.value.problemCount)
        report("Type mismatch")
        assertEquals(2, console.lines.value.problemCount)
        build.currentRun.finish(isSuccessful = false)
        assertEquals(2, build.runs.size)
        assertEquals(0, console.lines.value.problemCount)
        report("Type mismatch")
        assertEquals(1, console.lines.value.problemCount)
        build.currentRun.finish(isSuccessful = false)
        assertEquals(0, console.lines.value.problemCount, "the build outside Gradle started")
    }

    @Test
    fun aSuccessfulClasspathBuildReportsItsTime() = runTest {
        val times = ArrayDeque(listOf(1_000L, 2_500L))
        val result = start(createRunner(currentTimeMillis = { times.removeFirst() }))
        build.currentRun.finish(isSuccessful = true)
        assertTrue(result.await())
        assertEquals(
            listOf(ConsoleEntry.Status(WorkspaceStatus.BUILDING), ConsoleEntry.Status(WorkspaceStatus.BUILT, arguments = listOf("1.5"))),
            console.lines.value.entries,
        )
    }

    @Test
    fun theTaskOfANestedModuleIsAddressedByItsPath() = runTest {
        start(createRunner(findDesktopModulePath = { ":app:desktop" }))
        assertEquals(":app:desktop:${SessionInitScript.CLASSPATH_TASK_NAME}", build.currentRun.taskPath)
    }

    @Test
    fun warmingUpWithoutADesktopModuleDoesNothing() = runTest {
        val runner = createRunner(findDesktopModulePath = { throw ProjectInspectionException(ProjectProblem.NO_DESKTOP_MODULE) })
        runner.warmUpCompiler()
        assertTrue(build.runs.isEmpty())
        assertTrue(console.lines.value.entries.isEmpty())
    }
}
