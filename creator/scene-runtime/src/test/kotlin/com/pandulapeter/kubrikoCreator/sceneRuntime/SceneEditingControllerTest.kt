/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.scenes.SceneFileProblem
import com.pandulapeter.kubrikoCreator.session.ProjectClasspath
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeFalse
import java.io.File
import java.io.IOException
import java.util.ServiceConfigurationError
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SceneEditingControllerTest {
    private val root = createTempDirectory().toFile()
    private val scene = ProjectResource(ResourceGroup.SCENES, File(root, "scenes/main.json"), "scenes/main.json")
    private val otherScene = ProjectResource(ResourceGroup.SCENES, File(root, "scenes/other.json"), "scenes/other.json")
    private val entryPoint = object : CreatorEntryPoint {
        override fun createSerializationManager() = throw NotImplementedError()
    }
    private var projectVersion = "1.0.0"
    private var projectLibraries = ""
    private var isBuildSuccessful = true
    private val tasks = mutableListOf<Pair<String, Map<String, String>>>()
    private val loadedClasspaths = mutableListOf<ProjectClasspath>()
    private var closedCount = 0
    private val reports = mutableListOf<ConsoleEntry>()
    private val sceneReads = mutableListOf<ProjectResource>()
    private var buildGate: CompletableDeferred<Unit>? = null
    private var buildFailure: Exception? = null
    private var cleanBuildRequests = 0
    private var sceneProblem: SceneFileProblem? = null
    private var warmUpCount = 0
    private var mayLoadChangedCode = true
    private var mayRunOnceBuilt = { true }

    /**
     * What a build writes as its classpath file, given what it should; null to write none.
     */
    private var writtenClasspath: (String) -> String? = { it }
    private var isClasspathFileReadable = true
    private val ballLook = ActorTypeLook(ActorShape.CIRCLE, color = 0xFFFFFFFF, width = 20f, height = 20f)
    private val brickLook = ActorTypeLook(ActorShape.RECTANGLE, color = 0xFFE0605A, width = 100f, height = 36f)
    private var actorTypeLooks = mapOf("Ball" to ballLook, "Brick" to brickLook)
    private var writesGate: CompletableDeferred<Unit>? = null
    private val ball = SceneActorEntry("Ball", "{}", "a")
    private val brick = SceneActorEntry("Brick", "{}", "b")
    private var loader = EntryPointLoader { classpath ->
        loadedClasspaths += classpath
        LoadedEntryPoint(entryPoint = entryPoint, close = { closedCount++ })
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun TestScope.createController(
        scope: CoroutineScope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        creatorLibraries: Map<String, String> = emptyMap(),
        ioDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
    ) = SceneEditingController(
        runtime = SceneRuntimeSetup("1.0.0", creatorLibraries, entryPointLoader = { loader.load(it) }),
        classes = object : SceneClassesBuild {
            override val classpathFile = File(root, "classpath.txt")

            private val lock = Mutex()

            override suspend fun <B : Any, T : Any> buildAndRead(build: suspend (runTask: suspend (String, Map<String, String>) -> Boolean) -> B?, read: suspend (B) -> T): T? =
                lock.withLock { build(::runTask)?.takeIf { mayRunOnceBuilt() }?.let { read(it) } }

            private suspend fun runTask(taskName: String, properties: Map<String, String>): Boolean {
                tasks += taskName to properties
                buildFailure?.let { throw it }
                buildGate?.await()
                writtenClasspath("kubrikoVersion=$projectVersion\n/game/build/libs/game.jar$projectLibraries")?.let { written ->
                    File(properties.getValue("kubrikoCreatorClasspathFile")).apply { writeText(written); setReadable(isClasspathFileReadable) }
                }
                return isBuildSuccessful
            }

            override fun requestCleanBuild() {
                cleanBuildRequests++
            }

            override suspend fun warmUpCompiler() {
                warmUpCount++
            }

            override suspend fun awaitWrites() {
                writesGate?.await()
            }
        },
        sources = object : SceneSources {
            override fun readScene(scene: ProjectResource): List<SceneActorEntry> {
                sceneReads += scene
                return if (scene.file.isFile) SceneDocument.parse(scene.file.readText()) else emptyList()
            }

            override fun readSceneProblem(scene: ProjectResource) = sceneProblem

            override fun actorTypeLooks() = actorTypeLooks
        },
        scope = scope,
        releaseScope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        ioDispatcher = ioDispatcher,
        report = { reports += it },
        currentTimeMillis = { 1_500L * tasks.size },
        mayLoadChangedCode = { mayLoadChangedCode },
    )

    @Test
    fun aSceneOfAProjectOnCreatorsVersionOpensInCreatorsWindow() = runTest {
        val controller = createController()
        controller.open(scene)
        val state = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(scene, state.scene)
        // The project's entry point, with its sprites read by Creator.
        assertIs<SpriteLoadingEntryPoint>(state.entryPoint)
        assertFailsWith<NotImplementedError> { state.entryPoint.createSerializationManager() }
        assertEquals(SessionInitScript.CLASSPATH_TASK_NAME, tasks.single().first)
        assertEquals("classpath", tasks.single().second["kubrikoCreatorMode"])
        assertEquals(listOf(File("/game/build/libs/game.jar")), loadedClasspaths.single().files)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(SceneStatus.OPENED, arguments = listOf("1.5"))), reports)
    }

    @Test
    fun classesReleasedAsTheWorkspaceClosesAreClosedThoughItsScopeIsCancelled() = runTest {
        val workspaceScope = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]) + UnconfinedTestDispatcher(testScheduler))
        val controller = createController(scope = workspaceScope)
        controller.open(scene)
        controller.dispose()
        workspaceScope.cancel()
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(1, closedCount)
    }

    @Test
    fun classesLoadedWhileTheWorkspaceClosesAreClosedOnce() = runTest {
        val workspaceScope = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]) + UnconfinedTestDispatcher(testScheduler))
        loader = EntryPointLoader {
            workspaceScope.cancel()
            LoadedEntryPoint(entryPoint = entryPoint, close = { closedCount++ })
        }
        val controller = createController(scope = workspaceScope)
        controller.open(scene)
        controller.dispose()
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(1, closedCount)
    }

    @Test
    fun aBuildThatThrowsFailsTheSceneWhichIsBuiltAgainOnceTriedAgain() = runTest {
        buildFailure = IOException("No space left on device")
        val controller = createController()
        controller.open(scene)
        val arguments = listOf("java.io.IOException: No space left on device")
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.NOT_PREPARED, arguments), controller.state.value)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(SceneProblem.NOT_PREPARED, isError = true, arguments = arguments)), reports)
        buildFailure = null
        controller.open(scene)
        assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(2, tasks.size)
    }

    @Test
    fun aBuildThatThrowsAfterAChangeLeavesTheOpenSceneOutdatedUntilTheNextOne() = runTest {
        val controller = createController()
        controller.open(scene)
        buildFailure = IOException("No space left on device")
        controller.markOutdated()
        val outdated = assertIs<SceneEditingState.Open>(controller.state.value)
        assertTrue(outdated.isOutdated)
        assertFalse(outdated.isUpdating)
        buildFailure = null
        controller.markOutdated()
        assertFalse(assertIs<SceneEditingState.Open>(controller.state.value).isOutdated)
    }

    @Test
    fun aSceneThatCantBeReadOpensSayingWhyAndFollowsItsFile() = runTest {
        sceneProblem = SceneFileProblem.Unparsable("Unexpected JSON token.")
        val controller = createController()
        controller.open(scene)
        assertEquals(sceneProblem, assertIs<SceneEditingState.Open>(controller.state.value).problem)
        sceneProblem = null
        scene.file.apply { parentFile.mkdirs() }.writeText("[]")
        controller.onScenesChanged(listOf("main"))
        assertNull(assertIs<SceneEditingState.Open>(controller.state.value).problem)
    }

    @Test
    fun aSceneWhoseViewTheProjectsCodeBreaksFailsWithTheProblem() = runTest {
        val controller = createController()
        controller.open(scene)
        val open = assertIs<SceneEditingState.Open>(controller.state.value)
        reports.clear()
        controller.onViewFailed(open.revision - 1, IllegalStateException("Stale."), olderRevision = null)
        assertEquals(open, controller.state.value)
        controller.onViewFailed(open.revision, IllegalStateException("Broken."), olderRevision = null)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.VIEW_FAILED, listOf("java.lang.IllegalStateException: Broken.")), controller.state.value)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(SceneProblem.VIEW_FAILED, isError = true, arguments = listOf("java.lang.IllegalStateException: Broken."))), reports)
    }

    @Test
    fun newerClassesWhoseViewTheProjectsCodeBreaksLeaveTheOlderOnesShownAsOutdated() = runTest {
        val controller = createController()
        controller.open(scene)
        controller.markOutdated()
        val open = assertIs<SceneEditingState.Open>(controller.state.value)
        controller.onViewFailed(open.revision, NoClassDefFoundError("com/example/Gone"), olderRevision = open.revision - 1)
        assertEquals(open.copy(drawnRevision = open.revision - 1, isOutdated = true), controller.state.value)
        assertEquals(0, controller.shownRevision.value, "Neither was drawn for a while.")
        controller.onViewShown(open.revision - 1)
        assertEquals(open.revision - 1, controller.shownRevision.value)
        controller.markOutdated()
        val newer = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(open.revision + 1, newer.revision)
        assertEquals(newer.revision, newer.drawnRevision)
    }

    @Test
    fun preparingBuildsAndLoadsTheClassesSoTheFirstSceneOpensWithoutBuilding() = runTest {
        val controller = createController()
        controller.prepare()
        assertEquals(1, tasks.size)
        assertEquals(1, loadedClasspaths.size)
        assertEquals(SceneEditingState.Closed, controller.state.value)
        controller.prepare()
        controller.open(scene)
        assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(1, tasks.size)
    }

    @Test
    fun theCompilerIsWarmedUpOnceThePreparedClassesAreLoaded() = runTest {
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.prepare()
        assertEquals(0, warmUpCount)
        gate.complete(Unit)
        assertEquals(1, warmUpCount)
        controller.prepare()
        controller.open(scene)
        controller.markOutdated()
        controller.open(otherScene)
        assertEquals(1, warmUpCount, "only preparing warms up")
    }

    @Test
    fun theCompilerIsntWarmedUpAfterAFailedOrUnsupportedPreparation() = runTest {
        isBuildSuccessful = false
        createController().prepare()
        isBuildSuccessful = true
        projectVersion = "0.9.0"
        createController().prepare()
        assertEquals(0, warmUpCount)
    }

    @Test
    fun aSceneOpenedWhileTheClassesArePreparedWaitsForThatBuild() = runTest {
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.prepare()
        controller.open(scene)
        controller.open(otherScene)
        assertIs<SceneEditingState.Preparing>(controller.state.value)
        gate.complete(Unit)
        assertEquals(otherScene, assertIs<SceneEditingState.Open>(controller.state.value).scene)
        assertEquals(1, tasks.size)
    }

    @Test
    fun aChangeWhileTheClassesArePreparedBuildsAgainForTheFirstScene() = runTest {
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.prepare()
        controller.markOutdated()
        gate.complete(Unit)
        controller.open(scene)
        assertEquals(false, assertIs<SceneEditingState.Open>(controller.state.value).isOutdated)
        assertEquals(2, tasks.size)
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(1, closedCount, "the prepared classes are released")
    }

    @Test
    fun aFailedPreparationIsShownByTheFirstSceneWithoutBuildingAgain() = runTest {
        isBuildSuccessful = false
        val controller = createController()
        controller.prepare()
        controller.open(scene)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.BUILD_FAILED), controller.state.value)
        assertEquals(1, tasks.size)
        controller.open(otherScene)
        assertEquals(2, tasks.size)
    }

    @Test
    fun disposingWhileTheClassesArePreparedStopsTheBuild() = runTest {
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.prepare()
        controller.dispose()
        gate.complete(Unit)
        runCurrent()
        assertTrue(loadedClasspaths.isEmpty())
    }

    @Test
    fun theClasspathFileIsDeletedOnceRead() = runTest {
        createController().open(scene)
        assertTrue(File(tasks.single().second.getValue("kubrikoCreatorClasspathFile")).exists().not())
    }

    @Test
    fun aSceneOfAProjectOnAnotherVersionCantBeEdited() = runTest {
        projectVersion = "0.9.0"
        val controller = createController()
        controller.open(scene)
        assertEquals(SceneEditingState.Unsupported(scene, SceneProblem.UNSUPPORTED, listOf("1.0.0", "0.9.0")), controller.state.value)
        assertTrue(reports.isEmpty())
        assertTrue(loadedClasspaths.isEmpty())
    }

    @Test
    fun aSceneOfAProjectOnANewerComposeCantBeEdited() = runTest {
        projectLibraries = "\nlibrary.org.jetbrains.compose.runtime:runtime-desktop=9.0.0"
        val controller = createController(creatorLibraries = mapOf("org.jetbrains.compose.runtime:runtime-desktop" to "1.12.2"))
        controller.open(scene)
        assertEquals(
            SceneEditingState.Unsupported(
                scene,
                SceneProblem.UNSUPPORTED_LIBRARY,
                listOf("org.jetbrains.compose.runtime:runtime-desktop", "9.0.0", "1.12.2"),
            ),
            controller.state.value,
        )
        assertTrue(loadedClasspaths.isEmpty())
    }

    @Test
    fun newerOtherLibrariesAreReportedOnceAndTheSceneOpens() = runTest {
        projectLibraries = NEWER_COROUTINES
        val controller = createController(creatorLibraries = CREATOR_COROUTINES)
        controller.open(scene)
        assertIs<SceneEditingState.Open>(controller.state.value)
        val warning = ConsoleEntry.Status(
            SceneStatus.NEWER_LIBRARIES,
            arguments = listOf(NEWER_COROUTINES_DESCRIPTION),
        )
        assertEquals(1, reports.count { it == warning })
        controller.markOutdated()
        assertEquals(2, loadedClasspaths.size)
        assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(1, reports.count { it == warning }, "a rebuild doesn't repeat the warning")
    }

    @Test
    fun theOpenSceneKnowsTheNewerLibraries() = runTest {
        val controller = createController(creatorLibraries = CREATOR_COROUTINES)
        controller.open(scene)
        assertEquals(emptyList(), assertIs<SceneEditingState.Open>(controller.state.value).newerLibraries)
        projectLibraries = NEWER_COROUTINES
        controller.markOutdated()
        assertEquals(listOf(NEWER_COROUTINES_DESCRIPTION), assertIs<SceneEditingState.Open>(controller.state.value).newerLibraries)
        controller.open(otherScene)
        assertEquals(listOf(NEWER_COROUTINES_DESCRIPTION), assertIs<SceneEditingState.Open>(controller.state.value).newerLibraries)
    }

    @Test
    fun aViewThatDoesntLinkWithNewerLibrariesNamesThem() = runTest {
        projectLibraries = NEWER_COROUTINES
        val controller = createController(creatorLibraries = CREATOR_COROUTINES)
        controller.open(scene)
        val open = assertIs<SceneEditingState.Open>(controller.state.value)
        reports.clear()
        controller.onViewFailed(open.revision, NoSuchMethodError("launch"), olderRevision = open.revision - 1)
        val arguments = listOf("java.lang.NoSuchMethodError: launch", NEWER_COROUTINES_DESCRIPTION)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(SceneProblem.VIEW_FAILED_NEWER_LIBRARY, isError = true, arguments = arguments)), reports)
        assertEquals(open.copy(drawnRevision = open.revision - 1, isOutdated = true), controller.state.value)
        controller.onViewFailed(open.revision, NoSuchMethodError("launch"), olderRevision = null)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.VIEW_FAILED_NEWER_LIBRARY, arguments), controller.state.value)
    }

    @Test
    fun aViewThatThrowsWithNewerLibrariesDoesntBlameThem() = runTest {
        projectLibraries = NEWER_COROUTINES
        val controller = createController(creatorLibraries = CREATOR_COROUTINES)
        controller.open(scene)
        controller.onViewFailed(assertIs<SceneEditingState.Open>(controller.state.value).revision, IllegalStateException("Broken."), olderRevision = null)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.VIEW_FAILED, listOf("java.lang.IllegalStateException: Broken.")), controller.state.value)
    }

    @Test
    fun anEntryPointThatDoesntLinkNamesTheNewerLibraries() = runTest {
        loader = EntryPointLoader { throw EntryPointLoadingException(SceneProblem.ENTRY_POINT_NOT_LOADED, ServiceConfigurationError("It couldn't be created.", NoSuchMethodError("launch"))) }
        val controller = createController(creatorLibraries = CREATOR_COROUTINES)
        controller.open(scene)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.ENTRY_POINT_NOT_LOADED, listOf("java.lang.NoSuchMethodError: launch")), controller.state.value)
        projectLibraries = NEWER_COROUTINES
        reports.clear()
        controller.reload()
        val arguments = listOf("java.lang.NoSuchMethodError: launch", NEWER_COROUTINES_DESCRIPTION)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.ENTRY_POINT_NOT_LOADED_NEWER_LIBRARY, arguments), controller.state.value)
        assertContains(reports, ConsoleEntry.Status(SceneProblem.ENTRY_POINT_NOT_LOADED_NEWER_LIBRARY, isError = true, arguments = arguments))
    }

    @Test
    fun aFailedBuildSaysSoUntilItIsTriedAgain() = runTest {
        isBuildSuccessful = false
        val controller = createController()
        controller.open(scene)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.BUILD_FAILED), controller.state.value)
        assertTrue(loadedClasspaths.isEmpty())
        isBuildSuccessful = true
        controller.reload()
        assertIs<SceneEditingState.Open>(controller.state.value)
    }

    @Test
    fun aSceneThatCouldntBeOpenedIsTriedAgainWhenTheProjectChanges() = runTest {
        isBuildSuccessful = false
        val controller = createController()
        controller.open(scene)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.BUILD_FAILED), controller.state.value)
        controller.markOutdated()
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.BUILD_FAILED), controller.state.value)
        assertEquals(2, tasks.size)
        isBuildSuccessful = true
        controller.markOutdated()
        assertEquals(scene, assertIs<SceneEditingState.Open>(controller.state.value).scene)
        assertEquals(3, tasks.size)
        assertEquals(0, cleanBuildRequests)
    }

    @Test
    fun aSceneOfAnUnsupportedProjectIsTriedAgainWhenTheProjectChanges() = runTest {
        projectVersion = "0.9.0"
        val controller = createController()
        controller.open(scene)
        assertIs<SceneEditingState.Unsupported>(controller.state.value)
        projectVersion = "1.0.0"
        controller.markOutdated()
        assertIs<SceneEditingState.Open>(controller.state.value)
    }

    @Test
    fun aChangeDuringABuildThatFailsTriesTheSceneAgainOnce() = runTest {
        isBuildSuccessful = false
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.open(scene)
        controller.markOutdated()
        assertEquals(1, tasks.size, "the running build isn't cancelled")
        buildGate = null
        gate.complete(Unit)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.BUILD_FAILED), controller.state.value)
        assertEquals(2, tasks.size)
    }

    @Test
    fun anEntryPointThatCantBeLoadedIsReported() = runTest {
        loader = EntryPointLoader { throw EntryPointLoadingException(SceneProblem.ENTRY_POINT_MISSING) }
        val controller = createController()
        controller.open(scene)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.ENTRY_POINT_MISSING), controller.state.value)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(SceneProblem.ENTRY_POINT_MISSING, isError = true)), reports)
    }

    @Test
    fun severalEntryPointsAreReportedByName() = runTest {
        val names = listOf("game.A, game.B")
        loader = EntryPointLoader { throw EntryPointLoadingException(SceneProblem.ENTRY_POINT_MULTIPLE, arguments = names) }
        val controller = createController()
        controller.open(scene)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.ENTRY_POINT_MULTIPLE, names), controller.state.value)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(SceneProblem.ENTRY_POINT_MULTIPLE, isError = true, arguments = names)), reports)
    }

    @Test
    fun aBuildWhoseClasspathCantBeReadSaysSoRatherThanThatTheBuildFailed() = runTest {
        val controller = createController()
        val path = File(root, "classpath.txt").path
        listOf<Pair<(String) -> String?, SceneProblem>>({ _: String -> null } to SceneProblem.CLASSPATH_MISSING, { _: String -> "Not a classpath." } to SceneProblem.CLASSPATH_INVALID).forEach { (written, problem) ->
            writtenClasspath = written
            reports.clear()
            controller.open(scene)
            assertEquals(SceneEditingState.Failed(scene, problem, listOf(path)), controller.state.value)
            assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(problem, isError = true, arguments = listOf(path))), reports)
        }
        writtenClasspath = { it }
        controller.reload()
        assertIs<SceneEditingState.Open>(controller.state.value)
    }

    @Test
    fun aClasspathFileThatCantBeReadIsNamedWithWhatWentWrong() = runTest {
        isClasspathFileReadable = false
        assumeFalse(File(root, "probe").apply { writeText(""); setReadable(false) }.canRead())
        val controller = createController()
        controller.open(scene)
        val failed = assertIs<SceneEditingState.Failed>(controller.state.value)
        assertEquals(SceneProblem.CLASSPATH_NOT_READ, failed.reason)
        assertEquals(File(root, "classpath.txt").path, failed.arguments.first())
        assertContains(failed.arguments.last(), "Exception")
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(SceneProblem.CLASSPATH_NOT_READ, isError = true, arguments = failed.arguments)), reports)
    }

    @Test
    fun aBuildStartsOnlyOnceTheOneBeforeItHadItsClasspathRead() = runTest {
        val controller = createController(ioDispatcher = StandardTestDispatcher(testScheduler))
        controller.open(scene)
        assertEquals(1, tasks.size)
        assertTrue(File(root, "classpath.txt").isFile, "built, and not read yet")
        controller.reload()
        assertEquals(1, tasks.size, "the cancelled load may still read the file the next build writes")
        runCurrent()
        assertEquals(2, tasks.size)
        assertIs<SceneEditingState.Open>(controller.state.value)
        assertFalse(File(root, "classpath.txt").exists())
    }

    @Test
    fun classesThatCantBeLoadedAreCompiledAgainFromScratch() = runTest {
        loader = EntryPointLoader { throw EntryPointLoadingException(SceneProblem.ENTRY_POINT_NOT_LOADED, NoSuchMethodError()) }
        createController().open(scene)
        assertEquals(1, cleanBuildRequests)
    }

    @Test
    fun aMissingEntryPointDoesntCompileEverythingAgain() = runTest {
        loader = EntryPointLoader { throw EntryPointLoadingException(SceneProblem.ENTRY_POINT_MISSING) }
        createController().open(scene)
        assertEquals(0, cleanBuildRequests)
    }

    @Test
    fun reloadCompilesEverythingAgainButOpeningDoesnt() = runTest {
        val controller = createController()
        controller.reload()
        controller.open(scene)
        controller.markOutdated()
        controller.open(otherScene)
        assertEquals(0, cleanBuildRequests)
        controller.reload()
        assertEquals(1, cleanBuildRequests)
    }

    @Test
    fun aSceneWaitsForReloadAfterTheAssistantChangedCode() = runTest {
        val controller = createController()
        controller.open(scene)
        val before = assertIs<SceneEditingState.Open>(controller.state.value)
        mayLoadChangedCode = false
        controller.markOutdated()
        val waiting = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(Triple(true, true, false), Triple(waiting.isOutdated, waiting.isWaitingForApproval, waiting.isUpdating))
        assertEquals(before.revision, waiting.revision)
        assertEquals(1, tasks.size, "nothing is built while the change waits")
        controller.markOutdated()
        assertEquals(1, tasks.size)
        mayLoadChangedCode = true
        controller.loadApprovedChanges()
        val after = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(Triple(false, false, 2), Triple(after.isOutdated, after.isWaitingForApproval, tasks.size))
        controller.loadApprovedChanges()
        assertEquals(2, tasks.size, "nothing waits any more")
    }

    @Test
    fun aSceneOpenedWhileWaitingKeepsTheLoadedClasses() = runTest {
        val controller = createController()
        controller.open(scene)
        mayLoadChangedCode = false
        controller.markOutdated()
        controller.close()
        controller.open(otherScene)
        val open = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(otherScene to true, open.scene to open.isWaitingForApproval)
        assertEquals(1, tasks.size)
    }

    @Test
    fun aSceneOpenedWhileWaitingWithNoClassesLoadedWaitsForReload() = runTest {
        val controller = createController()
        mayLoadChangedCode = false
        controller.open(scene)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.WAITING_FOR_APPROVAL), controller.state.value)
        assertEquals(0, tasks.size)
        controller.markOutdated()
        assertEquals(0, tasks.size)
        controller.reload()
        assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(1, tasks.size, "the user's Reload loads it, though the gate stays closed while a turn runs")
    }

    @Test
    fun aSceneThatCouldntBeOpenedWaitsRatherThanTryingTheChangeAgain() = runTest {
        val controller = createController()
        isBuildSuccessful = false
        controller.open(scene)
        isBuildSuccessful = true
        mayLoadChangedCode = false
        controller.markOutdated()
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.WAITING_FOR_APPROVAL), controller.state.value)
        assertEquals(1, tasks.size)
    }

    @Test
    fun reloadWhileWaitingApprovesAndUpdatesWithoutACleanBuild() = runTest {
        val controller = createController()
        controller.open(scene)
        mayLoadChangedCode = false
        controller.markOutdated()
        controller.reload()
        assertFalse(assertIs<SceneEditingState.Open>(controller.state.value).isWaitingForApproval)
        assertEquals(2 to 0, tasks.size to cleanBuildRequests)
        controller.markOutdated()
        assertTrue(assertIs<SceneEditingState.Open>(controller.state.value).isWaitingForApproval, "the approval was for that load only")
        assertEquals(2, tasks.size)
    }

    @Test
    fun theClassesPreparedAsTheProjectOpensArentAskedAbout() = runTest {
        val controller = createController()
        mayLoadChangedCode = false
        controller.prepare()
        assertEquals(1, tasks.size)
        controller.open(scene)
        assertIs<SceneEditingState.Open>(controller.state.value)
    }

    @Test
    fun aChangeBuildsTheOpenSceneAgainAndSwapsItsClassesOnceTheyAreReady() = runTest {
        val controller = createController()
        controller.markOutdated()
        controller.open(scene)
        val before = assertIs<SceneEditingState.Open>(controller.state.value)
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        controller.markOutdated()
        val updating = assertIs<SceneEditingState.Open>(controller.state.value)
        assertTrue(updating.isUpdating)
        assertEquals(before.revision, updating.revision, "the old classes stay until the new ones are ready")
        gate.complete(Unit)
        val after = assertIs<SceneEditingState.Open>(controller.state.value)
        assertTrue(after.revision > before.revision)
        assertEquals(false, after.isUpdating)
        assertEquals(false, after.isOutdated)
        assertEquals(2, tasks.size)
        assertEquals(0, cleanBuildRequests)
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(1, closedCount, "the old classes are released")
        controller.close()
        controller.open(otherScene)
        assertEquals(2, tasks.size, "the new classes are kept for the next Scene")
    }

    @Test
    fun actorTypesChangedSinceTheClassesWereBuiltArePreviewedUntilNewerClassesAreSwappedIn() = runTest {
        val controller = createController()
        controller.open(scene)
        assertEquals(emptyMap(), assertIs<SceneEditingState.Open>(controller.state.value).previews)
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val circleBrick = brickLook.copy(shape = ActorShape.CIRCLE)
        val wall = brickLook.copy(width = 20f)
        actorTypeLooks = mapOf("Ball" to ballLook, "Brick" to circleBrick, "Wall" to wall)
        controller.onActorTypesChanged()
        assertEquals(mapOf("Brick" to circleBrick, "Wall" to wall), assertIs<SceneEditingState.Open>(controller.state.value).previews)
        controller.markOutdated()
        val greenBrick = circleBrick.copy(color = 0xFF00FF00)
        actorTypeLooks = mapOf("Ball" to ballLook, "Brick" to greenBrick, "Wall" to wall)
        controller.markOutdated()
        val second = CompletableDeferred<Unit>().also { buildGate = it }
        gate.complete(Unit)
        val swapped = assertIs<SceneEditingState.Open>(controller.state.value)
        assertTrue(swapped.isUpdating)
        assertEquals(mapOf("Brick" to greenBrick), swapped.previews, "what changed after the build started is still previewed")
        second.complete(Unit)
        assertEquals(emptyMap(), assertIs<SceneEditingState.Open>(controller.state.value).previews)
        assertEquals(3, tasks.size)
    }

    @Test
    fun aBuildKnowsTheLooksItCompilesOnlyOnceTheTypesAreWritten() = runTest {
        val gate = CompletableDeferred<Unit>().also { writesGate = it }
        actorTypeLooks = emptyMap()
        val controller = createController()
        controller.open(scene)
        actorTypeLooks = mapOf("Ball" to ballLook, "Brick" to brickLook)
        gate.complete(Unit)
        assertEquals(emptyMap(), assertIs<SceneEditingState.Open>(controller.state.value).previews)
    }

    @Test
    fun changesDuringABuildBuildAgainOnceItEnds() = runTest {
        val controller = createController()
        controller.open(scene)
        val first = CompletableDeferred<Unit>().also { buildGate = it }
        controller.markOutdated()
        controller.markOutdated()
        assertEquals(2, tasks.size, "the running build isn't cancelled")
        val second = CompletableDeferred<Unit>().also { buildGate = it }
        first.complete(Unit)
        assertEquals(3, tasks.size)
        assertTrue(assertIs<SceneEditingState.Open>(controller.state.value).isUpdating)
        second.complete(Unit)
        val after = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(false, after.isUpdating)
        assertEquals(3, tasks.size)
    }

    @Test
    fun aChangeWhileTheSceneOpensBuildsItAgainRightAfter() = runTest {
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.open(scene)
        controller.markOutdated()
        gate.complete(Unit)
        val open = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(false, open.isUpdating)
        assertEquals(2, tasks.size)
    }

    @Test
    fun aFailedBuildKeepsTheOldClassesAndSaysTheSceneIsOutdatedUntilABuildWorks() = runTest {
        val controller = createController()
        controller.open(scene)
        val before = assertIs<SceneEditingState.Open>(controller.state.value)
        isBuildSuccessful = false
        controller.markOutdated()
        val failed = assertIs<SceneEditingState.Open>(controller.state.value)
        assertTrue(failed.isOutdated)
        assertEquals(false, failed.isUpdating)
        assertEquals(before.revision, failed.revision)
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(0, closedCount, "the shown classes stay")
        isBuildSuccessful = true
        controller.markOutdated()
        assertEquals(false, assertIs<SceneEditingState.Open>(controller.state.value).isOutdated)
        assertEquals(3, tasks.size)
    }

    @Test
    fun closingDuringABuildReleasesTheShownClassesAndKeepsTheNewOnesForTheNextScene() = runTest {
        val controller = createController()
        controller.open(scene)
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        controller.markOutdated()
        controller.close()
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(1, closedCount)
        gate.complete(Unit)
        controller.open(scene)
        assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(2, tasks.size)
    }

    @Test
    fun reloadingDuringABuildBuildsFromScratch() = runTest {
        val controller = createController()
        controller.open(scene)
        CompletableDeferred<Unit>().also { buildGate = it }
        controller.markOutdated()
        buildGate = null
        controller.reload()
        assertEquals(1, cleanBuildRequests)
        assertEquals(3, tasks.size)
        assertEquals(false, assertIs<SceneEditingState.Open>(controller.state.value).isUpdating)
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(1, closedCount, "the classes shown before Reload are released, and the cancelled build loaded none")
    }

    @Test
    fun theOpenSceneShowsItsActorsAgainWhenItChangesAndClosesWhenItIsDeleted() = runTest {
        val controller = createController()
        writeScene(ball)
        controller.open(scene)
        assertEquals(listOf(ball), assertIs<SceneEditingState.Open>(controller.state.value).actors)
        writeScene(ball, brick)
        controller.onScenesChanged(listOf("other"))
        assertEquals(listOf(ball), assertIs<SceneEditingState.Open>(controller.state.value).actors)
        controller.onScenesChanged(listOf("main"))
        val changed = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(listOf(ball, brick), changed.actors)
        assertEquals(false, changed.isOutdated)
        scene.file.delete()
        controller.onScenesChanged(listOf("main"))
        assertEquals(SceneEditingState.Closed, controller.state.value)
    }

    @Test
    fun theOpenSceneIsReadAgainWhenScenesChangeOnDisk() = runTest {
        val controller = createController()
        writeScene(ball)
        controller.open(scene)
        writeScene(ball, brick)
        controller.onScenesChangedOnDisk()
        assertEquals(listOf(ball, brick), assertIs<SceneEditingState.Open>(controller.state.value).actors)
        scene.file.delete()
        controller.onScenesChangedOnDisk()
        assertEquals(SceneEditingState.Closed, controller.state.value)
    }

    @Test
    fun theSceneIsReadWhileTheProjectBuilds() = runTest {
        writeScene(ball)
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.open(scene)
        runCurrent()
        assertIs<SceneEditingState.Preparing>(controller.state.value)
        assertEquals(listOf(scene), sceneReads)
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(ball), assertIs<SceneEditingState.Open>(controller.state.value).actors)
    }

    @Test
    fun aSceneChangedWhileItOpensShowsItsNewActors() = runTest {
        writeScene(ball)
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.open(scene)
        writeScene(ball, brick)
        controller.onScenesChanged(listOf("other"))
        assertEquals(listOf(scene), sceneReads)
        controller.onScenesChanged(listOf("main"))
        gate.complete(Unit)
        assertEquals(listOf(ball, brick), assertIs<SceneEditingState.Open>(controller.state.value).actors)
    }

    @Test
    fun aSceneChangedOnDiskWhileItOpensShowsItsNewActors() = runTest {
        writeScene(ball)
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.open(scene)
        writeScene(ball, brick)
        controller.onScenesChangedOnDisk()
        gate.complete(Unit)
        assertEquals(listOf(ball, brick), assertIs<SceneEditingState.Open>(controller.state.value).actors)
    }

    @Test
    fun aSceneDeletedWhileItOpensIsClosed() = runTest {
        writeScene(ball)
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.open(scene)
        scene.file.delete()
        controller.onScenesChanged(listOf("main"))
        assertEquals(SceneEditingState.Closed, controller.state.value)
        gate.complete(Unit)
        assertEquals(SceneEditingState.Closed, controller.state.value)
    }

    private fun writeScene(vararg actors: SceneActorEntry) {
        scene.file.parentFile.mkdirs()
        scene.file.writeText(SceneDocument.format(actors.toList()))
    }

    @Test
    fun theOpenSceneFollowsItsRename() = runTest {
        val controller = createController()
        controller.open(scene)
        controller.onSceneRenamed("other", otherScene)
        assertEquals(scene, assertIs<SceneEditingState.Open>(controller.state.value).scene)
        controller.onSceneRenamed("main", otherScene)
        assertEquals(otherScene, assertIs<SceneEditingState.Open>(controller.state.value).scene)
    }

    @Test
    fun aSceneRenamedWhileItOpensIsOpenUnderItsNewNameWithItsActors() = runTest {
        writeScene(ball)
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.open(scene)
        scene.file.renameTo(otherScene.file)
        controller.onSceneRenamed("main", otherScene)
        gate.complete(Unit)
        val open = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(otherScene, open.scene)
        assertEquals(listOf(ball), open.actors)
        assertEquals(otherScene, sceneReads.last(), "the Scene is read again where it is now")
    }

    @Test
    fun aSceneRenamedWhileItOpensFailsUnderItsNewName() = runTest {
        isBuildSuccessful = false
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        val controller = createController()
        controller.open(scene)
        controller.onSceneRenamed("main", otherScene)
        gate.complete(Unit)
        assertEquals(otherScene, assertIs<SceneEditingState.Failed>(controller.state.value).scene)
    }

    @Test
    fun aSceneThatCouldntBeOpenedFollowsItsRenameAndIsTriedAgainUnderItsNewName() = runTest {
        isBuildSuccessful = false
        val controller = createController()
        controller.open(scene)
        controller.onSceneRenamed("main", otherScene)
        assertEquals(SceneEditingState.Failed(otherScene, SceneProblem.BUILD_FAILED), controller.state.value)
        isBuildSuccessful = true
        projectVersion = "0.9.0"
        controller.markOutdated()
        assertEquals(otherScene, assertIs<SceneEditingState.Unsupported>(controller.state.value).scene)
        controller.onSceneRenamed("other", scene)
        assertEquals(scene, assertIs<SceneEditingState.Unsupported>(controller.state.value).scene)
        projectVersion = "1.0.0"
        controller.markOutdated()
        assertEquals(scene, assertIs<SceneEditingState.Open>(controller.state.value).scene)
    }

    @Test
    fun aSceneThatCouldntBeOpenedIsClosedWhenItIsDeletedRatherThanTriedAgain() = runTest {
        writeScene(ball)
        isBuildSuccessful = false
        val controller = createController()
        controller.open(scene)
        controller.onScenesChanged(listOf("other"))
        controller.onScenesChanged(listOf("main"))
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.BUILD_FAILED), controller.state.value)
        scene.file.delete()
        controller.onScenesChanged(listOf("main"))
        assertEquals(SceneEditingState.Closed, controller.state.value)
        controller.markOutdated()
        assertEquals(SceneEditingState.Closed, controller.state.value)
        assertEquals(1, tasks.size)

        writeScene(ball)
        isBuildSuccessful = true
        projectVersion = "0.9.0"
        controller.open(scene)
        assertIs<SceneEditingState.Unsupported>(controller.state.value)
        scene.file.delete()
        controller.onScenesChangedOnDisk()
        assertEquals(SceneEditingState.Closed, controller.state.value)
    }

    @Test
    fun disposingReleasesTheProjectsClassesOnceTheEditorIsGone() = runTest {
        val controller = createController()
        controller.open(scene)
        controller.dispose()
        assertEquals(SceneEditingState.Closed, controller.state.value)
        assertEquals(0, closedCount)
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(1, closedCount)
    }

    @Test
    fun classesAViewStillHoldsAreNotClosed() = runTest {
        val controller = createController()
        controller.open(scene)
        val older = assertIs<SceneEditingState.Open>(controller.state.value).classes
        assertTrue(older.retain())
        controller.markOutdated()
        assertNotSame(older, assertIs<SceneEditingState.Open>(controller.state.value).classes)
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(0, closedCount, "a view of the older classes is still shown")
        older.release()
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(1, closedCount)
    }

    @Test
    fun classesAreClosedWhenTheLastHolderReleases() = runTest {
        val controller = createController()
        controller.open(scene)
        val classes = assertIs<SceneEditingState.Open>(controller.state.value).classes
        assertTrue(classes.retain())
        controller.dispose()
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(0, closedCount)
        classes.release()
        advanceTimeBy(4_000)
        runCurrent()
        assertEquals(0, closedCount, "the project's code may still run for a moment")
        assertFalse(classes.retain(), "they are about to be closed")
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(1, closedCount)
    }

    @Test
    fun classesShownAndLoadingAreClosedOnce() = runTest {
        val closed = mutableListOf<Int>()
        var loadCount = 0
        loader = EntryPointLoader {
            val load = ++loadCount
            LoadedEntryPoint(entryPoint = entryPoint, close = { closed += load })
        }
        val controller = createController()
        controller.open(scene)
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        controller.markOutdated()
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(emptyList(), closed, "the first classes are shown while the second ones are built")
        gate.complete(Unit)
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(listOf(1), closed)
        controller.dispose()
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(listOf(1, 2), closed)
    }

    @Test
    fun closingKeepsTheProjectsClassesSoTheNextSceneOpensWithoutBuilding() = runTest {
        val controller = createController()
        controller.open(scene)
        controller.close()
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(0, closedCount)
        controller.open(scene)
        assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(1, tasks.size)
        assertEquals(1, loadedClasspaths.size)
    }

    @Test
    fun aChangeSinceTheClassesWereLoadedBuildsAgainAndReleasesTheOldOnes() = runTest {
        val controller = createController()
        controller.open(scene)
        controller.close()
        controller.markOutdated()
        controller.open(scene)
        assertEquals(2, tasks.size)
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(1, closedCount)
        controller.reload()
        assertEquals(3, tasks.size, "reloading always builds again")
    }

    @Test
    fun theLoadedActorTypesAreKeptUntilTheirClassesAreReleasedEvenWhenTheLoadIsCancelledAsItEnds() = runTest {
        val typesEntryPoint = object : CreatorEntryPoint {
            override fun createSerializationManager() = EditableMetadata.newSerializationManagerInstance(
                EditableMetadata<PreviewActor>(typeId = "Spawner", deserializeState = { error("Not read.") }, instantiate = { error("Not placed.") }),
            )
        }
        loader = EntryPointLoader { LoadedEntryPoint(entryPoint = typesEntryPoint, close = { closedCount++ }) }
        val controller = createController()
        controller.open(scene)
        assertEquals(setOf("Spawner"), controller.actorTypes.typeIds)
        controller.dispose()
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(emptySet(), controller.actorTypes.typeIds)
        assertEquals(1, closedCount)
        lateinit var cancelled: SceneEditingController
        loader = EntryPointLoader {
            cancelled.dispose()
            LoadedEntryPoint(entryPoint = typesEntryPoint, close = { closedCount++ })
        }
        cancelled = createController(scope = CoroutineScope(backgroundScope.coroutineContext + StandardTestDispatcher(testScheduler)))
        cancelled.open(scene)
        runCurrent()
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(emptySet(), cancelled.actorTypes.typeIds)
        assertEquals(2, closedCount)
    }

    @Test
    fun openingAnotherSceneReplacesTheCurrentOne() = runTest {
        val controller = createController()
        controller.open(scene)
        controller.open(otherScene)
        assertEquals(otherScene, assertIs<SceneEditingState.Open>(controller.state.value).scene)
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(0, closedCount, "both Scenes use the same classes")
        assertEquals(1, tasks.size)
    }

    @Test
    fun anotherSceneOpenedDuringABuildShowsTheNewClassesOnceTheyAreReadyWithoutBuildingAgain() = runTest {
        val controller = createController()
        controller.open(scene)
        val gate = CompletableDeferred<Unit>().also { buildGate = it }
        controller.markOutdated()
        controller.open(otherScene)
        gate.complete(Unit)
        val open = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(otherScene, open.scene)
        assertEquals(false, open.isUpdating)
        assertEquals(false, open.isOutdated)
        assertEquals(2, tasks.size)
        assertEquals(2, loadedClasspaths.size)
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(1, closedCount, "the classes shown before the build are released")
    }

    @Test
    fun classesThatMayNotRunOnceBuiltAreNotLoadedUntilTheyMay() = runTest {
        val controller = createController()
        mayRunOnceBuilt = { false.also { mayLoadChangedCode = false } }
        controller.open(scene)
        assertEquals(SceneEditingState.Failed(scene, SceneProblem.WAITING_FOR_APPROVAL), controller.state.value)
        assertEquals(0, loadedClasspaths.size)
        mayRunOnceBuilt = { true }
        controller.reload()
        val open = assertIs<SceneEditingState.Open>(controller.state.value)
        mayLoadChangedCode = true
        mayRunOnceBuilt = { false.also { mayLoadChangedCode = false } }
        controller.markOutdated()
        val waiting = assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(Triple(true, true, false), Triple(waiting.isOutdated, waiting.isWaitingForApproval, waiting.isUpdating))
        assertEquals(open.revision, waiting.revision)
        assertEquals(1 to 3, loadedClasspaths.size to tasks.size)
        mayRunOnceBuilt = { true }
        controller.reload()
        assertFalse(assertIs<SceneEditingState.Open>(controller.state.value).isOutdated)
        assertEquals(2 to 4, loadedClasspaths.size to tasks.size)
        assertEquals(0, cleanBuildRequests)
    }

    @Test
    fun aSceneOpenedOnceItsPreparedClassesMayRunBuildsThemAgain() = runTest {
        val controller = createController()
        mayRunOnceBuilt = { false }
        controller.prepare()
        mayRunOnceBuilt = { true }
        controller.open(scene)
        assertIs<SceneEditingState.Open>(controller.state.value)
        assertEquals(2, tasks.size)
    }

    private companion object {
        val CREATOR_COROUTINES = mapOf("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm" to "1.11.0")
        const val NEWER_COROUTINES = "\nlibrary.org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm=1.12.0"
        const val NEWER_COROUTINES_DESCRIPTION = "org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm 1.12.0 (Creator: 1.11.0)"
    }
}
