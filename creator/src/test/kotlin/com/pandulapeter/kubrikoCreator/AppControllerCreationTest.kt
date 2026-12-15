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

import com.pandulapeter.kubrikoCreator.recent.RecentProjectsStore
import com.pandulapeter.kubrikoCreator.template.CreationProgress
import com.pandulapeter.kubrikoCreator.template.CreationStep
import com.pandulapeter.kubrikoCreator.template.NewProjectForm
import com.pandulapeter.kubrikoCreator.template.ProjectCreator
import com.pandulapeter.kubrikoCreator.testing.blockingTest
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.status_unexpected_problem
import java.io.File
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Creating a project on real threads, since cancelling one interrupts the thread it is created on.
 */
class AppControllerCreationTest {
    private val parentScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val parentDirectory = testDirectory()
    private val form = NewProjectForm(parentDirectory = parentDirectory).withName("My Game")
    private val directory = File(parentDirectory, "my-game")

    private fun controller(creator: ProjectCreator) = AppController(
        parentScope = parentScope,
        workspaceOpener = { _, _ -> error("Nothing is opened.") },
        projectCreator = creator,
        ioDispatcher = Dispatchers.IO,
        recentProjectsStore = RecentProjectsStore(File(parentDirectory, "recent.json")),
    )

    @AfterTest
    fun tearDown() {
        parentScope.cancel()
    }

    @Test
    fun cancellingACreationComesBackToTheFormAndInterruptsTheCreation() = blockingTest {
        val started = CountDownLatch(1)
        val interrupted = CompletableDeferred<Unit>()
        val controller = controller { _, _ ->
            started.countDown()
            try {
                Thread.sleep(Long.MAX_VALUE)
                error("Not interrupted.")
            } catch (exception: InterruptedException) {
                interrupted.complete(Unit)
                throw exception
            }
        }
        controller.createProject(form)
        started.await()
        controller.cancelCreatingProject()
        assertEquals(AppScreen.NewProject(form), controller.screen.value)
        interrupted.await()
    }

    @Test
    fun theNextCreationWaitsUntilTheCancelledOneCleanedUp() = blockingTest {
        val events = Collections.synchronizedList(mutableListOf<String>())
        val firstStarted = CountDownLatch(1)
        val cleanUp = CountDownLatch(1)
        val secondStarted = CompletableDeferred<Unit>()
        var calls = 0
        val controller = controller { _, _ ->
            if (++calls == 1) {
                firstStarted.countDown()
                try {
                    Thread.sleep(Long.MAX_VALUE)
                } catch (exception: InterruptedException) {
                    cleanUp.await()
                    events += "first cleaned up"
                    throw exception
                }
            }
            events += "second started"
            secondStarted.complete(Unit)
            throw InterruptedException()
        }
        controller.createProject(form)
        firstStarted.await()
        controller.cancelCreatingProject()
        controller.createProject(form)
        cleanUp.countDown()
        secondStarted.await()
        assertEquals(listOf("first cleaned up", "second started"), events.toList())
    }

    /**
     * A controller whose creation finishes only once the test cancelled it, as if the cancel came right as it finished.
     */
    private fun finishingAsCancelled(created: CountDownLatch, cancelled: CountDownLatch) = controller { request, _ ->
        request.directory.mkdirs()
        File(request.directory, "settings.gradle.kts").writeText("")
        created.countDown()
        while (true) {
            try {
                cancelled.await()
                break
            } catch (_: InterruptedException) {
            }
        }
        request.directory
    }

    @Test
    fun aProjectFinishedJustAsItWasCancelledIsRemoved() = blockingTest {
        val created = CountDownLatch(1)
        val cancelled = CountDownLatch(1)
        val controller = finishingAsCancelled(created, cancelled)
        controller.createProject(form)
        created.await()
        controller.cancelCreatingProject()
        cancelled.countDown()
        controller.closeProject()?.join()
        assertFalse(directory.exists())
    }

