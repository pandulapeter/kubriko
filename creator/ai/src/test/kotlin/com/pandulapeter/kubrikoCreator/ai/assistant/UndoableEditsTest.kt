/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.ToolCallContent
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallLocation
import com.agentclientprotocol.model.ToolKind
import org.junit.Assume.assumeNoException
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UndoableEditsTest {

    @get:Rule
    val folder = TemporaryFolder()
    private lateinit var project: File
    private lateinit var edits: UndoableEdits

    @Before
    fun setUp() {
        project = folder.newFolder("breakout")
        edits = UndoableEdits(project)
    }

    private fun covers(vararg paths: String, kind: ToolKind? = ToolKind.EDIT, diffs: List<String> = emptyList()) = edits.covers(
        SessionUpdate.ToolCallUpdate(
            toolCallId = ToolCallId("1"),
            kind = kind,
            locations = paths.map { ToolCallLocation(it) },
            content = diffs.map { ToolCallContent.Diff(path = it, newText = "", oldText = null) },
        ),
    )

    private fun inProject(path: String) = File(project, path).path

    @Test
    fun theProjectsOwnFilesAreCovered() {
        listOf(".kubriko/actors/Ball.json", "src/commonMain/kotlin/Game.kt", "src/commonMain/kotlin/build/Tower.kt", "screenplay/README.md", "AGENTS.md").forEach {
            assertTrue(covers(inProject(it)), it)
            assertTrue(covers(inProject(it), kind = ToolKind.DELETE), it)
        }
        assertTrue(covers(".kubriko/actors/Ball.json"))
    }

    @Test
    fun whatRunsToolsOrIsNotKeptForUndoIsnt() {
        listOf(
            ".git/hooks/pre-commit", ".claude/settings.json", ".mcp.json", ".kubriko/local/state.json", "build/out.txt", "build.gradle.kts", "app/build.gradle",
            "gradlew", "gradlew.bat", "gradle/libs.versions.toml", "buildSrc/src/main/kotlin/Plugin.kt", "gradle.properties", "src/.hidden/Game.kt", ".GIT/config",
        ).forEach { assertFalse(covers(inProject(it)), it) }
    }

    @Test
    fun thePluginsOfAnIncludedBuildArent() {
        assertTrue(covers(inProject("build-logic/src/main/kotlin/Convention.kt")))
        File(project, "settings.gradle.kts").writeText("pluginManagement { includeBuild(\"build-logic\") }\n")
        assertFalse(covers(inProject("build-logic/src/main/kotlin/Convention.kt")))
        File(project, "plugins").mkdirs()
        File(project, "plugins/settings.gradle").writeText("")
        assertFalse(covers(inProject("plugins/src/main/kotlin/Convention.kt")))
    }

    @Test
    fun whatIsInAFolderNoCheckpointKeepsIsnt() {
        listOf("node_modules/package/src/index.js", "app/build/src/Generated.kt", "iosApp/Pods/Library/Library.m", "iosApp/DerivedData/Game/Info.plist", "Build/out.txt").forEach {
            assertFalse(covers(inProject(it)), it)
        }
        assertTrue(covers(inProject("app/src/commonMain/kotlin/Pods/Pea.kt")))
    }

    @Test
    fun nothingIsWhileTheProjectIsReadOnly() {
        edits = UndoableEdits(project, isReadOnly = { true })
        assertFalse(covers(inProject(".kubriko/actors/Ball.json")))
    }

    @Test
    fun filesOutsideTheProjectArent() {
        assertFalse(covers(File(folder.root, "notes.txt").path))
        assertFalse(covers(inProject("../notes.txt")))
        assertFalse(covers(File(folder.root, "breakout-2/Game.kt").path))
        assertFalse(covers(inProject("src/Game.kt"), File(folder.root, "notes.txt").path))
        assertFalse(covers(inProject("src/Game.kt"), diffs = listOf(File(folder.root, "notes.txt").path)))
    }

    @Test
    fun aLinkLeadingOutOfTheProjectIsnt() {
        val outside = folder.newFolder("outside")
        try {
            Files.createSymbolicLink(File(project, "src").toPath(), outside.toPath())
        } catch (exception: IOException) {
            assumeNoException(exception)
        }
        assertFalse(covers(inProject("src/Game.kt")))
    }

    @Test
    fun aFolderACommandAMoveOrACallNamingNoFileIsnt() {
        File(project, "src").mkdirs()
        assertFalse(covers(inProject("src"), kind = ToolKind.DELETE))
        listOf(ToolKind.EXECUTE, ToolKind.MOVE, ToolKind.OTHER, null).forEach { assertFalse(covers(inProject("AGENTS.md"), kind = it), it.toString()) }
        assertFalse(covers())
    }
}
