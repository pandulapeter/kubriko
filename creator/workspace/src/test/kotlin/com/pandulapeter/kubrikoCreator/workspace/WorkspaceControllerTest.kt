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

import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMessage
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubriko.creatorSession.protocol.SessionProtocol
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.project.UpgradeProject
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.gradle.ProjectInspectionException
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectChange
import com.pandulapeter.kubrikoCreator.project.ProjectFormat
import com.pandulapeter.kubrikoCreator.project.ProjectFormatStatus
import com.pandulapeter.kubrikoCreator.project.ProjectLock
import com.pandulapeter.kubrikoCreator.project.ProjectModule
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ProjectSnapshot
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.sceneRuntime.ClassLoaderEntryPointLoader
import com.pandulapeter.kubrikoCreator.sceneRuntime.EntryPointLoader
import com.pandulapeter.kubrikoCreator.sceneRuntime.LoadedEntryPoint
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import com.pandulapeter.kubrikoCreator.session.GameLaunch
import com.pandulapeter.kubrikoCreator.session.GameProcess
import com.pandulapeter.kubrikoCreator.session.JavaArgumentFile
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.template.ProjectUpgrader
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.FakeGitRepository
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class, EditorMutation::class)
class WorkspaceControllerTest {
    private val rootDirectory = File("/projects/game")
    private val scene = ProjectResource(
        group = ResourceGroup.SCENES,
        file = File(rootDirectory, "src/commonMain/composeResources/files/scenes/level.json"),
        relativePath = "src/commonMain/composeResources/files/scenes/level.json",
    )
    private val playClasspathFile = SessionInitScript.playClasspathFileOf(rootDirectory)
    private val build = FakeProjectBuild()
    private val channel = FakeSessionChannel()

    private fun TestScope.createController(
        findEntryPoints: suspend () -> List<EntryPoint> = { desktopEntryPoints(":") },
        ioDispatcher: CoroutineDispatcher? = null,
        scanResources: (File, ProjectSnapshot?) -> Map<ResourceGroup, List<ProjectResource>> = { _, _ -> emptyMap() },
        blockTypeRepository: FakeBlockTypeRepository? = null,
        startWatching: (onChange: (Set<ProjectChange>, ProjectSnapshot) -> Unit, onRootPresence: (Boolean) -> Unit) -> AutoCloseable = { _, _ -> AutoCloseable {} },
        rootDirectory: File = this@WorkspaceControllerTest.rootDirectory,
        entryPointLoader: EntryPointLoader = ClassLoaderEntryPointLoader(rootDirectory),
        runGame: suspend (GameLaunch, Map<String, String>) -> GameProcess.Exit = { _, _ -> GameProcess.Exit(0, emptyList()) },
        initialFormatStatus: ProjectFormatStatus = ProjectFormatStatus.Writable,
        writeDelayInMilliseconds: Long = 0,
        gitRepository: FakeGitRepository? = null,
        ownWrites: OwnWrites = OwnWrites(),
        projectLock: AutoCloseable = AutoCloseable {},
    ): WorkspaceController {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        return workspaceController(
            project = CreatorProject(rootDirectory = rootDirectory, name = "game"),
            build = build,
            sessionChannel = channel,
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = ioDispatcher ?: dispatcher,
            findEntryPoints = findEntryPoints,
            scanResources = scanResources,
            blockTypeRepository = blockTypeRepository,
            startWatching = startWatching,
            creatorKubrikoVersion = CREATOR_KUBRIKO_VERSION,
            entryPointLoader = entryPointLoader,
            runGame = runGame,
            initialFormatStatus = initialFormatStatus,
            writeDelayInMilliseconds = writeDelayInMilliseconds,
            projectLock = projectLock,
            openGitRepository = { gitRepository },
            ownWrites = ownWrites,
        )
    }

    /**
     * Plays the game once its build, which ends at once, said how to start it.
     */
    private fun WorkspaceController.playBuilt() {
        playing.play()
        playClasspathFile.writeText("kubrikoVersion=1.0.0\nlaunch.java=/java\nlaunch.mainClass=M\nlaunch.workingDir=/game\nlaunch.classpath=/game/classes\n")
        build.currentRun.finish(isSuccessful = true)
    }

    @AfterTest
    fun deletePlayClasspathFile() {
        playClasspathFile.delete()
    }

    private val WorkspaceController.statuses get() = console.value.entries.filterIsInstance<ConsoleEntry.Status>().map { it.text }

    @Test
    fun resourcesAreScannedFromTheProjectRootWhenOpened() = runTest {
        val scannedDirectories = mutableListOf<File>()
        val controller = createController(scanResources = { root, _ -> scannedDirectories += root; mapOf(ResourceGroup.SCENES to listOf(scene)) })
        assertEquals(listOf(rootDirectory), scannedDirectories)
        assertEquals(mapOf(ResourceGroup.SCENES to listOf(scene)), controller.resources.value)
    }

    @Test
    fun theProjectIsReadOnceItsFilesTypesAndPagesWereEachReadOnce() = runTest {
        val io = StandardTestDispatcher(testScheduler)
        val controller = createController(ioDispatcher = io, blockTypeRepository = FakeBlockTypeRepository(emptyList()))
        assertFalse(controller.sidebarExpansion.isProjectRead.value)
        testScheduler.runCurrent()
        assertTrue(controller.sidebarExpansion.isProjectRead.value)
    }

    @Test
    fun theLayoutFollowsTheScanSoTheScenesFolderIsTheOneItFound() = runTest {
        val root = testDirectory()
        val shared = File(root, "shared").apply { mkdirs() }
        File(shared, "build.gradle.kts").writeText("")
        val sharedScene = ProjectResource(ResourceGroup.SCENES, File(shared, "src/commonMain/composeResources/files/scenes/level.json"), "shared/src/commonMain/composeResources/files/scenes/level.json", module = "shared")
        sharedScene.file.apply { parentFile.mkdirs() }.writeText("[]")
        File(sharedScene.file.parentFile, "worlds").mkdirs()
        val controller = createController(scanResources = { _, _ -> mapOf(ResourceGroup.SCENES to listOf(sharedScene)) }, rootDirectory = root)
        assertEquals(ProjectLayout(sceneFolders = setOf("worlds"), typeModule = null, sceneModule = "shared", modules = modulesOf("shared" to false)), controller.layout.value)
    }

