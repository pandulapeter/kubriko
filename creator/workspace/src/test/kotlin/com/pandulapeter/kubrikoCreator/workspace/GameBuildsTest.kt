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

import com.pandulapeter.kubriko.creatorSession.protocol.SessionMessage
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubriko.creatorSession.protocol.SessionProtocol
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.session.GameLaunchPreparation
import com.pandulapeter.kubrikoCreator.session.JavaArgumentFile
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.File
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class GameBuildsTest {
    private val rootDirectory = testDirectory()
    private val playClasspathFile = SessionInitScript.playClasspathFileOf(rootDirectory)
    private val reloadClasspathFile = SessionInitScript.reloadClasspathFileOf(rootDirectory)
    private val channel = FakeSessionChannel()
    private lateinit var sessions: SessionController
    private lateinit var builds: FakeProjectBuilds
    private val console = ConsoleLog()
    private val tasks = mutableListOf<Pair<String, Map<String, String>>>()

    /**
     * What the classpath build writes into the file it is given, or null for a build that fails.
     */
    private var classpath: String? = "kubrikoVersion=1.0.0\n"

    private fun TestScope.createGameBuilds(): GameBuilds {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(backgroundScope.coroutineContext + dispatcher)
        val runTask: suspend (String, Map<String, String>) -> Boolean = { taskName, properties ->
            tasks += taskName to properties
            classpath?.also { content -> properties["kubrikoCreatorClasspathFile"]?.let { File(it).writeText(content) } } != null
        }
        builds = FakeProjectBuilds(runTask)
        sessions = SessionController(channel, console, scope, builds, runGame = { _, _ -> awaitCancellation() })
        return GameBuilds(
            rootDirectory = rootDirectory,
            sessions = sessions,
            builds = builds,
            console = console,
            heldChange = HeldGameChange(console),
            scope = scope,
            ioDispatcher = dispatcher,
            currentTimeMillis = { 0L },
        )
    }

    private suspend fun GameBuilds.preparedLaunch() = builds.holding { prepareLaunch(it) }

    @AfterTest
    fun deleteClasspathFiles() {
        playClasspathFile.delete()
        reloadClasspathFile.delete()
    }

    @Test
    fun aFailedClasspathBuildMeansFailed() = runTest {
        classpath = null
        assertEquals(GameLaunchPreparation.Failed, createGameBuilds().preparedLaunch())
    }

    @Test
    fun aBuildThatDoesntSayHowToStartTheGameFailsAndSaysSo() = runTest {
        classpath = "kubrikoVersion=1.0.0\n${File(rootDirectory, "build/classes").path}\n"
        assertEquals(GameLaunchPreparation.Failed, createGameBuilds().preparedLaunch())
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(WorkspaceStatus.GAME_WITHOUT_MAIN_CLASS, isError = true)), console.lines.value.entries)
    }

    @Test
    fun theRunTaskGetsTheClasspathAndHotReloadProperties() = runTest {
        createGameBuilds().preparedLaunch()
        assertEquals(
            listOf(
                SessionInitScript.CLASSPATH_TASK_NAME to mapOf(
                    "kubrikoCreatorMode" to "classpath",
                    "kubrikoCreatorClasspathFile" to playClasspathFile.absolutePath,
                    "kubrikoCreatorHotReload" to "true",
                ),
            ),
            tasks,
        )
    }

    @Test
    fun onlyClassFoldersInsideTheProjectAreRead() = runTest {
        val ownClasses = File(rootDirectory, "build/classes").apply { mkdirs() }
        val otherClasses = File(testDirectory(), "classes").apply { mkdirs() }
        File(otherClasses, "Library.class").writeText("Not a class file.")
        classpath = hotReloadClasspathOf(ownClasses, otherClasses)
        val gameBuilds = createGameBuilds()
        val preparation = assertIs<GameLaunchPreparation.Ready>(gameBuilds.preparedLaunch(), "the folder outside the project isn't read")
        assertEquals("hotReloadDesktopMain", preparation.launch.reloadTaskName)
        File(ownClasses, "Ball.class").writeText("Not a class file.")
        assertFailsWith<IOException>("the project's own folder is read") { gameBuilds.preparedLaunch() }
    }

    @Test
    fun aChangeWhileTheGamePlaysBuildsIntoAClasspathFileTheSceneEditorDoesntDelete() = runTest {
        classpath = hotReloadClasspathOf(File(rootDirectory, "build/classes").apply { mkdirs() })
        val gameBuilds = createGameBuilds()
        sessions.play(firstScene = null, prepareLaunch = gameBuilds::prepareLaunch)
        channel.receive(SessionMessage.Hello(protocolVersion = SessionProtocol.VERSION, mode = SessionMode.PLAY))
        tasks.clear()
        gameBuilds.onCodeChanged()
        assertEquals(
            listOf(
                SessionInitScript.CLASSPATH_TASK_NAME to mapOf(
                    "kubrikoCreatorMode" to "classpath",
                    "kubrikoCreatorClasspathFile" to reloadClasspathFile.absolutePath,
                    "kubrikoCreatorHotReload" to "changes",
                ),
                "hotReloadDesktopMain" to mapOf("kubrikoCreatorMode" to "reload"),
            ),
            tasks,
        )
    }

    /**
     * The classpath of a project that plays with Compose Hot Reload, whose class folders are [classFolders], the first
     * its own.
     */
    private fun hotReloadClasspathOf(vararg classFolders: File): String {
        val argumentFile = File(rootDirectory, "build/run/game.argfile").apply { parentFile.mkdirs() }
        argumentFile.writeText(JavaArgumentFile.format(listOf("-cp", File(rootDirectory, "build/run/classes").path, "game.MainKt")))
        return "kubrikoVersion=1.0.0\n${classFolders.joinToString("\n") { it.path }}\nlaunch.java=/jdk/bin/java\nlaunch.mainClass=game.MainKt\n" +
            "launch.workingDir=${rootDirectory.path}\nlaunch.classpath=${classFolders.first().path}\nlaunch.hotJava=/jbr/bin/java\n" +
            "launch.hotArgumentFile=${argumentFile.path}\nlaunch.hotReloadTask=hotReloadDesktopMain\nlaunch.hotLibrary=/libs/session.jar\n"
    }
}
