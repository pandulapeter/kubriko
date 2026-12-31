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

import com.pandulapeter.kubrikoCreator.foundation.CreatorConfiguration
import com.pandulapeter.kubrikoCreator.gradle.ProjectInspectionException
import com.pandulapeter.kubrikoCreator.project.FormatMigration
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectFormat
import com.pandulapeter.kubrikoCreator.project.ProjectFormatStatus
import com.pandulapeter.kubrikoCreator.project.ProjectLock
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GradleWorkspaceOpenerTest {
    private val opener = GradleWorkspaceOpener(CreatorConfiguration.load(), loadCreatorLibraries = { emptyMap() })

    @Test
    fun aFolderThatIsNotAGradleProjectIsRefused() = runTest {
        val exception = assertFailsWith<ProjectInspectionException> { opener.open(testDirectory(), backgroundScope) }
        assertEquals(ProjectProblem.NOT_A_GRADLE_PROJECT, exception.reason)
    }

    @Test
    fun aProjectWhoseFormatCantBeUpgradedIsRefused() = runTest {
        val directory = testDirectory()
        File(directory, "settings.gradle.kts").writeText("rootProject.name = \"game\"\n")
        File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        val failingOpener = GradleWorkspaceOpener(
            configuration = CreatorConfiguration.load(),
            loadCreatorLibraries = { emptyMap() },
            formatOf = { ProjectFormat(it, creatorVersion = "1.0.0", migrations = listOf(FormatMigration { throw IOException("Disk full.") })) },
        )
        val exception = assertFailsWith<ProjectInspectionException> { failingOpener.open(directory, backgroundScope) }
        assertEquals(ProjectProblem.FORMAT_NOT_UPGRADED_ON_OPEN, exception.reason)
        assertNotNull(ProjectLock.acquire(directory)).close()
    }

    @Test
    fun aProjectOpenElsewhereIsRefusedBeforeAnythingIsWritten() = runTest {
        val directory = testDirectory()
        File(directory, "settings.gradle.kts").writeText("rootProject.name = \"game\"\n")
        File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        var wasPrepared = false
        val openerPreparing = GradleWorkspaceOpener(
            configuration = CreatorConfiguration.load(),
            loadCreatorLibraries = { emptyMap() },
            formatOf = { ProjectFormat(it, creatorVersion = "1.0.0", migrations = listOf(FormatMigration { wasPrepared = true })) },
        )
        ProjectLock.acquire(directory).use {
            val exception = assertFailsWith<ProjectInspectionException> { openerPreparing.open(directory, backgroundScope) }
            assertEquals(ProjectProblem.OPEN_ELSEWHERE, exception.reason)
        }
        assertFalse(wasPrepared)
    }

    @Test
    fun whatAKilledCreatorLeftHalfWrittenIsDeletedAsTheProjectOpens() = runTest {
        val directory = testDirectory()
        File(directory, "settings.gradle.kts").writeText("rootProject.name = \"game\"\n")
        File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": { "root": "com.example.game" } }""")
        val leftover = File(directory, ".kubriko/actors/.Ball.json.1a2b3c4d.creator-write.tmp").apply { parentFile.mkdirs() }
        leftover.writeText("{")
        leftover.setLastModified(0)
        assertFailsWith<ProjectInspectionException> { opener.open(directory, backgroundScope) }
        assertFalse(leftover.exists())
    }

    @Test
    fun aFailedOpeningReleasesTheLock() = runTest {
        val directory = testDirectory()
        File(directory, "settings.gradle.kts").writeText("rootProject.name = \"game\"\n")
        val settingsFile = File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }
        settingsFile.writeText("{}")
        assertFailsWith<ProjectInspectionException> { opener.open(directory, backgroundScope) }
        assertNotNull(ProjectLock.acquire(directory)).close()
    }

    @Test
    fun aProjectWhoseProjectFileIsInvalidIsRefusedNamingTheFileAndTheMistake() = runTest {
        val directory = testDirectory()
        File(directory, "settings.gradle.kts").writeText("rootProject.name = \"game\"\n")
        val settingsFile = File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }
        settingsFile.writeText("{\n  \"packageName\": \"com.example.game\",\n}\n")
        val exception = assertFailsWith<ProjectInspectionException> { opener.open(directory, backgroundScope) }
        assertEquals(ProjectProblem.PROJECT_FILE_NOT_JSON, exception.reason)
        assertEquals(listOf(settingsFile.path, "2"), exception.arguments)
    }

    @Test
    fun aProjectFileWithoutItsPackageNameIsNamedToo() = runTest {
        val directory = testDirectory()
        File(directory, "settings.gradle.kts").writeText("rootProject.name = \"game\"\n")
        val settingsFile = File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }
        settingsFile.writeText("{}")
        val exception = assertFailsWith<ProjectInspectionException> { opener.open(directory, backgroundScope) }
        assertEquals(ProjectProblem.PROJECT_FILE_VALUE_MISSING, exception.reason)
        assertEquals(listOf(settingsFile.path, "packageName"), exception.arguments)
    }

    /**
     * How many changes made outside a project notices that [duringOpening] and [afterOpening] make while it opens. Nothing in the
     * workspace's scope runs until it is open, and its builds fail at once, since their Gradle doesn't exist.
     */
    private suspend fun changesNoticed(duringOpening: (File) -> Unit = {}, migrations: List<FormatMigration> = emptyList(), afterOpening: (File) -> Unit = {}): Int {
        val directory = testDirectory()
        File(directory, "settings.gradle.kts").writeText("rootProject.name = \"game\"\n")
        File(directory, "gradle/wrapper/gradle-wrapper.properties").apply { parentFile.mkdirs() }.writeText("distributionUrl=${File(directory, "missing.zip").toURI()}\n")
        File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        val scheduler = TestCoroutineScheduler()
        val scope = CoroutineScope(StandardTestDispatcher(scheduler) + Job())
        val opener = GradleWorkspaceOpener(
            configuration = CreatorConfiguration.load(),
            loadCreatorLibraries = { emptyMap() },
            isKubrikoAvailable = { true },
            formatOf = { ProjectFormat(it, creatorVersion = "1.0.0", migrations = migrations).also { _ -> duringOpening(directory) } },
        )
        try {
            val controller = opener.open(directory, scope)
            afterOpening(directory)
            // The looks read the files on other threads, so each needs real time between the steps of the scheduler's.
            withContext(Dispatchers.IO) {
                repeat(300) {
                    scheduler.advanceTimeBy(20)
                    Thread.sleep(5)
                }
            }
            return controller.outsideChanges.value
        } finally {
            scope.cancel()
            scheduler.advanceUntilIdle()
        }
    }

    @Test
    fun whatChangesOutsideWhileAProjectOpensIsNoticed() = runTest {
        assertEquals(0, changesNoticed())
        assertEquals(1, changesNoticed(afterOpening = { File(it, ".kubriko/actors/Door.json").apply { parentFile.mkdirs() }.writeText("""{"name":"Door"}""") }))
        assertEquals(1, changesNoticed(duringOpening = { File(it, ".kubriko/project.json").appendText("\n") }))
    }

    @Test
    fun whatAMigrationRecordsAsAProjectOpensIsNoOutsideChange() = runTest {
        val migrations = listOf(FormatMigration { File(it, ".kubriko/project.json").appendText("\n") }, FormatMigration {})
        assertEquals(0, changesNoticed(migrations = migrations))
        assertEquals(1, changesNoticed(migrations = migrations, duringOpening = { File(it, ".kubriko/project.json").appendText("\n") }))
    }

    @Test
    fun aNewerProjectWhoseSettingsThisCreatorCantReadIsBrowsedWithoutItsTypes() {
        val directory = testDirectory()
        File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": { "root": "com.example.game" }, "formatVersion": 99 }""")
        assertNull(GradleWorkspaceOpener.openBlockTypeStore(directory, OwnWrites(), ProjectFormatStatus.ReadOnly(99, "9.0.0")))
        val exception = assertFailsWith<ProjectInspectionException> { GradleWorkspaceOpener.openBlockTypeStore(directory, OwnWrites(), ProjectFormatStatus.Writable) }
        assertEquals(ProjectProblem.PROJECT_FILE_VALUE_NOT_TEXT, exception.reason)
    }
}
