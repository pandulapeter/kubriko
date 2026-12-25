/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.ProjectInspectionException
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import com.pandulapeter.kubrikoCreator.recent.RecentProjectsStore
import com.pandulapeter.kubrikoCreator.session.GameLaunch
import com.pandulapeter.kubrikoCreator.session.GameProcess
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import com.pandulapeter.kubrikoCreator.template.NewProjectForm
import com.pandulapeter.kubrikoCreator.template.NewProjectRequest
import com.pandulapeter.kubrikoCreator.template.ProjectCreationException
import com.pandulapeter.kubrikoCreator.template.ProjectCreator
import com.pandulapeter.kubrikoCreator.template.ProjectTemplate
import com.pandulapeter.kubrikoCreator.template.TemplateProblem
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import com.pandulapeter.kubrikoCreator.workspace.CLOSE_GAME_TIMEOUT_IN_MILLISECONDS
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceOpener
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceStatus
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.error_no_desktop_module
import kubriko.creator.generated.resources.error_project_file_not_json
import kubriko.creator.generated.resources.error_project_folder_not_empty
import kubriko.creator.generated.resources.error_project_not_created
import kubriko.creator.generated.resources.error_project_not_created_offline
import kubriko.creator.generated.resources.error_project_not_opened
import kubriko.creator.generated.resources.status_unexpected_problem
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerTest {
    private val directory = File("/projects/game")
    private val temporaryDirectory = createTempDirectory().toFile()
    private var time = 0L
    private val recentProjectsStore = RecentProjectsStore(File(temporaryDirectory, "recent.json"), currentTimeMillis = { ++time })
    private val builds = mutableListOf<FakeProjectBuild>()

    private val form = NewProjectForm(parentDirectory = File("/projects")).withName("My Game")
    private val request = assertNotNull(form.request)
    private val openedDirectories = mutableListOf<File>()

    private fun TestScope.createController(
        creator: ProjectCreator = ProjectCreator { request, _ -> request.directory },
        ioDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
        opener: WorkspaceOpener = WorkspaceOpener { directory, scope -> openedDirectories += directory; workspace(scope) },
    ) = AppController(
        parentScope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        workspaceOpener = opener,
        projectCreator = creator,
        ioDispatcher = ioDispatcher,
        recentProjectsStore = recentProjectsStore,
    )

    private val playingDirectory = File(temporaryDirectory, "playing")
    private val playClasspathFile = SessionInitScript.playClasspathFileOf(playingDirectory)
    private val gameStopped = CompletableDeferred<Unit>()

    private fun TestScope.workspace(
        scope: CoroutineScope,
        rootDirectory: File = directory,
        runGame: suspend (GameLaunch, Map<String, String>) -> GameProcess.Exit = { _, _ -> GameProcess.Exit(0, emptyList()) },
    ) = workspaceController(
        project = CreatorProject(rootDirectory = rootDirectory, name = "game"),
        build = FakeProjectBuild().also(builds::add),
        sessionChannel = FakeSessionChannel(),
        parentScope = scope,
        ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        scanResources = { _, _ -> emptyMap() },
        runGame = runGame,
        runTool = { _, _, _ -> GameProcess.Exit(0, emptyList()) },
    )

    /**
     * A controller whose projects play a game that stops only once [gameStopped] completes, so closing one takes until then.
     */
    private fun TestScope.createSlowlyClosingController() = createController { directory, scope ->
        openedDirectories += directory
        workspace(scope, playingDirectory) { _, _ ->
            try {
                awaitCancellation()
            } finally {
                withContext(NonCancellable) { gameStopped.await() }
            }
        }
    }

    private fun AppController.openAndPlay() {
        openProject(playingDirectory)
        play(assertIs<AppScreen.Workspace>(screen.value).controller)
    }

    private fun play(workspace: WorkspaceController) {
        workspace.playing.play()
        playClasspathFile.writeText("kubrikoVersion=1.0.0\nlaunch.java=/java\nlaunch.mainClass=M\nlaunch.workingDir=/game\nlaunch.classpath=/game/classes\n")
        builds.last().currentRun.finish(isSuccessful = true)
    }

    @AfterTest
    fun tearDown() {
        gameStopped.complete(Unit)
        playClasspathFile.delete()
        temporaryDirectory.deleteRecursively()
    }

    @Test
    fun reopeningAProjectWaitsUntilThePreviousOneClosed() = runTest {
        val controller = createSlowlyClosingController()
        controller.openAndPlay()
        controller.openProject(playingDirectory)
        assertEquals(AppScreen.Opening(playingDirectory), controller.screen.value)
        assertEquals(1, openedDirectories.size)
        gameStopped.complete(Unit)
        assertEquals(2, openedDirectories.size)
        assertIs<AppScreen.Workspace>(controller.screen.value)
    }

    @Test
    fun reopeningWaitsForAGameThatDoesNotStopOnlyAsLongAsClosingGivesIt() = runTest {
        val controller = createSlowlyClosingController()
        controller.openAndPlay()
        controller.openProject(playingDirectory)
        advanceTimeBy(CLOSE_GAME_TIMEOUT_IN_MILLISECONDS - 1)
        assertEquals(1, openedDirectories.size)
        advanceTimeBy(2)
        assertEquals(2, openedDirectories.size)
    }

    @Test
    fun creatingAProjectRightAfterClosingOneWaitsForTheClose() = runTest {
        val controller = createSlowlyClosingController()
        controller.openAndPlay()
        controller.createProject(form)
        assertEquals(1, openedDirectories.size)
        gameStopped.complete(Unit)
        assertEquals(listOf(playingDirectory, request.directory), openedDirectories)
    }

    @Test
    fun quittingRightAfterClosingAProjectWaitsForThatClose() = runTest {
        val controller = createSlowlyClosingController()
        controller.openAndPlay()
        controller.closeProject()
        val closing = assertNotNull(controller.closeProject())
        assertFalse(closing.isCompleted)
        gameStopped.complete(Unit)
        assertTrue(closing.isCompleted)
    }

    @Test
    fun anUnexpectedFailureIsReportedInTheOpenProjectsConsoleAndTheRestKeepsRunning() = runTest {
        val controller = createController()
        controller.openProject(directory)
        val workspace = assertIs<AppScreen.Workspace>(controller.screen.value).controller
        controller.scope.launch { throw IllegalStateException("Broken.") }
        var hasRun = false
        controller.scope.launch { hasRun = true }
        assertTrue(hasRun)
        assertEquals(
            listOf(ConsoleEntry.Status(WorkspaceStatus.UNEXPECTED_PROBLEM, isError = true, arguments = listOf("java.lang.IllegalStateException: Broken."))),
            workspace.console.value.entries,
        )
    }

    @Test
    fun anUnexpectedProblemOnTheWelcomeScreenIsShownThere() = runTest {
        val controller = createController()
        controller.reportUnexpectedProblem(IllegalStateException("Broken."))
        assertEquals(
            AppScreen.Welcome(error = Res.string.status_unexpected_problem, errorArguments = listOf("java.lang.IllegalStateException: Broken.")),
            controller.screen.value,
        )
    }

    @Test
    fun theWelcomeScreenComesFirst() = runTest {
        assertEquals(AppScreen.Welcome(), createController { _, scope -> workspace(scope) }.screen.value)
    }

    @Test
    fun aProjectShowsTheOpeningScreenUntilItsWorkspaceIsReady() = runTest {
        val opened = CompletableDeferred<Unit>()
        val controller = createController { _, scope -> opened.await(); workspace(scope) }
        controller.openProject(directory)
        assertEquals(AppScreen.Opening(directory), controller.screen.value)
        opened.complete(Unit)
        assertIs<AppScreen.Workspace>(controller.screen.value)
    }

    @Test
    fun theOpenerReceivesTheChosenFolder() = runTest {
        val directories = mutableListOf<File>()
        createController { directory, scope -> directories += directory; workspace(scope) }.openProject(directory)
        assertEquals(listOf(directory), directories)
    }

    @Test
    fun aProjectThatCantBeUsedReturnsToWelcomeWithItsReason() = runTest {
        val controller = createController { _, _ -> throw ProjectInspectionException(ProjectProblem.NO_DESKTOP_MODULE) }
        controller.openProject(directory)
        assertEquals(AppScreen.Welcome(error = Res.string.error_no_desktop_module), controller.screen.value)
    }

    @Test
    fun aProjectWhoseProjectFileIsUnreadableReturnsToWelcomeNamingTheFileAndTheMistake() = runTest {
        val controller = createController { _, _ -> throw ProjectInspectionException(ProjectProblem.PROJECT_FILE_NOT_JSON, listOf("/projects/game/.kubriko/project.json", "3")) }
        controller.openProject(directory)
        assertEquals(
            AppScreen.Welcome(error = Res.string.error_project_file_not_json, errorArguments = listOf("/projects/game/.kubriko/project.json", "3")),
            controller.screen.value,
        )
    }

    @Test
    fun aProjectThatFailsToOpenUnexpectedlyReturnsToWelcomeSayingWhy() = runTest {
        val controller = createController { _, _ -> throw IOException("Disk full.") }
        controller.openProject(directory)
        assertEquals(AppScreen.Welcome(error = Res.string.error_project_not_opened, errorArguments = listOf("Disk full.")), controller.screen.value)
    }

    @Test
    fun closingAProjectReleasesItsWorkspace() = runTest {
        val controller = createController { _, scope -> workspace(scope) }
        controller.openProject(directory)
        controller.closeProject()
        assertEquals(AppScreen.Welcome(), controller.screen.value)
        assertTrue(builds.single().isClosed)
    }

    @Test
    fun openingAnotherProjectReleasesTheCurrentOne() = runTest {
        val controller = createController { _, scope -> workspace(scope) }
        controller.openProject(directory)
        val first = (controller.screen.value as AppScreen.Workspace).controller
        controller.openProject(File("/projects/other"))
        assertTrue(builds.first().isClosed)
        val second = (controller.screen.value as AppScreen.Workspace).controller
        assertNotSame(first, second)
        assertFalse(builds.last().isClosed)
    }

    @Test
    fun closingWhileOpeningAbandonsTheOpening() = runTest {
        val opened = CompletableDeferred<Unit>()
        val controller = createController { _, scope -> opened.await(); workspace(scope) }
        controller.openProject(directory)
        controller.closeProject()
        opened.complete(Unit)
        assertEquals(AppScreen.Welcome(), controller.screen.value)
        assertTrue(builds.isEmpty())
    }

    @Test
    fun closingAProjectJustAsItOpenedWaitsForItsWorkspaceToClose() = runTest {
        lateinit var opened: WorkspaceController
        val controller = createController(ioDispatcher = StandardTestDispatcher(testScheduler)) { _, scope ->
            workspace(scope, playingDirectory) { _, _ ->
                try {
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) { gameStopped.await() }
                }
            }.also { opened = it }
        }
        controller.openProject(playingDirectory)
        play(opened)
        assertEquals(AppScreen.Opening(playingDirectory), controller.screen.value)
        val closing = assertNotNull(controller.closeProject())
        runCurrent()
        assertFalse(closing.isCompleted)
        gameStopped.complete(Unit)
        runCurrent()
        assertTrue(closing.isCompleted)
        assertTrue(builds.single().isClosed)
    }

    @Test
    fun newProjectShowsTheNewProjectScreen() = runTest {
        val controller = createController()
        controller.showNewProject()
        assertEquals(AppScreen.NewProject(), controller.screen.value)
    }

    @Test
    fun cancellingANewProjectReturnsToWelcome() = runTest {
        val controller = createController()
        controller.showNewProject()
        controller.closeProject()
        assertEquals(AppScreen.Welcome(), controller.screen.value)
    }

    @Test
    fun newProjectKeepsWhatWasFilledInUntilAProjectIsCreatedFromIt() = runTest {
        var failure: Exception? = ProjectCreationException(TemplateProblem.NOT_CREATED_OFFLINE)
        val controller = createController(creator = { _, _ -> failure?.let { throw it } ?: File("/projects/my-game") })
        val pitched = form.copy(pitch = "A cat who herds sheep.")
        controller.showNewProject()
        controller.keepNewProjectForm(pitched)
        controller.closeProject()
        controller.showNewProject()
        assertEquals(AppScreen.NewProject(pitched), controller.screen.value)
        controller.createProject(pitched)
        controller.closeProject()
        controller.showNewProject()
        assertEquals(AppScreen.NewProject(pitched), controller.screen.value)
        failure = null
        controller.createProject(pitched)
        controller.showNewProject()
        assertEquals(AppScreen.NewProject(), controller.screen.value)
    }

    @Test
    fun aWindowBuiltAgainStartsFromTheFormAsItWasFilledIn() = runTest {
        val controller = createController()
        controller.restoreNewProjectForm()
        assertEquals(AppScreen.Welcome(), controller.screen.value)
        controller.showNewProject()
        controller.keepNewProjectForm(form)
        controller.restoreNewProjectForm()
        assertEquals(AppScreen.NewProject(form), controller.screen.value)
    }

    @Test
    fun aCreatedProjectIsOpenedRightAway() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val created = mutableListOf<NewProjectRequest>()
        val controller = createController(creator = { request, _ -> created += request; File("/projects/my-game") }, ioDispatcher = dispatcher)
        controller.createProject(form)
        assertEquals(AppScreen.CreatingProject(form), controller.screen.value)
        runCurrent()
        assertEquals(listOf(request), created)
        assertEquals(listOf(File("/projects/my-game")), openedDirectories)
        assertIs<AppScreen.Workspace>(controller.screen.value)
    }

    @Test
    fun aProjectCreatedFromAnIdeaOpensWithItsWritersRoomRequestedOnce() = runTest {
        val controller = createController(creator = { _, _ -> File("/projects/my-game") })
        controller.createProject(form.copy(pitch = "A cat who herds sheep."))
        val workspace = assertIs<AppScreen.Workspace>(controller.screen.value)
        assertEquals("A cat who herds sheep.", workspace.writersRoom?.take())
        assertEquals(null, workspace.writersRoom?.take())
        controller.openProject(File("/projects/my-game"))
        assertEquals(null, assertIs<AppScreen.Workspace>(controller.screen.value).writersRoom)
    }

    @Test
    fun aProjectThatCantBeCreatedReturnsToTheFormWithItsReason() = runTest {
        val controller = createController(creator = { _, _ -> throw ProjectCreationException(TemplateProblem.FOLDER_NOT_EMPTY) })
        controller.createProject(form)
        assertEquals(AppScreen.NewProject(form, error = Res.string.error_project_folder_not_empty), controller.screen.value)
        assertTrue(openedDirectories.isEmpty())
    }

    @Test
    fun aProjectThatFailsToBeCreatedUnexpectedlyReturnsToTheFormSayingWhy() = runTest {
        val controller = createController(creator = { _, _ -> throw IllegalStateException("Broken template.") })
        controller.createProject(form)
        assertEquals(AppScreen.NewProject(form, error = Res.string.error_project_not_created, errorArguments = listOf("Broken template.")), controller.screen.value)
    }

    @Test
    fun anIncompleteFormCreatesNothing() = runTest {
        val controller = createController(creator = { _, _ -> error("Nothing is created.") })
        controller.showNewProject()
        controller.createProject(NewProjectForm(parentDirectory = File("/projects")))
        assertEquals(AppScreen.NewProject(), controller.screen.value)
    }

    @Test
    fun aFailedCreationKeepsTheTemplateChosenBeforeTheIdea() = runTest {
        val fromIdea = form.copy(template = ProjectTemplate.STARTER, pitch = "A cat who herds sheep.")
        val controller = createController(creator = { _, _ -> throw ProjectCreationException(TemplateProblem.NOT_CREATED_OFFLINE) })
        controller.createProject(fromIdea)
        assertEquals(fromIdea, assertIs<AppScreen.NewProject>(controller.screen.value).form)
    }

    @Test
    fun anErrorDuringCreationStillComesBackToTheFormBeforeItIsReported() = runTest {
        val controller = createController(creator = { _, _ -> throw StackOverflowError() })
        controller.createProject(form)
        assertEquals(AppScreen.NewProject(form, error = Res.string.error_project_not_created, errorArguments = listOf("java.lang.StackOverflowError")), controller.screen.value)
    }

    @Test
    fun aProjectCreatedWithoutANetworkReturnsToTheFormSayingSo() = runTest {
        val controller = createController(creator = { _, _ -> throw ProjectCreationException(TemplateProblem.NOT_CREATED_OFFLINE) })
        controller.createProject(form)
        assertEquals(AppScreen.NewProject(form, error = Res.string.error_project_not_created_offline), controller.screen.value)
    }

    @Test
    fun closingWhileCreatingNeverOpensTheProject() = runTest {
        lateinit var controller: AppController
        var createdCount = 0
        controller = createController(creator = { request, _ -> createdCount++; controller.closeProject(); request.directory })
        controller.createProject(form)
        assertEquals(1, createdCount)
        assertEquals(AppScreen.Welcome(), controller.screen.value)
        assertTrue(openedDirectories.isEmpty())
    }

    @Test
    fun closingBeforeCreationStartsNeverCreatesTheProject() = runTest {
        var createdCount = 0
        val controller = createController(creator = { request, _ -> createdCount++; request.directory }, ioDispatcher = StandardTestDispatcher(testScheduler))
        controller.createProject(form)
        controller.closeProject()
        runCurrent()
        assertEquals(0, createdCount)
        assertEquals(AppScreen.Welcome(), controller.screen.value)
    }

    @Test
    fun anOpenedProjectIsRememberedFirst() = runTest {
        val existing = File(temporaryDirectory, "existing").apply { mkdirs() }
        recentProjectsStore.add(existing, "existing")
        val project = File(temporaryDirectory, "game").apply { mkdirs() }
        val controller = createController(opener = { _, scope -> workspace(scope) })
        controller.openProject(project)
        assertEquals(listOf(project.path, existing.path), controller.recentProjects.value.map { it.path })
        assertEquals("game", controller.recentProjects.value.first().name)
    }

    @Test
    fun aProjectThatFailsToOpenIsNotRemembered() = runTest {
        val controller = createController(opener = { _, _ -> throw IOException("Not a build.") })
        controller.openProject(File(temporaryDirectory, "broken").apply { mkdirs() })
        assertTrue(controller.recentProjects.value.isEmpty())
    }

    @Test
    fun recentProjectsAreLoadedAndCanBeForgotten() = runTest {
        val existing = File(temporaryDirectory, "existing").apply { mkdirs() }
        recentProjectsStore.add(existing, "existing")
        val controller = createController()
        val project = controller.recentProjects.value.single()
        controller.forgetRecentProject(project)
        assertTrue(controller.recentProjects.value.isEmpty())
        assertTrue(recentProjectsStore.load().isEmpty())
    }

    @Test
    fun theJobOfSeveralCompletesOnlyOnceAllOfThemDidHoweverTheyDid() {
        val first = Job()
        val second = Job()
        val all = AppController.allOf(listOf(first, second))
        first.cancel()
        assertFalse(all.isCompleted)
        second.complete()
        assertTrue(all.isCompleted)
    }
}
