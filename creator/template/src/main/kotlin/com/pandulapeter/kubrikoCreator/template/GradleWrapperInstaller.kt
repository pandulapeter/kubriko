/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.gradle.ToolingOutcome
import org.gradle.tooling.GradleConnector
import org.gradle.tooling.events.FinishEvent
import org.gradle.tooling.events.OperationType
import org.gradle.tooling.events.ProgressEvent
import org.gradle.tooling.events.ProgressListener
import org.gradle.tooling.events.StatusEvent
import org.gradle.tooling.events.download.FileDownloadOperationDescriptor
import java.io.File
import kotlin.time.Duration.Companion.seconds

/**
 * Generates the wrapper by running Gradle's own `wrapper` task, so Kubriko Creator doesn't have to ship the wrapper's
 * binary files.
 */
internal object GradleWrapperInstaller : WrapperInstaller {

    override fun install(projectDirectory: File, gradleVersion: String, onProgress: (CreationProgress) -> Unit) {
        val cancellation = GradleConnector.newCancellationTokenSource()
        val outcome = ToolingOutcome<Void?>(cancel = cancellation::cancel, stopTimeout = STOP_TIMEOUT)
        val connection = GradleConnector.newConnector()
            .forProjectDirectory(projectDirectory)
            .useGradleVersion(gradleVersion)
            .connect()
        var isStarted = false
        try {
            // The wrapper task writes the version of the Gradle running it, which useGradleVersion pins.
            connection.newBuild()
                .forTasks("wrapper")
                .withCancellationToken(cancellation.token())
                .addProgressListener(ProgressListener { event -> creationProgressOf(event)?.let(onProgress) }, setOf(OperationType.FILE_DOWNLOAD))
                .run(outcome)
            isStarted = true
            outcome.awaitBlocking()
        } finally {
            // Closing waits for the operation, so one that never confirmed its cancel keeps its connection.
            if (outcome.hasEnded || !isStarted) connection.close()
        }
    }

    /**
     * What [event] says about a download, of Gradle itself or of what its build needs: how far it is, or, once it ended,
     * the step alone. Null for any other event.
     */
    internal fun creationProgressOf(event: ProgressEvent): CreationProgress? {
        val download = event.descriptor as? FileDownloadOperationDescriptor ?: return null
        return when (event) {
            is StatusEvent -> CreationProgress(
                step = CreationStep.DOWNLOADING_GRADLE,
                detail = download.uri.path?.substringAfterLast('/')?.ifEmpty { null },
                fraction = if (event.total > 0) (event.progress.toFloat() / event.total).coerceIn(0f, 1f) else null,
            )
            is FinishEvent -> CreationProgress(CreationStep.DOWNLOADING_GRADLE)
            else -> null
        }
    }

    /**
     * How long a cancelled download is waited for before what was written is removed anyway, so that a Gradle that never
     * confirms the cancel can't hold the creation, the next one, or quitting.
     */
    private val STOP_TIMEOUT = 30.seconds
}
