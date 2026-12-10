/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.session

import com.pandulapeter.kubriko.creatorSession.protocol.SessionProtocol
import com.pandulapeter.kubrikoCreator.foundation.settingsDirectory
import com.pandulapeter.kubrikoCreator.gradle.CompilationMode
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SessionInitScriptTest {
    private val script = SessionInitScript.file.readText()

    @Test
    fun theScriptRegistersTheTaskKubrikoCreatorRuns() {
        assertTrue("register<JavaExec>(\"${SessionInitScript.SESSION_TASK_NAME}\")" in script)
    }

    @Test
    fun theScriptRegistersTheClasspathTaskKubrikoCreatorRuns() {
        assertTrue("register(\"${SessionInitScript.CLASSPATH_TASK_NAME}\")" in script)
    }

    @Test
    fun theScriptStartsTheSessionLauncherThatShipsWithCreatorSession() {
        val launcherClassName = Regex("mainClass.set\\(\"([^\"]+)\"\\)").find(script)!!.groupValues[1]
        Class.forName(launcherClassName).getMethod("main", Array<String>::class.java)
    }

    @Test
    fun theArgumentsPassTheScriptAndEveryPropertyAsAProjectProperty() {
        assertEquals(
            listOf(
                "--init-script",
                SessionInitScript.file.absolutePath,
                "--rerun-tasks",
                "-Pa=1",
                "-Pb=two words",
                "-P${SessionInitScript.INCREMENTAL_COMMON_CODE_PROPERTY}=false",
            ),
            SessionInitScript.gradleArguments(mapOf("a" to "1", "b" to "two words"), CompilationMode(isCommonCodeIncremental = false, isClean = true)),
        )
    }

    @Test
    fun theScriptAndTheClasspathFileKeepTheirPathsSoGradleReusesTheConfigurationCache() {
        assertTrue(SessionInitScript.file.name.matches(Regex("session-[0-9a-f]{16}\\.init\\.gradle\\.kts")))
        val project = File("/projects/game")
        assertEquals(SessionInitScript.classpathFileOf(project), SessionInitScript.classpathFileOf(File("/projects/other/../game")))
        assertNotEquals(SessionInitScript.classpathFileOf(project), SessionInitScript.classpathFileOf(File("/projects/other")))
        assertEquals(SessionInitScript.buildClasspathFileOf(project), SessionInitScript.buildClasspathFileOf(File("/projects/other/../game")))
        assertNotEquals(SessionInitScript.classpathFileOf(project), SessionInitScript.buildClasspathFileOf(project))
        assertEquals(SessionInitScript.reloadClasspathFileOf(project), SessionInitScript.reloadClasspathFileOf(File("/projects/other/../game")))
        assertEquals(
            4,
            setOf(
                SessionInitScript.classpathFileOf(project),
                SessionInitScript.buildClasspathFileOf(project),
                SessionInitScript.playClasspathFileOf(project),
                SessionInitScript.reloadClasspathFileOf(project),
            ).size,
            "each kind of build has a file of its own",
        )
    }

    @Test
    fun everyProjectsGamesFolderIsListedAndThePlayClasspathFilesAreNot() {
        val directory = createTempDirectory().toFile()
        try {
            val games = listOf("/projects/game", "/projects/other").map { File(directory, SessionInitScript.playDirectoryOf(File(it)).name).apply { mkdirs() } }
            File(directory, SessionInitScript.playClasspathFileOf(File("/projects/game")).name).writeText("")
            File(directory, "copies").mkdirs()
            assertEquals(games.toSet(), SessionInitScript.playDirectoriesIn(directory).toSet())
            assertEquals(emptyList(), SessionInitScript.playDirectoriesIn(File(directory, "missing")))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun theScriptAndTheClasspathFilesAreKeptInCreatorsSettingsFolderRatherThanTheSharedTemporaryOne() {
        val directory = File(settingsDirectory(), "session")
        assertEquals(directory, SessionInitScript.file.parentFile)
        assertEquals(directory, SessionInitScript.classpathFileOf(File("/projects/game")).parentFile)
        assertEquals(directory, SessionInitScript.playDirectoryOf(File("/projects/game")).parentFile)
    }

    @Test
    fun theScriptPassesThePortInThePropertyTheSessionReads() {
        assertTrue("systemProperty(\"${SessionProtocol.PORT_PROPERTY}\"" in script)
    }

    @Test
    fun theScriptInjectsCreatorSessionAtTheProjectsOwnKubrikoVersion() {
        assertTrue("io.github.pandulapeter.kubriko:tool-creator-session:\${kubrikoVersion(runtime)}" in script)
        assertTrue("it.group == \"io.github.pandulapeter.kubriko\" && it.module == \"engine\"" in script)
    }
}
