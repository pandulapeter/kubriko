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
import kotlinx.coroutines.test.runTest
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

    @Test
    fun aNewerProjectWhoseSettingsThisCreatorCantReadIsBrowsedWithoutItsTypes() {
        val directory = testDirectory()
        File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": { "root": "com.example.game" }, "formatVersion": 99 }""")
        assertNull(GradleWorkspaceOpener.openBlockTypeStore(directory, OwnWrites(), ProjectFormatStatus.ReadOnly(99, "9.0.0")))
        val exception = assertFailsWith<ProjectInspectionException> { GradleWorkspaceOpener.openBlockTypeStore(directory, OwnWrites(), ProjectFormatStatus.Writable) }
        assertEquals(ProjectProblem.PROJECT_FILE_VALUE_NOT_TEXT, exception.reason)
    }
}
