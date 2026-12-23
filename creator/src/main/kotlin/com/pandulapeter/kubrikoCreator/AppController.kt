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

import com.pandulapeter.kubrikoCreator.foundation.unexpectedProblemHandler
import com.pandulapeter.kubrikoCreator.gradle.ProjectInspectionException
import com.pandulapeter.kubrikoCreator.recent.RecentProject
import com.pandulapeter.kubrikoCreator.recent.RecentProjectsStore
import com.pandulapeter.kubrikoCreator.template.CreationFailure
import com.pandulapeter.kubrikoCreator.template.CreationProgress
import com.pandulapeter.kubrikoCreator.template.NewProjectForm
import com.pandulapeter.kubrikoCreator.template.NewProjectRequest
import com.pandulapeter.kubrikoCreator.template.ProjectCreationException
import com.pandulapeter.kubrikoCreator.template.ProjectCreator
import com.pandulapeter.kubrikoCreator.ui.resource
import com.pandulapeter.kubrikoCreator.ui.texts.toResource
import com.pandulapeter.kubrikoCreator.workspace.CLOSE_COMMANDS_TIMEOUT_IN_MILLISECONDS
import com.pandulapeter.kubrikoCreator.workspace.CLOSE_GAME_TIMEOUT_IN_MILLISECONDS
import com.pandulapeter.kubrikoCreator.workspace.CLOSE_WRITE_TIMEOUT_IN_MILLISECONDS
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceOpener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.error_project_not_opened
import kubriko.creator.generated.resources.status_unexpected_problem
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.TimeSource

/**
 * Creates, opens, and closes projects, deciding which [AppScreen] the window shows.
 */