    @Test
    fun anUnexpectedFailureInTheBackgroundIsReportedInTheConsoleAndTheRestKeepsWorking() = runTest {
        var isFailing = false
        val controller = createController(scanResources = { _, _ -> if (isFailing) throw IllegalStateException("Broken.") else mapOf(ResourceGroup.SCENES to listOf(scene)) })
        isFailing = true
        controller.onProjectChanged(setOf(ProjectChange.SCENES))
        assertContains(controller.statuses, WorkspaceStatus.UNEXPECTED_PROBLEM)
        isFailing = false
        controller.onProjectChanged(setOf(ProjectChange.SCENES))
        assertEquals(mapOf(ResourceGroup.SCENES to listOf(scene)), controller.resources.value)
    }

    @Test
    fun nothingReadsAPartBeforeItExists() = runTest {
        val controller = createController(
            blockTypeRepository = FakeBlockTypeRepository(listOf(ActorTypeDefinition(name = "Ball"))),
            findEntryPoints = { desktopEntryPoints(":desktop") },
            gitRepository = FakeGitRepository(),
        )
        assertEquals(emptyList(), controller.console.value.entries.filterIsInstance<ConsoleEntry.Status>().filter { it.text == WorkspaceStatus.UNEXPECTED_PROBLEM })
        assertEquals(listOf("Ball"), controller.blockTypes?.types?.value?.map { it.name })
        assertEquals(SessionState.Idle, controller.playing.sessionState.value)
    }

    @Test
    fun aWatcherChangeIsScannedFromTheWatchersSnapshot() = runTest {
        val snapshots = mutableListOf<ProjectSnapshot?>()
        val controller = createController(scanResources = { _, snapshot -> snapshots += snapshot; emptyMap() })
        val snapshot = ProjectSnapshot(emptyMap())
        controller.onProjectChanged(setOf(ProjectChange.SCENES), snapshot)
        assertEquals(listOf(null, snapshot), snapshots)
    }

    @Test
    fun aWatcherSnapshotTakenBeforeOneOfCreatorsOwnWritesIsScannedByWalking() = runTest {
        val snapshots = mutableListOf<ProjectSnapshot?>()
        val ownWrites = OwnWrites()
        val controller = createController(scanResources = { _, snapshot -> snapshots += snapshot; emptyMap() }, ownWrites = ownWrites)
        val snapshot = ProjectSnapshot(emptyMap(), ownWriteGeneration = ownWrites.generation)
        ownWrites.record(File(rootDirectory, "scenes/main.json"))
        controller.onProjectChanged(setOf(ProjectChange.SCENES), snapshot)
        assertEquals(listOf<ProjectSnapshot?>(null, null), snapshots)
    }

