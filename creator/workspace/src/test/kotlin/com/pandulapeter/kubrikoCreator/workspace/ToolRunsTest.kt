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

import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.session.GameLaunch
import com.pandulapeter.kubrikoCreator.session.GameProcess
import com.pandulapeter.kubrikoCreator.testing.blockingTest
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ToolRunsTest {
    private val root = testDirectory()
    private val console = ConsoleLog()
    private val editor = desktopEntryPoints(":app", ":tools:editor", ":tools:converter", root = root)[1]
    private val converter = desktopEntryPoints(":app", ":tools:editor", ":tools:converter", root = root)[2]
    private val launches = mutableListOf<GameLaunch>()
    private val tasks = mutableListOf<String>()
    private var mainClassLine: String? = "launch.mainClass=com.example.EditorKt"
    private val builds = FakeProjectBuilds { task, properties ->
        tasks += "$task in mode ${properties["kubrikoCreatorMode"]}"
        val lines = listOfNotNull("kubrikoVersion=", "launch.java=/java", mainClassLine, "launch.workingDir=${root.path}", "launch.classpath=/editor.jar")
        File(properties.getValue("kubrikoCreatorClasspathFile")).writeText(lines.joinToString("\n"))
        true
    }

    private val statuses get() = console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().map { it.text to it.arguments }

    private fun CoroutineScope.toolRuns(
        isChanged: () -> Boolean = { false },
        runTool: suspend (GameLaunch, () -> Unit, (String) -> Unit) -> GameProcess.Exit,
    ) = ToolRuns(
        rootDirectory = root,
        builds = builds,
        runTool = { launch, onStarted, onLine ->
            launches += launch
            runTool(launch, onStarted, onLine)
        },
        permission = { onRefused ->
            object : RunPermission {
                override suspend fun isGiven() = !isChanged()

                override suspend fun ask(): Boolean {
                    onRefused()
                    return false
                }
            }
        },
        console = console,
        scope = this,
        ioDispatcher = Dispatchers.IO,
    )

    @Test
    fun aToolIsBuiltInItsOwnModuleAndShowsWhatItPrintsUnderItsName() = blockingTest {
        val tools = toolRuns { _, onStarted, onLine ->
            onStarted()
            onLine("Loaded 3 models.")
            onLine("[Export] Done.")
            GameProcess.Exit(0, emptyList())
        }
        tools.run(editor)
        assertEquals(listOf(editor), tools.running.value)
        tools.running.first { it.isEmpty() }
        assertEquals(listOf(":tools:editor:kubrikoCreatorClasspath in mode tool"), tasks)
        assertEquals("com.example.EditorKt", launches.single().mainClass)
        assertFalse(launches.single().isSession)
        assertEquals(
            listOf(ConsoleEntry.Log("Loaded 3 models.", source = "tools:editor", isImportant = false), ConsoleEntry.Log("Done.", source = "Export", isImportant = true)),
            console.lines.value.entries.filterIsInstance<ConsoleEntry.Log>(),
        )
        assertEquals(listOf(WorkspaceStatus.TOOL_STARTED to listOf("tools:editor"), WorkspaceStatus.TOOL_ENDED to listOf("tools:editor")), statuses)
    }

    @Test
    fun toolsRunAtOnceWithoutKeepingBuildsWaitingAndEachIsStoppedAlone() = blockingTest {
        val tools = toolRuns { _, onStarted, _ ->
            onStarted()
            awaitCancellation()
        }
        tools.run(editor)
        tools.run(editor)
        tools.run(converter)
        console.lines.first { lines -> lines.entries.count { (it as? ConsoleEntry.Status)?.text == WorkspaceStatus.TOOL_STARTED } == 2 }
        assertEquals(2, launches.size)
        builds.holding { }
        tools.stop(editor)
        assertEquals(listOf(converter), tools.running.first { it.size == 1 })
        tools.closeAndJoin()
        tools.run(editor)
        assertEquals(emptyList(), tools.running.first { it.isEmpty() })
        assertEquals(2, launches.size)
    }

    @Test
    fun aToolThatFailsSaysHowAndMayRunAgain() = blockingTest {
        var run = 0
        val tools = toolRuns { _, onStarted, _ ->
            if (run++ == 0) throw IOException("No such file")
            onStarted()
            GameProcess.Exit(3, emptyList())
        }
        repeat(2) {
            tools.run(editor)
            tools.running.first { it.isEmpty() }
        }
        mainClassLine = null
        tools.run(editor)
        tools.running.first { it.isEmpty() }
        assertEquals(
            listOf(
                WorkspaceStatus.TOOL_NOT_STARTED to listOf("tools:editor", "No such file"),
                WorkspaceStatus.TOOL_STARTED to listOf("tools:editor"),
                WorkspaceStatus.TOOL_FAILED to listOf("tools:editor", "3"),
                WorkspaceStatus.TOOL_WITHOUT_MAIN_CLASS to listOf("tools:editor"),
            ),
            statuses,
        )
    }

    @Test
    fun aToolWhoseCodeChangedWhileItWasBuiltSaysSoRatherThanRunning() = blockingTest {
        val tools = toolRuns(isChanged = { tasks.isNotEmpty() }) { _, _, _ -> GameProcess.Exit(0, emptyList()) }
        tools.run(editor)
        tools.running.first { it.isEmpty() }
        assertEquals(1, tasks.size)
        assertEquals(emptyList(), launches)
        assertEquals(listOf(WorkspaceStatus.TOOL_CODE_CHANGED to listOf("tools:editor")), statuses)
    }

    @Test
    fun whoeverAwaitsAToolLearnsWhetherItRunsAndWhenItIsGone() = blockingTest {
        var isRefused = false
        val tools = toolRuns { _, onStarted, _ ->
            onStarted()
            awaitCancellation()
        }
        val permission = object : RunPermission {
            override suspend fun isGiven() = !isRefused

            override suspend fun ask() = false
        }
        assertFalse(tools.stopAndAwait(editor))
        assertTrue(tools.runAndAwait(editor, permission))
        assertTrue(tools.runAndAwait(editor, permission), "It runs already.")
        assertEquals(1, launches.size)
        assertTrue(tools.stopAndAwait(editor))
        assertEquals(emptyList(), tools.running.first { it.isEmpty() })
        isRefused = true
        assertFalse(tools.runAndAwait(editor, permission))
        assertEquals(1, launches.size)
        isRefused = false
        mainClassLine = null
        assertFalse(tools.runAndAwait(converter, permission))
        tools.closeAndJoin()
        assertFalse(tools.runAndAwait(editor, permission))
    }

    @Test
    fun aToolAskedForWhileItIsBeingStoppedRunsAgain() = blockingTest {
        val mayEnd = CompletableDeferred<Unit>()
        val tools = toolRuns { _, onStarted, _ ->
            onStarted()
            try {
                awaitCancellation()
            } finally {
                withContext(NonCancellable) { mayEnd.await() }
            }
        }
        assertTrue(tools.runAndAwait(editor, RunPermission.Given))
        tools.stop(editor)
        val again = async(start = CoroutineStart.UNDISPATCHED) { tools.runAndAwait(editor, RunPermission.Given) }
        assertFalse(again.isCompleted)
        mayEnd.complete(Unit)
        assertTrue(again.await())
        assertEquals(2, launches.size)
        assertEquals(listOf(editor), tools.running.value)
        tools.closeAndJoin()
    }
}
