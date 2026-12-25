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

import com.pandulapeter.kubrikoCreator.testing.GameProcessTestGame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Collections
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameProcessTest {
    private val root = createTempDirectory().toFile()
    private val project = File(root, "game").apply { mkdirs() }
    private val snapshots = File(root, "snapshots")
    private val process = GameProcess(project, snapshots)
    private val launch = GameLaunch(
        java = File(System.getProperty("java.home"), "bin/java"),
        mainClass = GameProcessTestGame::class.java.name,
        workingDirectory = project,
        jvmArguments = emptyList(),
        classpath = System.getProperty("java.class.path").split(File.pathSeparator).map(::File),
    )

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun aGameThatEndsOnItsOwnIsSuccessfulAndItsCopyIsDeleted() = runBlocking {
        val exit = process.run(launch, emptyMap())
        assertEquals(0, exit.exitCode)
        assertTrue("Played." in exit.output)
        assertEquals(emptyList(), snapshots.listFiles().orEmpty().toList())
    }

    @Test
    fun aToolRunsOnItsOwnAndHandsOverEachLineOnceItStarted() = runBlocking {
        val events = Collections.synchronizedList(mutableListOf<String>())
        val exit = process.run(launch.copy(isSession = false), emptyMap(), onStarted = { events += "started" }) { events += it }
        assertEquals(0, exit.exitCode)
        assertEquals("started", events.first())
        assertEquals(exit.output, events.drop(1))
    }

    @Test
    fun aGameThatFailsReportsItsExitCodeAndItsLastLines() = runBlocking {
        val exit = process.run(launch, mapOf(GameProcessTestGame.MODE_PROPERTY to "fail"))
        assertEquals(3, exit.exitCode)
        assertEquals((11..40).map { "Line $it" }, exit.output)
    }

    @Test
    fun theGamePrintsInTheEncodingItsOutputIsReadIn() = runBlocking {
        val exit = process.run(launch.copy(jvmArguments = listOf("-Dstdout.encoding=ISO-8859-1", "-Dsun.stdout.encoding=ISO-8859-1")), mapOf(GameProcessTestGame.MODE_PROPERTY to "accents"))
        assertTrue("J\u00e1t\u00e9k v\u00e9ge, gy\u0151zt\u00e9l." in exit.output, exit.output.toString())
    }

    @Test
    fun copiesLeftByAKubrikoCreatorThatIsGoneAreDeletedAndThoseOfARunningOneAreKept() = runBlocking {
        val ended = ProcessBuilder(launch.java.path, "-version").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        ended.waitFor()
        val left = File(snapshots, "game-${ended.pid()}-1").apply { File(this, "0/game/Ball.class").apply { parentFile.mkdirs() }.writeText("ball") }
        val unnamed = File(snapshots, "game123").apply { mkdirs() }
        val used = File(snapshots, "game-${ProcessHandle.current().pid()}-1").apply { mkdirs() }
        assertEquals(0, process.run(launch, emptyMap()).exitCode)
        assertFalse(left.exists())
        assertFalse(unnamed.exists())
        assertEquals(listOf(used), snapshots.listFiles().orEmpty().toList())
    }

    @Test
    fun copiesLeftBehindAreDeletedInEveryProjectsFolderWithoutAGameStarting() {
        val ended = ProcessBuilder(launch.java.path, "-version").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        ended.waitFor()
        val otherSnapshots = File(root, "other snapshots")
        val left = listOf(snapshots, otherSnapshots).map { File(it, "game-${ended.pid()}-1").apply { File(this, "0/game/Ball.class").apply { parentFile.mkdirs() }.writeText("ball") } }
        val used = File(snapshots, "game-${ProcessHandle.current().pid()}-1").apply { mkdirs() }
        GameProcess.deleteCopiesLeftBehind(listOf(snapshots, otherSnapshots, File(root, "missing")))
        assertEquals(listOf(false, false), left.map { it.exists() })
        assertTrue(used.exists())
    }

    @Test
    fun theCopyOfAGameThatOutlivedItsKubrikoCreatorIsKeptUntilTheGameEnds() = runBlocking {
        val pidFile = File(root, "pid")
        val game = async(Dispatchers.Default) {
            process.run(launch, mapOf(GameProcessTestGame.MODE_PROPERTY to "sleep", GameProcessTestGame.PID_FILE_PROPERTY to pidFile.path))
        }
        withTimeout(GAME_START_TIMEOUT_IN_MILLISECONDS) { while (pidFile.length() == 0L) delay(20) }
        val ended = ProcessBuilder(launch.java.path, "-version").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        ended.waitFor()
        val orphaned = File(snapshots, "game-${ended.pid()}-1").apply { mkdirs() }
        snapshots.listFiles().orEmpty().single { it != orphaned }.listFiles { file -> file.isFile }.orEmpty().forEach { it.copyTo(File(orphaned, it.name)) }
        GameProcess.deleteCopiesLeftBehind(listOf(snapshots))
        assertTrue(orphaned.exists())
        withTimeout(GAME_STOP_TIMEOUT_IN_MILLISECONDS) { game.cancelAndJoin() }
        GameProcess.deleteCopiesLeftBehind(listOf(snapshots))
        assertFalse(orphaned.exists())
    }

    @Test
    fun cancellingStopsTheGame() = runBlocking {
        val pidFile = File(root, "pid")
        val game = async(Dispatchers.Default) {
            process.run(launch, mapOf(GameProcessTestGame.MODE_PROPERTY to "sleep", GameProcessTestGame.PID_FILE_PROPERTY to pidFile.path))
        }
        withTimeout(GAME_START_TIMEOUT_IN_MILLISECONDS) { while (pidFile.length() == 0L) delay(20) }
        val pid = pidFile.readText().toLong()
        withTimeout(GAME_STOP_TIMEOUT_IN_MILLISECONDS) { game.cancelAndJoin() }
        assertTrue(game.isCancelled)
        assertFalse(ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false))
        assertEquals(emptyList(), snapshots.listFiles().orEmpty().toList())
    }

    @Test
    fun stoppingTheGameAlsoStopsTheProcessesItStarted() = runBlocking {
        val pidFile = File(root, "pids")
        val game = async(Dispatchers.Default) {
            process.run(launch, mapOf(GameProcessTestGame.MODE_PROPERTY to "spawn", GameProcessTestGame.PID_FILE_PROPERTY to pidFile.path))
        }
        withTimeout(GAME_START_TIMEOUT_IN_MILLISECONDS) { while (pidFile.length() == 0L) delay(20) }
        val pids = pidFile.readText().split(' ').map(String::toLong)
        withTimeout(GAME_STOP_TIMEOUT_IN_MILLISECONDS) { game.cancelAndJoin() }
        pids.forEach { pid -> assertFalse(ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false), "process $pid is still alive") }
    }

    @Test
    fun aGameHasEndedThoughAProcessItLeftRunningHoldsItsOutput() = runBlocking {
        val pidFile = File(root, "pid")
        try {
            val exit = withTimeout(GAME_START_TIMEOUT_IN_MILLISECONDS / 2) {
                process.run(launch, mapOf(GameProcessTestGame.MODE_PROPERTY to "leave", GameProcessTestGame.PID_FILE_PROPERTY to pidFile.path))
            }
            assertEquals(0, exit.exitCode)
            assertTrue("Played." in exit.output)
            assertTrue(ProcessHandle.of(pidFile.readText().toLong()).map(ProcessHandle::isAlive).orElse(false), "it is still held")
        } finally {
            pidFile.takeIf { it.isFile }?.let { ProcessHandle.of(it.readText().toLong()).ifPresent(ProcessHandle::destroyForcibly) }
        }
    }

    @Test
    fun aRunningGameIsTrackedUntilItEnds() = runBlocking {
        val pidFile = File(root, "pid")
        val game = async(Dispatchers.Default) {
            process.run(launch, mapOf(GameProcessTestGame.MODE_PROPERTY to "sleep", GameProcessTestGame.PID_FILE_PROPERTY to pidFile.path))
        }
        withTimeout(GAME_START_TIMEOUT_IN_MILLISECONDS) { while (pidFile.length() == 0L) delay(20) }
        val pid = pidFile.readText().toLong()
        assertTrue(pid in LiveGameProcesses)
        withTimeout(GAME_STOP_TIMEOUT_IN_MILLISECONDS) { game.cancelAndJoin() }
        assertFalse(pid in LiveGameProcesses)
    }

    @Test
    fun theProjectsClassFilesAreCopiedAndEverythingElseIsUsedWhereItIs() {
        val classes = File(project, "build/classes").apply { mkdirs() }
        File(classes, "game/Ball.class").apply { parentFile.mkdirs() }.writeText("ball")
        File(classes, "files/scenes/main.json").apply { parentFile.mkdirs() }.writeText("[]")
        val ownJar = File(project, "build/libs/game.jar").apply { parentFile.mkdirs() }.apply { writeText("jar") }
        val library = File(root, "library.jar").apply { writeText("library") }
        val snapshot = File(root, "snapshot")
        val classpath = process.snapshotOf(listOf(classes, ownJar, library, File(project, "missing")), snapshot)
        assertEquals(listOf(File(snapshot, "0"), classes, File(snapshot, "1/game.jar"), library, File(project, "missing")), classpath)
        assertEquals("ball", File(snapshot, "0/game/Ball.class").readText())
        assertTrue(!File(snapshot, "0/files").exists())
        assertEquals("jar", File(snapshot, "1/game.jar").readText())
    }

    private companion object {
        /**
         * How long a game's JVM may take to start and write its process ID: only waited for, so it is generous, since a
         * machine busy with other builds starts one slowly.
         */
        const val GAME_START_TIMEOUT_IN_MILLISECONDS = 60_000L

        /**
         * How long cancelling may take to stop the game: a guard against hanging, well past the most stopping takes
         * ([GameProcess.STOP_TIMEOUT_IN_MILLISECONDS]); whether the game is gone is checked after it.
         */
        const val GAME_STOP_TIMEOUT_IN_MILLISECONDS = GameProcess.STOP_TIMEOUT_IN_MILLISECONDS * 5
    }
}