internal class AppController(
    parentScope: CoroutineScope,
    private val workspaceOpener: WorkspaceOpener,
    private val projectCreator: ProjectCreator,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val recentProjectsStore: RecentProjectsStore = RecentProjectsStore.default(),
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {
    /**
     * Where everything app-wide runs: what one of its coroutines throws unexpectedly is reported
     * ([reportUnexpectedProblem]), and the others keep running.
     */
    val scope = CoroutineScope(parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]) + unexpectedProblemHandler(::reportUnexpectedProblem))
    private val _screen = MutableStateFlow<AppScreen>(AppScreen.Welcome())
    val screen = _screen.asStateFlow()
    private val _creation = MutableStateFlow<CreationActivity?>(null)

    /**
     * How the project being created is coming along, kept apart from [screen], which only says that one is, so that a late
     * report can't bring back a screen that was left. Null while none is created.
     */
    val creation = _creation.asStateFlow()
    private val _isWaitingForPreviousProject = MutableStateFlow(false)

    /**
     * Whether an opening or a creation waits for the project before it to close, or to be removed if it was cancelled.
     */
    val isWaitingForPreviousProject = _isWaitingForPreviousProject.asStateFlow()
    private val _recentProjects = MutableStateFlow(emptyList<RecentProject>())

    /**
     * The projects opened recently, newest first, those whose folders are gone too, which the welcome screen shows greyed.
     */
    val recentProjects = _recentProjects.asStateFlow()

    /**
     * The commands of the open project, which the AI connection runs tool calls with.
     */
    val openProjectCommands get() = (_screen.value as? AppScreen.Workspace)?.controller?.commands

    /**
     * Says that something failed that nothing expected to: in the open project's console, or on the welcome screen. On the
     * other screens it is only printed.
     */
    fun reportUnexpectedProblem(exception: Throwable) {
        when (val screen = _screen.value) {
            is AppScreen.Workspace -> screen.controller.reportUnexpectedProblem(exception)
            is AppScreen.Welcome -> _screen.value = AppScreen.Welcome(error = Res.string.status_unexpected_problem, errorArguments = listOf(exception.toString()))
            else -> Unit
        }
    }

    init {
        scope.launch {
            _recentProjects.value = withContext(ioDispatcher) { recentProjectsStore.load() }
        }
    }

    fun forgetRecentProject(project: RecentProject) {
        _recentProjects.value = _recentProjects.value - project
        scope.launch(ioDispatcher) { recentProjectsStore.remove(project.path) }
    }
    private var job: Job? = null
    private var closing: Job? = null

    /**
     * The New project form as it was last filled in, kept however it was left until a project is created from it.
     */
    private var newProjectForm: NewProjectForm? = null

    fun showNewProject() {
        closeProject()
        _screen.value = AppScreen.NewProject(newProjectForm)
    }

    fun keepNewProjectForm(form: NewProjectForm) {
        newProjectForm = form
    }

    /**
     * Has the New project screen, if it is shown, start from the form as it is filled in now, for a window built again after
     * its UI threw.
     */
    fun restoreNewProjectForm() {
        val screen = _screen.value as? AppScreen.NewProject ?: return
        _screen.value = screen.copy(form = newProjectForm ?: screen.form)
    }

    /**
     * Creates the project [form] asks for, if it is complete, and opens it; a creation that fails comes back to [form].
     */
    fun createProject(form: NewProjectForm) {
        val request = form.request ?: return
        closeProject()
        newProjectForm = form
        val activity = CreationActivity(startedAt = timeSource.markNow())
        _creation.value = activity
        _screen.value = AppScreen.CreatingProject(form)
        launchOperation {
            val directory = try {
                create(request, activity::report)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Throwable) {
                if (isActive) {
                    val failure = exception as? ProjectCreationException ?: CreationFailure.of(request.directory, exception)
                    _screen.value = AppScreen.NewProject(form, error = failure.targetProblem?.toResource() ?: failure.reason.resource, errorArguments = failure.arguments)
                }
                if (exception !is Exception) throw exception
                ensureActive()
                return@launchOperation
            }
            newProjectForm = null
            openProject(directory, writersRoomPitch = request.pitch)
        }
    }

    /**
     * Cancels the project being created, coming back to its form; what was written is removed in the background, and the
     * next project waits for that.
     */
    fun cancelCreatingProject() {
        val creating = _screen.value as? AppScreen.CreatingProject ?: return
        closeProject()
        _screen.value = AppScreen.NewProject(creating.form)
    }

    /**
     * Creates the project [request] asks for, telling [onProgress] how it goes, and interrupting the creation when this is
     * cancelled. A project finished just as it was cancelled is removed, as the creation removes one cancelled halfway,
     * leaving a folder that was there before.
     */
    private suspend fun create(request: NewProjectRequest, onProgress: (CreationProgress) -> Unit): File {
        val didExist = withContext(ioDispatcher) { request.directory.exists() }
        var created: File? = null
        try {
            val directory = runInterruptible(ioDispatcher) { projectCreator.create(request, onProgress).also { created = it } }
            currentCoroutineContext().ensureActive()
            return directory
        } catch (exception: CancellationException) {
            created?.let { directory ->
                withContext(NonCancellable + ioDispatcher) {
                    directory.deleteRecursively()
                    if (didExist) directory.mkdirs()
                }
            }
            throw exception
        }
    }

    /**
     * Opens the project in [directory], starting its writers' room from [writersRoomPitch] if there is one.
     */
    fun openProject(directory: File, writersRoomPitch: String? = null) {
        closeProject()
        _screen.value = AppScreen.Opening(directory)
        launchOperation {
            _screen.value = try {
                val workspace = workspaceOpener.open(directory, scope)
                try {
                    _recentProjects.value = withContext(ioDispatcher) { recentProjectsStore.add(directory, workspace.project.name) }
                } catch (exception: CancellationException) {
                    // Whoever waits for this opening to end, such as the next one, needs the project's lock free.
                    withContext(NonCancellable) { workspace.close().join() }
                    throw exception
                }
                AppScreen.Workspace(workspace, writersRoomPitch?.let(::WritersRoomRequest))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: ProjectInspectionException) {
                AppScreen.Welcome(error = exception.reason.resource, errorArguments = exception.arguments)
            } catch (exception: Exception) {
                exception.printStackTrace()
                AppScreen.Welcome(error = Res.string.error_project_not_opened, errorArguments = listOf(exception.message ?: exception.toString()))
            }
        }
    }

    /**
     * Starts [operation] once the previous project is out of its way, as the current job only once it's assigned, so a
     * close coming from inside the operation can cancel it however the scope dispatches.
     */
    private fun launchOperation(operation: suspend CoroutineScope.() -> Unit) {
        val previous = job
        val operationJob = scope.launch(start = CoroutineStart.LAZY) {
            _isWaitingForPreviousProject.value = true
            try {
                // A cancelled creation removes what it wrote, which may be where this one writes; it bounds its own wait for Gradle.
                previous?.join()
                awaitClosing()
            } finally {
                // One cancelled while it waits leaves the flag to the one after it, which waits by then.
                if (job === coroutineContext[Job]) _isWaitingForPreviousProject.value = false
            }
            operation()
        }
        job = operationJob
        operationJob.start()
    }

    /**
     * Waits until the project closed last is closed, so that a project opened again doesn't load its types while the old
     * workspace still writes them.
     */
    private suspend fun awaitClosing() {
        withTimeoutOrNull(CLOSING_TIMEOUT_IN_MILLISECONDS) { closing?.join() }
    }

    /**
     * Closes the open project, if any.
     *
     * @return The job that finishes once the project closed last (this one, or one closed earlier and still closing) has
     *   its game gone and its changes written, and an opening or creation cancelled has cleaned up after itself, which an
     *   app that is quitting, and the next opening, wait for.
     */
    fun closeProject(): Job? {
        val operation = job?.also { it.cancel() }
        val workspaceClosing = (_screen.value as? AppScreen.Workspace)?.controller?.close()
        val unfinished = listOfNotNull(closing, operation, workspaceClosing).filterNot { it.isCompleted }.distinct()
        closing = if (unfinished.size > 1) allOf(unfinished) else unfinished.firstOrNull() ?: closing
        _creation.value = null
        _screen.value = AppScreen.Welcome()
        return closing
    }

    companion object {
        /**
         * A job that completes once all of [jobs] did, however they did, belonging to no scope, since the app's may be
         * cancelled already while what it waits for still runs.
         */
        internal fun allOf(jobs: List<Job>): Job = Job().also { all ->
            val remaining = AtomicInteger(jobs.size)
            jobs.forEach { job -> job.invokeOnCompletion { if (remaining.decrementAndGet() == 0) all.complete() } }
        }

        /**
         * How long closing a project may take after its waits for the changes requested ([CLOSE_COMMANDS_TIMEOUT_IN_MILLISECONDS]),
         * the game ([CLOSE_GAME_TIMEOUT_IN_MILLISECONDS]), and a failed write ([CLOSE_WRITE_TIMEOUT_IN_MILLISECONDS]) ran
         * out: stopping its work, releasing its lock, and starting to close its Gradle connection, which may take longer than this
         * (a stuck build), so it always comes last.
         */
        private const val CLOSE_WORK_MARGIN_IN_MILLISECONDS = 5_000L

        /**
         * How long quitting, and opening a project, wait for the open project to close, so that a write that never ends
         * can't keep the window open. It outlasts every bounded wait of the project's own close but the Gradle connection's,
         * so the project's writes are always made, and its lock released, first.
         */
        const val CLOSING_TIMEOUT_IN_MILLISECONDS =
            CLOSE_COMMANDS_TIMEOUT_IN_MILLISECONDS + CLOSE_GAME_TIMEOUT_IN_MILLISECONDS + CLOSE_WRITE_TIMEOUT_IN_MILLISECONDS +
                CLOSE_WORK_MARGIN_IN_MILLISECONDS
    }
}
