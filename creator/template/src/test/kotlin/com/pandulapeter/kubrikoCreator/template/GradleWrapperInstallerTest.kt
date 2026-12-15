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

import org.gradle.tooling.events.FinishEvent
import org.gradle.tooling.events.OperationDescriptor
import org.gradle.tooling.events.OperationResult
import org.gradle.tooling.events.ProgressEvent
import org.gradle.tooling.events.StartEvent
import org.gradle.tooling.events.StatusEvent
import org.gradle.tooling.events.download.FileDownloadOperationDescriptor
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GradleWrapperInstallerTest {
    private val download = Download(URI("https://services.gradle.org/distributions/gradle-9.9.4-bin.zip?mirror=1"))

    @Test
    fun aDownloadSaysItsFileAndHowMuchOfItIsThere() {
        assertEquals(
            CreationProgress(CreationStep.DOWNLOADING_GRADLE, detail = "gradle-9.9.4-bin.zip", fraction = 0.25f),
            GradleWrapperInstaller.creationProgressOf(Status(download, progress = 50, total = 200)),
        )
    }

    @Test
    fun aDownloadOfUnknownSizeHasNoFraction() {
        listOf(0L, -1L).forEach { total ->
            assertEquals(
                CreationProgress(CreationStep.DOWNLOADING_GRADLE, detail = "gradle-9.9.4-bin.zip"),
                GradleWrapperInstaller.creationProgressOf(Status(download, progress = 50, total = total)),
            )
        }
    }

    @Test
    fun aDownloadThatEndedLeavesTheStepAlone() {
        assertEquals(CreationProgress(CreationStep.DOWNLOADING_GRADLE), GradleWrapperInstaller.creationProgressOf(Finish(download)))
    }

    @Test
    fun anyOtherEventSaysNothing() {
        assertNull(GradleWrapperInstaller.creationProgressOf(Status(Other, progress = 1, total = 2)))
        assertNull(GradleWrapperInstaller.creationProgressOf(Start(download)))
    }

    private class Download(private val uri: URI) : FileDownloadOperationDescriptor {
        override fun getUri() = uri

        override fun getName() = "Download $uri"

        override fun getDisplayName() = name

        override fun getParent(): OperationDescriptor? = null
    }

    private object Other : OperationDescriptor {
        override fun getName() = "Compile"

        override fun getDisplayName() = name

        override fun getParent(): OperationDescriptor? = null
    }

    private abstract class Event(private val descriptor: OperationDescriptor) : ProgressEvent {
        override fun getEventTime() = 0L

        override fun getDisplayName() = descriptor.displayName

        override fun getDescriptor() = descriptor
    }

    private class Status(descriptor: OperationDescriptor, private val progress: Long, private val total: Long) :
        Event(descriptor),
        StatusEvent {
        override fun getProgress() = progress

        override fun getTotal() = total

        override fun getUnit() = "bytes"
    }

    private class Start(descriptor: OperationDescriptor) :
        Event(descriptor),
        StartEvent

    private class Finish(descriptor: OperationDescriptor) :
        Event(descriptor),
        FinishEvent {
        override fun getResult(): OperationResult = error("The result isn't read.")
    }
}