    @Test
    fun anEmptyFolderThatWasThereStaysWhenAProjectFinishedJustAsItWasCancelledIsRemoved() = blockingTest {
        directory.mkdirs()
        val created = CountDownLatch(1)
        val cancelled = CountDownLatch(1)
        val controller = finishingAsCancelled(created, cancelled)
        controller.createProject(form)
        created.await()
        controller.cancelCreatingProject()
        cancelled.countDown()
        controller.closeProject()?.join()
        assertEquals(emptyList(), directory.list()?.toList())
    }

    @Test
    fun anErrorAfterTheCreationWasCancelledIsStillReported() = blockingTest {
        val started = CountDownLatch(1)
        val controller = controller { _, _ ->
            started.countDown()
            try {
                Thread.sleep(Long.MAX_VALUE)
            } catch (_: InterruptedException) {
            }
            throw StackOverflowError()
        }
        controller.createProject(form)
        started.await()
        controller.cancelCreatingProject()
        controller.closeProject()?.join()
        assertEquals(AppScreen.Welcome(error = Res.string.status_unexpected_problem, errorArguments = listOf("java.lang.StackOverflowError")), controller.screen.value)
    }

    /**
     * A controller whose creation hands its way of reporting to the test, then goes on until it is cancelled, which it
     * takes only once [cleanUp] lets it.
     */
    private fun reportingTo(reports: LinkedBlockingQueue<(CreationProgress) -> Unit>, cleanUp: CountDownLatch) = controller { _, onProgress ->
        reports += onProgress
        try {
            Thread.sleep(Long.MAX_VALUE)
            error("Not interrupted.")
        } catch (exception: InterruptedException) {
            cleanUp.await()
            throw exception
        }
    }

    @Test
    fun theCreatingScreenFollowsTheProgress() = blockingTest {
        val reports = LinkedBlockingQueue<(CreationProgress) -> Unit>()
        val controller = reportingTo(reports, cleanUp = CountDownLatch(0))
        controller.createProject(form)
        val report = reports.take()
        val creation = assertNotNull(controller.creation.value)
        assertNull(creation.progress.value)
        val download = CreationProgress(CreationStep.DOWNLOADING_GRADLE, detail = "gradle.zip", fraction = 0.5f)
        listOf(CreationProgress(CreationStep.WRITING_FILES), download).forEach { progress ->
            report(progress)
            assertEquals(progress, creation.progress.value)
        }
        assertEquals(AppScreen.CreatingProject(form), controller.screen.value)
        assertFalse(controller.isWaitingForPreviousProject.value)
    }

    @Test
    fun aProgressEventAfterCancellingLeavesTheForm() = blockingTest {
        val reports = LinkedBlockingQueue<(CreationProgress) -> Unit>()
        val controller = reportingTo(reports, cleanUp = CountDownLatch(0))
        controller.createProject(form)
        val lateReport = reports.take()
        controller.cancelCreatingProject()
        lateReport(CreationProgress(CreationStep.DOWNLOADING_GRADLE))
        assertEquals(AppScreen.NewProject(form), controller.screen.value)
        assertNull(controller.creation.value)
        controller.createProject(form)
        reports.take()
        lateReport(CreationProgress(CreationStep.DOWNLOADING_GRADLE))
        assertNull(assertNotNull(controller.creation.value).progress.value, "the creation after it doesn't show it either")
    }

    @Test
    fun aCreationSaysItWaitsWhileTheCancelledOneCleansUp() = blockingTest {
        val reports = LinkedBlockingQueue<(CreationProgress) -> Unit>()
        val cleanUp = CountDownLatch(1)
        val controller = reportingTo(reports, cleanUp)
        controller.createProject(form)
        reports.take()
        controller.cancelCreatingProject()
        controller.createProject(form)
        controller.isWaitingForPreviousProject.first { it }
        cleanUp.countDown()
        reports.take()
        assertFalse(controller.isWaitingForPreviousProject.value)
    }
}