    @Test
    fun theHealthChecksFollowTheFirstSceneChangedOutsideCreator() = runTest {
        val root = testDirectory()
        File(root, "build.gradle.kts").writeText("val gameFirstScene = providers.gradleProperty(\"game.firstScene\")\n")
        File(root, "gradle.properties").writeText("game.firstScene=main\n")
        File(root, "src/commonMain/composeResources/files/scenes/main.json").apply { parentFile.mkdirs() }.writeText("[]")
        val controller = createController(rootDirectory = root)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { controller.health.findings.collect {} }
        runCurrent()
        assertEquals(emptyList(), controller.health.findings.value?.filter { it.kind == HealthFinding.Kind.FIRST_SCENE_MISSING })
        File(root, "gradle.properties").writeText("game.firstScene=intro\n")
        controller.onProjectChanged(setOf(ProjectChange.GAME_SETTINGS))
        advanceTimeBy(ProjectHealth.DEBOUNCE_IN_MILLISECONDS + 1)
        runCurrent()
        assertEquals(
            listOf(HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("intro"))),
            controller.health.findings.value?.filter { it.kind == HealthFinding.Kind.FIRST_SCENE_MISSING },
        )
    }

    @Test
    fun playBuildsTheRootModuleAndStartsTheGameAsTheBuildSays() = runTest {
        val games = mutableListOf<Pair<GameLaunch, Map<String, String>>>()
        val controller = createController(
            runGame = { launch, properties ->
                games += launch to properties
                awaitCancellation()
            },
        )
        controller.playBuilt()
        assertEquals(":${SessionInitScript.CLASSPATH_TASK_NAME}", build.runs.single().taskPath)
        val arguments = build.currentRun.arguments
        assertEquals(SessionInitScript.file.absolutePath, arguments[arguments.indexOf("--init-script") + 1])
        assertTrue(File(arguments[arguments.indexOf("--init-script") + 1]).isFile)
        assertContains(arguments, "-PkubrikoCreatorMode=classpath")
        assertEquals(
            listOf(GameLaunch(File("/java"), "M", File("/game"), emptyList(), listOf(File("/game/classes"))) to mapOf("kubriko.creator.port" to "${channel.port}", "kubriko.creator.logging" to "true")),
            games,
        )
        assertEquals(PlayTarget.DESKTOP, assertIs<SessionState.Starting>(controller.playing.sessionState.value).target)
        assertEquals(listOf(WorkspaceStatus.BUILDING, WorkspaceStatus.BUILT), controller.statuses)
    }

    @Test
    fun everyLaunchWaitsForASessionOfItsOwn() = runTest {
        val controller = createController()
        controller.playing.play()
        assertEquals(1, channel.expectedSessions)
        controller.playing.play()
        assertEquals(2, channel.expectedSessions, "restarting the game goes through play() as well")
    }

    @Test
    fun theDesktopModuleIsAskedForAgainAfterALookupThatFailed() = runTest {
        var lookups = 0
        val controller = createController(
            findEntryPoints = {
                lookups++
                if (lookups == 1) throw ProjectInspectionException(ProjectProblem.NO_DESKTOP_MODULE) else desktopEntryPoints(":")
            },
        )
        controller.playing.play()
        assertTrue(build.runs.isEmpty())
        assertEquals(1, lookups, "the next lookup waits until it is needed, so it reads the files as they are then")
        controller.playing.play()
        assertEquals(1, build.runs.size)
    }

    @Test
    fun theChosenGameModuleIsBuiltAndBuildFileChangesAskForTheModulesAgain() = runTest {
        var lookups = 0
        val controller = createController(findEntryPoints = { lookups++; desktopEntryPoints(":app:desktop", ":editor:model") }, rootDirectory = testDirectory())
        controller.entryPoints.choose(desktopEntryPoints(":app:desktop", ":editor:model").last())
        controller.playing.play()
        assertEquals(":editor:model:${SessionInitScript.CLASSPATH_TASK_NAME}", build.currentRun.taskPath)
        controller.onProjectChanged(setOf(ProjectChange.MODULES))
        assertEquals(1, lookups, "the modules are asked for again only once a build needs them")
        build.currentRun.finish(isSuccessful = true)
        controller.playing.play()
        assertEquals(2, lookups)
        assertEquals(listOf(":editor:model:${SessionInitScript.CLASSPATH_TASK_NAME}", ":editor:model:${SessionInitScript.CLASSPATH_TASK_NAME}"), build.runs.map { it.taskPath })
    }

    @Test
    fun aBuildWaitsForTheBlockTypeChangesThatAreStillBeingWritten() = runTest {
        val repository = FakeBlockTypeRepository()
        val controller = createController(blockTypeRepository = repository, writeDelayInMilliseconds = 100)
        advanceTimeBy(101)
        repository.writes.clear()
        assertNull(controller.creation.createActorType("Player"))
        controller.playing.play()
        assertTrue(build.runs.isEmpty())
        advanceTimeBy(101)
        assertEquals(listOf("save Player", "regenerate"), repository.writes)
        assertEquals(1, build.runs.size)
    }

    @Test
    fun creatorsOwnSaveRefreshesGit() = runTest {
        val gitRepository = FakeGitRepository()
        val controller = createController(blockTypeRepository = FakeBlockTypeRepository(), writeDelayInMilliseconds = 100, gitRepository = gitRepository)
        advanceTimeBy(101)
        val statusCalls = gitRepository.statusCalls
        assertNull(controller.creation.createActorType("Player"))
        assertEquals(statusCalls, gitRepository.statusCalls)
        advanceTimeBy(101)
        assertTrue(gitRepository.statusCalls > statusCalls)
    }

    @Test
    fun aGameWaitsForTheSceneEditorsClasspathBuildAndThenBuildsItsOwn() = runTest {
        val controller = createController()
        controller.sceneEditing.prepare()
        controller.playing.play()
        assertEquals(1, build.runs.size, "the game's build waits for the Scene editor's")
        build.currentRun.finish(isSuccessful = true)
        assertEquals(listOf(":${SessionInitScript.CLASSPATH_TASK_NAME}", ":${SessionInitScript.CLASSPATH_TASK_NAME}"), build.runs.map { it.taskPath })
        assertContains(build.currentRun.arguments, "-PkubrikoCreatorClasspathFile=${SessionInitScript.playClasspathFileOf(rootDirectory).absolutePath}")
    }

    @Test
    fun closingWritesWhatIsPendingBeforeTheBuildIsReleased() = runTest {
        val repository = FakeBlockTypeRepository()
        val controller = createController(blockTypeRepository = repository, ioDispatcher = StandardTestDispatcher(testScheduler))
        controller.close()
        assertFalse(build.isClosed)
        runCurrent()
        assertEquals(listOf("regenerate"), repository.writes)
        assertTrue(build.isClosed)
    }

    @Test
    fun closingWaitsForADispatchedSceneChange() = runTest {
        val root = testDirectory()
        val controller = createController(rootDirectory = root, ioDispatcher = StandardTestDispatcher(testScheduler))
        runCurrent()
        controller.commands.dispatch(Invocation(CreateScene, CreateScene.Input("level")))
        val closing = controller.close()
        assertFalse(controller.scenes.fileOf("level").isFile)
        runCurrent()
        assertTrue(closing.isCompleted)
        assertTrue(controller.scenes.fileOf("level").isFile)
        assertEquals(emptyList(), controller.statuses.filter { it == WorkspaceStatus.UNEXPECTED_PROBLEM })
    }

    @Test
    fun aGoneFolderRejectsChangesUntilItIsBackAndThenWritesAtOnce() = runTest {
        var onRootPresence: (Boolean) -> Unit = {}
        val repository = FakeBlockTypeRepository()
        val controller = createController(blockTypeRepository = repository, startWatching = { _, presence -> onRootPresence = presence; AutoCloseable {} })
        repository.failingNames += "Player"
        assertNull(controller.creation.createActorType("Player"))
        val scene = Invocation(CreateScene, CreateScene.Input("level"))
        onRootPresence(false)
        assertTrue(controller.isFolderGone.value)
        assertEquals(Rejection(ProjectProblem.FOLDER_GONE, rootDirectory.path), controller.commands.validate(scene))
        repository.failingNames.clear()
        onRootPresence(true)
        runCurrent()
        assertFalse(controller.isFolderGone.value)
        assertNull(controller.commands.validate(scene))
        assertContains(repository.writes, "save Player", "written before the retry's delay")
    }

    @Test
    fun closingWithTheFolderGoneDoesNotWaitForWrites() = runTest {
        var onRootPresence: (Boolean) -> Unit = {}
        val repository = FakeBlockTypeRepository()
        val controller = createController(blockTypeRepository = repository, startWatching = { _, presence -> onRootPresence = presence; AutoCloseable {} })
        repository.failingNames += "Player"
        assertNull(controller.creation.createActorType("Player"))
        onRootPresence(false)
        val closing = controller.close()
        runCurrent()
        assertTrue(closing.isCompleted)
        assertTrue(build.isClosed)
    }

    @Test
    fun closeWaitsForARetryThatSucceeds() = runTest {
        val repository = FakeBlockTypeRepository()
        val controller = createController(blockTypeRepository = repository)
        repository.failingNames += "Player"
        assertNull(controller.creation.createActorType("Player"))
        val closing = controller.close()
        repository.failingNames.clear()
        advanceTimeBy(2_001)
        assertContains(repository.writes, "save Player")
        assertTrue(closing.isCompleted)
        assertTrue(build.isClosed)
    }

    @Test
    fun closeGivesUpOnAWriteThatKeepsFailingAfterTenSeconds() = runTest {
        val repository = FakeBlockTypeRepository()
        val controller = createController(blockTypeRepository = repository)
        repository.failingNames += "Player"
        assertNull(controller.creation.createActorType("Player"))
        val closing = controller.close()
        advanceTimeBy(9_999)
        assertFalse(closing.isCompleted)
        advanceTimeBy(2)
        assertTrue(closing.isCompleted)
        assertTrue(build.isClosed)
    }

    @Test
    fun aBuildWhileATypeCannotBeSavedWarnsAndStillRuns() = runTest {
        val repository = FakeBlockTypeRepository()
        val controller = createController(blockTypeRepository = repository)
        repository.failingNames += "Player"
        assertNull(controller.creation.createActorType("Player"))
        controller.playing.play()
        assertContains(controller.console.value.entries, ConsoleEntry.Status(WorkspaceStatus.BUILDING_WITH_UNSAVED_TYPES, isError = true, arguments = listOf("Player", "Locked.")))
        assertEquals(1, build.runs.size)
    }

    @Test
    fun theCompilerIsWarmedUpSilentlyOnceThePreparedClassesAreLoadedAndASessionWaitsForIt() = runTest {
        val entryPoint = object : CreatorEntryPoint {
            override fun createSerializationManager() = throw NotImplementedError()
        }
        val controller = createController(entryPointLoader = { LoadedEntryPoint(entryPoint = entryPoint, close = {}) })
        controller.sceneEditing.prepare()
        SessionInitScript.classpathFileOf(rootDirectory).writeText("kubrikoVersion=$CREATOR_KUBRIKO_VERSION\n")
        build.currentRun.finish(isSuccessful = true)
        assertEquals(listOf(":${SessionInitScript.CLASSPATH_TASK_NAME}", ":${SessionInitScript.WARM_UP_TASK_NAME}"), build.runs.map { it.taskPath })
        assertContains(build.currentRun.arguments, "-PkubrikoCreatorMode=warmUp")
        val console = controller.console.value.entries
        controller.playing.play()
        assertEquals(2, build.runs.size)
        build.currentRun.finish(isSuccessful = false)
        assertEquals(":${SessionInitScript.CLASSPATH_TASK_NAME}", build.currentRun.taskPath)
        assertFalse("--rerun-tasks" in build.currentRun.arguments, "a failed warm-up doesn't make the next build a clean one")
        assertEquals(console + ConsoleEntry.Status(WorkspaceStatus.BUILDING), controller.console.value.entries)
    }

    @Test
    fun aGameTheBuildSaysHowToLaunchIsPlayedWithoutGradleFromTheChosenScene() = runTest {
        try {
            val launches = mutableListOf<Pair<GameLaunch, Map<String, String>>>()
            val exit = CompletableDeferred<GameProcess.Exit>()
            val controller = createController(runGame = { launch, properties -> launches += launch to properties; exit.await() })
            controller.playing.play(start = GameStart(scene = "levels/1-1"))
            playClasspathFile.writeText("kubrikoVersion=1.0.0\n/game/classes\nlaunch.java=/jdk/bin/java\nlaunch.mainClass=game.MainKt\nlaunch.workingDir=/game\nlaunch.classpath=/game/classes\n")
            build.currentRun.finish(isSuccessful = true)
            assertEquals(1, build.runs.size, "Gradle doesn't start the game")
            val (launch, properties) = launches.single()
            assertEquals(GameLaunch(File("/jdk/bin/java"), "game.MainKt", File("/game"), emptyList(), listOf(File("/game/classes"))), launch)
            assertEquals(mapOf("kubriko.creator.port" to channel.port.toString(), "kubriko.creator.logging" to "true", "kubriko.creator.scene" to "levels/1-1"), properties)
            exit.complete(GameProcess.Exit(1, listOf("Exception in thread \"main\"")))
            assertEquals(WorkspaceStatus.GAME_FAILED, controller.statuses.last())
            assertEquals(ConsoleEntry.BuildOutput("Exception in thread \"main\""), controller.console.value.entries.last())
            assertEquals(SessionState.Idle, controller.playing.sessionState.value)
        } finally {
            playClasspathFile.delete()
        }
    }

    @Test
    fun closingWaitsUntilTheGameHasStopped() = runTest {
        try {
            val stopped = CompletableDeferred<Unit>()
            val controller = createController(
                runGame = { _, _ ->
                    try {
                        awaitCancellation()
                    } finally {
                        withContext(NonCancellable) { stopped.await() }
                    }
                },
            )
            controller.playing.play()
            playClasspathFile.writeText("kubrikoVersion=1.0.0\nlaunch.java=/java\nlaunch.mainClass=M\nlaunch.workingDir=/game\nlaunch.classpath=/game/classes\n")
            build.currentRun.finish(isSuccessful = true)
            val closing = controller.close()
            runCurrent()
            assertFalse(closing.isCompleted)
            stopped.complete(Unit)
            runCurrent()
            assertTrue(closing.isCompleted)
        } finally {
            playClasspathFile.delete()
        }
    }

    @Test
    fun closingGivesUpOnAGameThatDoesNotStopAndStillWaitsForTheWrites() = runTest {
        try {
            val repository = FakeBlockTypeRepository()
            val released = CompletableDeferred<Unit>()
            val controller = createController(
                blockTypeRepository = repository,
                runGame = { _, _ ->
                    try {
                        awaitCancellation()
                    } finally {
                        withContext(NonCancellable) { released.await() }
                    }
                },
            )
            controller.playing.play()
            playClasspathFile.writeText("kubrikoVersion=1.0.0\nlaunch.java=/java\nlaunch.mainClass=M\nlaunch.workingDir=/game\nlaunch.classpath=/game/classes\n")
            build.currentRun.finish(isSuccessful = true)
            repository.failingNames += "Player"
            assertNull(controller.creation.createActorType("Player"))
            val closing = controller.close()
            advanceTimeBy(CLOSE_GAME_TIMEOUT_IN_MILLISECONDS + 1)
            assertFalse(closing.isCompleted, "the write is still given its retries")
            advanceTimeBy(CLOSE_WRITE_TIMEOUT_IN_MILLISECONDS)
            assertTrue(closing.isCompleted)
            assertTrue(build.isClosed)
            released.complete(Unit)
        } finally {
            playClasspathFile.delete()
        }
    }

    @Test
    fun aGameThatCantBeStartedSaysWhyInTheConsole() = runTest {
        try {
            val controller = createController(runGame = { _, _ -> throw IOException("Cannot run program \"/java\"") })
            controller.playing.play()
            playClasspathFile.writeText("kubrikoVersion=1.0.0\nlaunch.java=/java\nlaunch.mainClass=M\nlaunch.workingDir=/game\nlaunch.classpath=/game/classes\n")
            build.currentRun.finish(isSuccessful = true)
            assertEquals(WorkspaceStatus.GAME_NOT_STARTED, controller.statuses.last())
            assertEquals(SessionState.Idle, controller.playing.sessionState.value)
        } finally {
            playClasspathFile.delete()
        }
    }

    @Test
    fun stoppingAGamePlayedWithoutGradleStopsItsProcess() = runTest {
        try {
            var isStopped = false
            val controller = createController(
                runGame = { _, _ ->
                    try {
                        awaitCancellation()
                    } finally {
                        isStopped = true
                    }
                },
            )
            controller.playing.play()
            playClasspathFile.writeText("kubrikoVersion=1.0.0\nlaunch.java=/java\nlaunch.mainClass=M\nlaunch.workingDir=/game\nlaunch.classpath=/game/classes\n")
            build.currentRun.finish(isSuccessful = true)
            controller.playing.stop()
            assertTrue(isStopped)
            assertEquals(SessionState.Idle, controller.playing.sessionState.value)
        } finally {
            playClasspathFile.delete()
        }
    }

    @Test
    fun aGameStartedWithHotReloadGetsTheChangesMadeWhileItPlays() = runTest {
        val root = createTempDirectory().toFile()
        val playClasspathFile = SessionInitScript.playClasspathFileOf(root)
        val classpathFile = SessionInitScript.classpathFileOf(root)
        try {
            val classes = File(root, "build/classes").apply { mkdirs() }
            val argumentFile = File(root, "build/run/game.argfile").apply { parentFile.mkdirs() }
            argumentFile.writeText(JavaArgumentFile.format(listOf("-javaagent:/libs/agent.jar", "-cp", File(root, "build/run/classes").path, "game.MainKt")))
            val launches = mutableListOf<GameLaunch>()
            val controller = createController(rootDirectory = root, runGame = { launch, _ -> launches += launch; awaitCancellation() })
            controller.playing.play()
            assertContains(build.currentRun.arguments, "-PkubrikoCreatorHotReload=true")
            playClasspathFile.writeText(
                "kubrikoVersion=1.0.0\n${classes.path}\nlaunch.java=/jdk/bin/java\nlaunch.mainClass=game.MainKt\nlaunch.workingDir=${root.path}\n" +
                    "launch.classpath=${classes.path}\nlaunch.hotJava=/jbr/bin/java\nlaunch.hotArgumentFile=${argumentFile.path}\n" +
                    "launch.hotReloadTask=hotReloadDesktopMain\nlaunch.hotLibrary=/libs/session.jar\n",
            )
            build.currentRun.finish(isSuccessful = true)
            val launch = launches.single()
            assertEquals(File("/jbr/bin/java"), launch.java)
            assertEquals(listOf(File(root, "build/run/classes"), File("/libs/session.jar")), launch.classpath)
            assertEquals("hotReloadDesktopMain", launch.reloadTaskName)
            channel.receive(SessionMessage.Hello(protocolVersion = SessionProtocol.VERSION, mode = SessionMode.PLAY))
            controller.onProjectChanged(setOf(ProjectChange.SOURCES))
            assertEquals(":${SessionInitScript.CLASSPATH_TASK_NAME}", build.currentRun.taskPath)
            classpathFile.writeText("kubrikoVersion=1.0.0\n${classes.path}\n")
            build.currentRun.finish(isSuccessful = true)
            assertEquals(":hotReloadDesktopMain", build.currentRun.taskPath)
            build.currentRun.finish(isSuccessful = true)
            assertContains(controller.statuses, WorkspaceStatus.GAME_RELOADED)
            assertEquals(1, launches.size)
        } finally {
            playClasspathFile.delete()
            classpathFile.delete()
            root.deleteRecursively()
        }
    }

    @Test
    fun aFailedBuildStartsNoGame() = runTest {
        val controller = createController()
        controller.playing.play()
        build.currentRun.finish(isSuccessful = false)
        assertEquals(1, build.runs.size)
        assertEquals(SessionState.Idle, controller.playing.sessionState.value)
    }

    @Test
    fun playingFromASceneInAProjectThatNeedsAnUpgradeSaysItMayStartElsewhere() = runTest {
        val root = createTempDirectory().toFile()
        try {
            File(root, ".kubriko").mkdirs()
            File(root, ".kubriko/project.json").writeText("""{ "packageName": "com.example.game", "templateVersion": 6 }""")
            File(root, "gradle.properties").writeText("org.gradle.caching=true\norg.gradle.configuration-cache=true\n")
            File(root, "src/desktopMain/kotlin/com/example/game/Main.kt").apply { parentFile.mkdirs() }.writeText("fun main() {\n    KubrikoWiring.isLoggingEnabled = true\n}\n")
            val controller = createController(rootDirectory = root)
            controller.playing.play()
            assertTrue(WorkspaceStatus.PLAY_FROM_SCENE_NEEDS_UPGRADE !in controller.statuses)
            controller.playing.play(start = GameStart(scene = "main"))
            assertContains(controller.statuses, WorkspaceStatus.PLAY_FROM_SCENE_NEEDS_UPGRADE)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun theConsoleKeepsOnlyTheMostRecentEntries() = runTest {
        val controller = createController()
        repeat(2_100) { channel.receive(SessionMessage.Failure(message = "$it")) }
        assertEquals(2_000, controller.console.value.entries.size)
        assertEquals(ConsoleEntry.SessionFailure("2099"), controller.console.value.entries.last())
    }

    @Test
    fun clearingEmptiesTheConsole() = runTest {
        val controller = createController()
        channel.receive(SessionMessage.Failure(message = "x"))
        controller.clearConsole()
        assertTrue(controller.console.value.entries.isEmpty())
    }

    @Test
    fun closingStopsTheSessionAndReleasesTheBuildAndTheChannel() = runTest {
        var isStopped = false
        val controller = createController(
            runGame = { _, _ ->
                try {
                    awaitCancellation()
                } finally {
                    isStopped = true
                }
            },
        )
        controller.playBuilt()
        assertFalse(isStopped)
        controller.close()
        assertTrue(isStopped)
        assertTrue(build.isClosed)
        assertTrue(channel.isClosed)
    }

    @Test
    fun closingWritesTheChoicesJustMade() = runTest {
        val root = testDirectory()
        val controller = createController(rootDirectory = root, ioDispatcher = StandardTestDispatcher(testScheduler))
        runCurrent()
        controller.playing.playTargets.choose(PlayTarget.DESKTOP)
        controller.sidebarExpansion.save(mapOf("module:game" to false))
        controller.customEventsExpansion.save(mapOf("|folders:CUSTOM_EVENTS|combat" to false))
        controller.close()
        runCurrent()
        val local = File(root, LocalProjectStore.FOLDER)
        assertTrue(File(local, PlayTargetChoice.FILE_NAME).isFile)
        assertEquals("""{"choices":{"module:game":false}}""", File(local, SidebarFolderExpansion.FILE_NAME).readText().filterNot { it.isWhitespace() })
        assertEquals("""{"choices":{"|folders:CUSTOM_EVENTS|combat":false}}""", File(local, SidebarFolderExpansion.CUSTOM_EVENTS_FILE_NAME).readText().filterNot { it.isWhitespace() })
    }

    /**
     * Opens the project in [root], whose files are scanned as the app scans them, with the block types [types].
     */
    private fun TestScope.openProject(root: File, types: List<String> = listOf("Ball"), ioDispatcher: CoroutineDispatcher? = null) = createController(
        rootDirectory = root,
        scanResources = { directory, snapshot -> ResourceScanner.scan(directory, snapshot = snapshot) },
        blockTypeRepository = FakeBlockTypeRepository(types.map { ActorTypeDefinition(name = it) }),
        ioDispatcher = ioDispatcher,
    )

    private fun TestScope.closeProject(controller: WorkspaceController) {
        controller.close()
        runCurrent()
    }

    @Test
    fun aProjectClosedAndOpenedAgainShowsWhatItShowedForAsLongAsThatIsThere() = runTest {
        val root = testDirectory()
        val resources = File(root, "src/commonMain/composeResources")
        val scene = File(resources, "files/scenes/caves/level.json")
        val sprite = File(resources, "drawable/ball.png")
        val document = File(root, "docs/notes.md")
        val page = File(root, "screenplay/hero.md")
        listOf(scene to "[]", sprite to "", document to "# Notes\n", page to "# The hero\n").forEach { (file, text) -> file.apply { parentFile.mkdirs() }.writeText(text) }
        mapOf(
            WorkspaceSelection.Scene("caves/level") to scene,
            WorkspaceSelection.Sprite("drawable/ball.png") to sprite,
            WorkspaceSelection.Document("docs/notes.md") to document,
            WorkspaceSelection.Page("hero") to page,
        ).forEach { (place, file) ->
            closeProject(openProject(root).apply { selection.show(place) })
            val reopened = openProject(root)
            assertEquals(place, reopened.selection.current.value)
            closeProject(reopened)
            assertTrue(file.delete())
            val withoutIt = openProject(root)
            assertEquals(WorkspaceSelection.None, withoutIt.selection.current.value, "$place is gone")
            closeProject(withoutIt)
        }
    }

    @Test
    fun aTypeDeletedWhileTheProjectWasClosedLeavesTheCenterEmpty() = runTest {
        val root = testDirectory()
        closeProject(openProject(root).apply { selection.show(WorkspaceSelection.BlockType("Ball")) })
        val withoutIt = openProject(root, types = listOf("Paddle"))
        assertEquals(WorkspaceSelection.None, withoutIt.selection.current.value)
        closeProject(withoutIt)
        assertEquals(WorkspaceSelection.BlockType("Ball"), openProject(root).selection.current.value)
    }

    @Test
    fun whatTheUserOpensWhileTheProjectIsReadIsNotReplacedByWhatWasOpenLast() = runTest {
        val root = testDirectory()
        closeProject(openProject(root).apply { selection.show(WorkspaceSelection.BlockType("Ball")) })
        val reopened = openProject(root, ioDispatcher = StandardTestDispatcher(testScheduler))
        reopened.selection.openGameMap()
        runCurrent()
        assertEquals(WorkspaceSelection.GameMap, reopened.selection.current.value)
    }

    @Test
    fun aProjectClosedWithNothingOpenOpensOnNothing() = runTest {
        val root = testDirectory()
        val controller = openProject(root)
        controller.selection.show(WorkspaceSelection.BlockType("Ball"))
        controller.selection.clear()
        closeProject(controller)
        assertEquals(WorkspaceSelection.None, openProject(root).selection.current.value)
    }

    @Test
    fun closingReleasesTheLockWithoutWaitingForGradleToStop() = runTest {
        val root = testDirectory()
        val lock = assertNotNull(ProjectLock.acquire(root))
        var wasBuildOpenWhenReleased: Boolean? = null
        val controller = createController(
            rootDirectory = root,
            projectLock = {
                wasBuildOpenWhenReleased = !build.isClosed
                lock.close()
            },
        )
        assertNull(ProjectLock.acquire(root))
        controller.close()
        assertEquals(true, wasBuildOpenWhenReleased)
        assertTrue(build.isClosed)
        assertNotNull(ProjectLock.acquire(root)).close()
    }

    @Test
    fun cuttingASpriteIntoFramesRegeneratesTheTypesOnceAndOnlyWhenItChanges() = runTest {
        val root = createTempDirectory().toFile()
        try {
            val repository = FakeBlockTypeRepository()
            val controller = createController(blockTypeRepository = repository, rootDirectory = root)
            advanceTimeBy(1_000)
            repository.writes.clear()
            controller.commands.context.spriteFolders.setSheet("bat", SpriteSheet(frameWidth = 8, frameHeight = 8, frameCount = 2, framesPerRow = 2))
            advanceTimeBy(1_000)
            assertEquals(listOf("regenerate"), repository.writes)
            controller.commands.context.spriteFolders.refresh()
            advanceTimeBy(1_000)
            assertEquals(listOf("regenerate"), repository.writes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun actorTypesAreOnlyAvailableToProjectsThatOptedIn() = runTest {
        assertNull(createController().blockTypes)
        assertNotNull(createController(blockTypeRepository = FakeBlockTypeRepository()).blockTypes)
    }

    @Test
    fun savingAnActorTypeDoesntRescanTheResourcesWhichLeaveItsGeneratedCodeOut() = runTest {
        var scanCount = 0
        val controller = createController(scanResources = { _, _ -> scanCount++; emptyMap() }, blockTypeRepository = FakeBlockTypeRepository())
        assertEquals(1, scanCount)
        assertNull(controller.creation.createActorType("Player"))
        assertEquals(1, scanCount)
        assertEquals("Player", controller.blockTypes!!.selectedName.value)
    }

    @Test
    fun creatingAnActorOrManagerTypeClosesTheSceneShownAndSelectsTheType() = runTest {
        val controller = createController(blockTypeRepository = FakeBlockTypeRepository())
        controller.sceneEditing.open(scene)
        assertNull(controller.creation.createActorType("Player"))
        assertEquals(SceneEditingState.Closed, controller.sceneEditing.state.value)
        assertEquals("Player", controller.blockTypes!!.selectedName.value)
        assertEquals(WorkspaceSelection.BlockType("Player"), controller.selection.current.value)
        controller.sceneEditing.open(scene)
        assertNull(controller.creation.createManagerType("Game"))
        assertEquals(SceneEditingState.Closed, controller.sceneEditing.state.value)
        assertEquals("Game", controller.blockTypes.selectedName.value)
        assertEquals(WorkspaceSelection.BlockType("Game"), controller.selection.current.value)
    }

    @Test
    fun creatingAStorylineMakesAManagerTypeWithAFirstBeatInOneStepAndShowsTheStory() = runTest {
        val controller = createController(blockTypeRepository = FakeBlockTypeRepository())
        controller.sceneEditing.open(scene)
        assertNull(controller.creation.createStoryline("Quest"))
        assertEquals(SceneEditingState.Closed, controller.sceneEditing.state.value)
        assertEquals(WorkspaceSelection.Story, controller.selection.current.value)
        assertEquals(RevealedPlace.Storyline("Quest"), controller.selection.revealed.value?.place)
        assertNull(controller.creation.createStoryline("Rumors"))
        val types = controller.blockTypes!!.types
        assertEquals(
            mapOf("Quest" to listOf(EventDefinition(EventType.BEAT, name = "Beat")), "Rumors" to listOf(EventDefinition(EventType.BEAT, name = "Beat2"))),
            types.value.associate { it.name to it.events },
        )
        assertEquals(Rejection(NameProblem.TYPE_TAKEN), controller.creation.createStoryline("Quest"))
        controller.commands.undo()
        assertEquals(listOf("Quest"), types.value.map { it.name })
        controller.commands.undo()
        assertEquals(emptyList(), types.value)
    }

    @Test
    fun aFailedActorTypeSaveIsReportedInTheConsole() = runTest {
        val controller = createController(blockTypeRepository = FakeBlockTypeRepository().apply { isFailing = true })
        controller.clearConsole()
        controller.creation.createActorType("Player")
        assertEquals(listOf(ConsoleEntry.Status(WorkspaceStatus.BLOCK_TYPE_NOT_SAVED, isError = true, arguments = listOf("Player", "Disk full."))), controller.console.value.entries)
    }

    @Test
    fun openingAProjectNamesEachTypeWhoseKotlinBlocksRelyOnWhatTheEventFunctionsChanged() = runTest {
        val kotlin = { code: String -> EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin(code))) }
        val repository = FakeBlockTypeRepository(
            listOf(
                ActorTypeDefinition(name = "Ball", events = listOf(kotlin("return"), kotlin("if (score > 0f) return"))),
                ActorTypeDefinition(name = "Paddle", events = listOf(kotlin("velocity = SceneOffset.Zero"))),
            ),
        )
        val controller = createController(blockTypeRepository = repository)
        runCurrent()
        assertEquals(
            listOf(ConsoleEntry.Status(WorkspaceStatus.KOTLIN_BLOCK_SCOPE_CHANGED, isError = true, arguments = listOf("Ball"))),
            controller.console.value.entries.filter { it is ConsoleEntry.Status && it.text == WorkspaceStatus.KOTLIN_BLOCK_SCOPE_CHANGED },
        )
    }

    @Test
    fun anActorTypeNameThatCantBeUsedIsExplainedAndCreatesNothing() = runTest {
        val controller = createController(blockTypeRepository = FakeBlockTypeRepository())
        assertEquals(NameProblem.TYPE_FIRST_CHARACTER, controller.creation.createActorType("ball game")?.reason)
        assertTrue(controller.blockTypes!!.actorTypes.value.isEmpty())
        assertNull(controller.commands.history.value.nextUndoCommandName)
    }

    @Test
    fun aSceneNameThatCantBeUsedIsExplainedAndCreatesNothing() = runTest {
        val controller = createController()
        assertEquals(NameProblem.SCENE_CHARACTERS, controller.creation.createScene("my level")?.reason)
        assertNull(controller.commands.history.value.nextUndoCommandName)
    }

    @Test
    fun rejectedUndoStepsAreReportedInTheConsole() = runTest {
        val repository = FakeBlockTypeRepository()
        val controller = createController(blockTypeRepository = repository)
        controller.creation.createActorType("Player")
        repository.stored.clear()
        controller.onProjectChanged(setOf(ProjectChange.BLOCK_TYPE_DEFINITIONS))
        controller.clearConsole()
        controller.commands.undo()
        assertEquals(listOf(ConsoleEntry.Status(CommandProblem.CHANGED_OUTSIDE, isError = true, arguments = listOf("Player"))), controller.console.value.entries)
    }

    @Test
    fun theProjectIsWatchedUntilTheWorkspaceCloses() = runTest {
        var isWatching = false
        val controller = createController(startWatching = { _, _ -> isWatching = true; AutoCloseable { isWatching = false } })
        assertTrue(isWatching)
        controller.close()
        assertFalse(isWatching)
    }

    @Test
    fun changedSourcesRescanTheResources() = runTest {
        var scanCount = 0
        val controller = createController(scanResources = { _, _ -> scanCount++; emptyMap() })
        controller.onProjectChanged(setOf(ProjectChange.SOURCES))
        controller.onProjectChanged(setOf(ProjectChange.SCENES))
        assertEquals(3, scanCount)
    }

    @Test
    fun changedScenesRegenerateTheCodeSinceTheirMusicDecidesWhetherTheGamePlaysAudio() = runTest {
        val root = createTempDirectory().toFile()
        try {
            val repository = FakeBlockTypeRepository()
            val controller = createController(blockTypeRepository = repository, rootDirectory = root)
            repository.writes.clear()
            controller.onProjectChanged(setOf(ProjectChange.SCENES))
            assertEquals(listOf("regenerate"), repository.writes)
            assertNull(controller.creation.createScene("level2"))
            assertEquals(listOf("regenerate", "regenerate"), repository.writes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun changedDefinitionsAreReloaded() = runTest {
        val repository = FakeBlockTypeRepository()
        val controller = createController(blockTypeRepository = repository)
        repository.stored["Ball"] = com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition(name = "Ball")
        controller.onProjectChanged(setOf(ProjectChange.BLOCK_TYPE_DEFINITIONS))
        assertEquals(listOf("Ball"), controller.blockTypes!!.actorTypes.value.map { it.name })
    }

    @Test
    fun theTemplateUpgradeIsCheckedWhenOpenedAndWhenSourcesChange() = runTest {
        val root = createTempDirectory().toFile()
        try {
            File(root, ".kubriko").mkdirs()
            File(root, ".kubriko/project.json").writeText("""{ "packageName": "com.example.game" }""")
            File(root, "gradle.properties").writeText(
                "org.gradle.caching=true\norg.gradle.configuration-cache=true\n" +
                    "game.name=Game\ngame.versionName=1.0.0\ngame.versionNumber=1\ngame.applicationId=com.example.game\ngame.vendor=\ngame.description=\n" +
                    "game.firstScene=main\ngame.aspectRatio=dynamic\ngame.viewportWidth=1920\ngame.viewportHeight=1080\ngame.frameRate=60\n",
            )
            File(root, "gradle").mkdirs()
            File(root, "gradle/libs.versions.toml").writeText("[versions]\nkubriko = \"0.10.1\"\n")
            File(root, "build.gradle.kts").writeText("val keys = listOf(\"game.name\", \"game.firstScene\") // For commonMain.\n")
            val game = File(root, "src/commonMain/kotlin/com/example/game/Game.kt").apply { parentFile.mkdirs() }
            game.writeText("package com.example.game\n\nval kubriko = Kubriko.newInstance(\n    SceneLoader(scenePath = \"files/scenes/main.json\"),\n)\n")
            File(root, "src/desktopMain/kotlin/com/example/game/Main.kt").apply { parentFile.mkdirs() }.writeText("// Sets KubrikoWiring.isLoggingEnabled and KubrikoWiring.firstSceneOverride.\n")
            val controller = createController(rootDirectory = root)
            val upgrade = assertIs<TemplateUpgrade.Needed>(controller.projectUpgrade.value)
            assertEquals(listOf("src/commonMain/kotlin/com/example/game/GameEntryPoint.kt"), upgrade.byHand)
            game.writeText(checkNotNull(upgrade.changes.single().after))
            File(root, "src/commonMain/kotlin/com/example/game/GameEntryPoint.kt").writeText("// Uses KubrikoWiring.\n")
            controller.onProjectChanged(setOf(ProjectChange.SOURCES))
            assertEquals(TemplateUpgrade.UpToDate, controller.projectUpgrade.value)
            assertTrue("\"templateVersion\": ${ProjectUpgrader.CURRENT_VERSION}" in File(root, ".kubriko/project.json").readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun upgradingTheProjectChecksTheTemplateFilesAgain() = runTest {
        val root = createTempDirectory().toFile()
        try {
            File(root, ".kubriko").mkdirs()
            File(root, ".kubriko/project.json").writeText("""{ "packageName": "com.example.game" }""")
            File(root, "gradle.properties").writeText(
                "org.gradle.caching=true\norg.gradle.configuration-cache=true\n" +
                    "game.name=Game\ngame.versionName=1.0.0\ngame.versionNumber=1\ngame.applicationId=com.example.game\ngame.vendor=\ngame.description=\n" +
                    "game.firstScene=main\ngame.aspectRatio=dynamic\ngame.viewportWidth=1920\ngame.viewportHeight=1080\ngame.frameRate=60\n",
            )
            File(root, "build.gradle.kts").writeText("val keys = listOf(\"game.name\", \"game.firstScene\") // For commonMain.\n")
            val game = File(root, "src/commonMain/kotlin/com/example/game/Game.kt").apply { parentFile.mkdirs() }
            game.writeText("package com.example.game\n\nval kubriko = Kubriko.newInstance(\n    SceneLoader(scenePath = \"files/scenes/main.json\"),\n)\n")
            File(root, "src/desktopMain/kotlin/com/example/game/Main.kt").apply { parentFile.mkdirs() }.writeText("// Sets KubrikoWiring.isLoggingEnabled and KubrikoWiring.firstSceneOverride.\n")
            val controller = createController(rootDirectory = root)
            val upgrade = assertIs<TemplateUpgrade.Needed>(controller.projectUpgrade.value)
            assertContains(upgrade.changes.map { it.path }, "src/commonMain/kotlin/com/example/game/Game.kt")
            assertNull(controller.commands.validate(Invocation(UpgradeProject, NoInput)))
            controller.commands.dispatch(Invocation(UpgradeProject, NoInput))
            runCurrent()
            val changedPaths = (controller.projectUpgrade.value as? TemplateUpgrade.Needed)?.changes.orEmpty().map { it.path }
            assertFalse("src/commonMain/kotlin/com/example/game/Game.kt" in changedPaths)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun aProjectSavedByANewerCreatorIsOnlyBrowsedUntilItsFormatIsOneThisCreatorWrites() = runTest {
        val root = createTempDirectory().toFile()
        try {
            val settingsFile = File(root, ".kubriko/project.json").apply { parentFile.mkdirs() }
            settingsFile.writeText("""{ "packageName": "com.example.game", "formatVersion": 99, "minimumCreatorVersion": "9.0.0" }""")
            val repository = FakeBlockTypeRepository()
            val controller = createController(blockTypeRepository = repository, rootDirectory = root, initialFormatStatus = ProjectFormatStatus.ReadOnly(99, "9.0.0"))
            controller.onProjectChanged(setOf(ProjectChange.SCENES))
            assertEquals(emptyList(), repository.writes)
            assertEquals(TemplateUpgrade.UpToDate, controller.projectUpgrade.value)
            assertEquals(ProjectProblem.NEWER_FORMAT, controller.creation.createActorType("Ball")?.reason)
            settingsFile.writeText("""{ "packageName": "com.example.game", "formatVersion": ${ProjectFormat.CURRENT_VERSION} }""")
            controller.onProjectChanged(setOf(ProjectChange.SETTINGS))
            assertEquals(ProjectFormatStatus.Writable, controller.formatStatus.value)
            assertEquals(listOf("regenerate"), repository.writes)
            assertIs<TemplateUpgrade.Needed>(controller.projectUpgrade.value)
            assertNull(controller.creation.createActorType("Ball"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun aProjectCheckedOutAtANewerFormatWhileOpenStopsBeingChanged() = runTest {
        val root = createTempDirectory().toFile()
        try {
            val settingsFile = File(root, ".kubriko/project.json").apply { parentFile.mkdirs() }
            settingsFile.writeText("""{ "packageName": "com.example.game" }""")
            val controller = createController(blockTypeRepository = FakeBlockTypeRepository(), rootDirectory = root)
            settingsFile.writeText("""{ "packageName": "com.example.game", "formatVersion": 99 }""")
            controller.onProjectChanged(setOf(ProjectChange.SETTINGS))
            assertEquals(ProjectFormatStatus.ReadOnly(99, null), controller.formatStatus.value)
            assertEquals(ProjectProblem.NEWER_FORMAT_UNKNOWN_VERSION, controller.creation.createScene("level")?.reason)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun aProjectFileBrokenWhileOpenIsNamedInTheConsoleAndKeepsTheFormatStatus() = runTest {
        val root = createTempDirectory().toFile()
        try {
            val settingsFile = File(root, ".kubriko/project.json").apply { parentFile.mkdirs() }
            settingsFile.writeText("""{ "packageName": "com.example.game", "formatVersion": ${ProjectFormat.CURRENT_VERSION} }""")
            val controller = createController(blockTypeRepository = FakeBlockTypeRepository(), rootDirectory = root)
            settingsFile.writeText("{\n  \"packageName\": \"com.example.game\",,\n}")
            controller.onProjectChanged(setOf(ProjectChange.SETTINGS))
            assertEquals(ProjectFormatStatus.Writable, controller.formatStatus.value)
            assertEquals(
                ConsoleEntry.Status(ProjectProblem.PROJECT_FILE_NOT_JSON, isError = true, arguments = listOf(settingsFile.path, "2")),
                controller.console.value.entries.last(),
            )
        } finally {
            root.deleteRecursively()
        }
    }

    private companion object {
        const val CREATOR_KUBRIKO_VERSION = "1.0.0"
    }

    private fun modulesOf(vararg modules: Pair<String, Boolean>) = modules.associate { (path, usesKubriko) -> path to ProjectModule(usesKubriko) }
}
