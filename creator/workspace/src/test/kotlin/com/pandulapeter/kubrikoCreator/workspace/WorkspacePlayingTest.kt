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

import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.gradle.IncrementalCompilationPolicy
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.FakeSessionChannel
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.File
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspacePlayingTest {
    private val root = testDirectory()
    private val build = FakeProjectBuild()
    private val channel = FakeSessionChannel()
    private val console = ConsoleLog()
    private val opened = mutableListOf<URI>()
    private val statuses get() = console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>()

    private var available = templateEntryPoints(root)

    private fun TestScope.playing(projectUpgrade: TemplateUpgrade = TemplateUpgrade.UpToDate, model: ProjectModel? = ProjectModel.EMPTY): WorkspacePlaying {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(backgroundScope.coroutineContext + dispatcher)
        val processes = ProjectProcesses(
            build = build,
            sessionChannel = channel,
            runGame = { _, _ -> awaitCancellation() },
            runTool = { _, _, _ -> awaitCancellation() },
            findEntryPoints = { available },
            openBrowser = { address -> opened.add(address) },
            tools = FakeToolProcesses(),
        )
        val entryPoints = EntryPointChoice(root, scope, dispatcher, processes.findEntryPoints) {}
        return WorkspacePlaying(
            rootDirectory = root,
            processes = processes,
            tasks = CreatorTaskRunner(
                rootDirectory = root,
                build = build,
                entryPoints = entryPoints,
                incrementalCompilation = IncrementalCompilationPolicy(hasExpectDeclarations = { false }),
                console = console,
                awaitWrites = { null },
                currentTimeMillis = { 0L },
            ),
            console = console,
            scope = scope,
            ioDispatcher = dispatcher,
            currentTimeMillis = { 0L },
            runGate = RunGate(scope) {},
            gameTargets = { null },
            entryPoints = entryPoints.entryPoints,
            projectUpgrade = { projectUpgrade },
            model = { model },
        )
    }

    @Test
    fun theDesktopIsPlayedThroughTheSessionAndOtherPlacesWithoutIt() = runTest {
        val playing = playing()
        playing.play()
        assertEquals(SessionState.Starting(SessionMode.PLAY, PlayTarget.DESKTOP, isFirstBuild = true), playing.sessionState.value)
        assertEquals(":${SessionInitScript.CLASSPATH_TASK_NAME}", build.currentRun.taskPath)
        assertEquals(1, channel.expectedSessions)
        playing.play(target = PlayTarget.WEB)
        assertEquals(SessionState.Starting(SessionMode.PLAY, PlayTarget.WEB, isFirstBuild = true, number = 2), playing.sessionState.value)
        assertEquals(":wasmJsBrowserDevelopmentExecutableDistribution", build.currentRun.taskPath)
        assertEquals(1, channel.expectedSessions, "the browser reports to no session")
        playing.stop()
        assertEquals(SessionState.Idle, playing.sessionState.value)
    }

    @Test
    fun theGameIsBuiltFromTheEntryPointItIsStartedFromRatherThanTheChosenOne() = runTest {
        val demos = listOf(EntryPoint.Kind.DESKTOP, EntryPoint.Kind.WEB, EntryPoint.Kind.ANDROID).associateWith { kind -> entryPoint(kind, ":demo", root) }
        available = available + demos.values
        val playing = playing()
        playing.start(GameStart(), PlayTarget.DESKTOP, RunPermission.Given, demos[EntryPoint.Kind.DESKTOP])
        assertEquals(":demo:${SessionInitScript.CLASSPATH_TASK_NAME}", build.currentRun.taskPath)
        File(root, "demo/build/dist/wasmJs/developmentExecutable").mkdirs()
        playing.start(GameStart(), PlayTarget.WEB, RunPermission.Given, demos[EntryPoint.Kind.WEB])
        assertEquals(":demo:wasmJsBrowserDevelopmentExecutableDistribution", build.currentRun.taskPath)
        assertEquals(SessionState.Starting(SessionMode.PLAY, PlayTarget.WEB, number = 2), playing.sessionState.value, "the demo was built before")
        playing.play(target = PlayTarget.WEB)
        assertEquals(":wasmJsBrowserDevelopmentExecutableDistribution", build.currentRun.taskPath)
        playing.stop()
    }

    @Test
    fun aFirstSceneAndBeatOlderTemplateFilesMayNotHonorIsSaidAndPlayedAllTheSame() = runTest {
        val playing = playing(projectUpgrade = TemplateUpgrade.Needed(changes = emptyList(), byHand = emptyList()))
        playing.play()
        assertEquals(listOf(ConsoleEntry.Status(WorkspaceStatus.BUILDING)), statuses)
        playing.stop()
        playing.play(start = GameStart(scene = "levels/1-1", beat = "FeedTheDucks"))
        assertEquals(1, statuses.count { it == ConsoleEntry.Status(WorkspaceStatus.PLAY_FROM_BEAT_NEEDS_UPGRADE, arguments = listOf("FeedTheDucks")) })
        assertEquals(1, statuses.count { it == ConsoleEntry.Status(WorkspaceStatus.PLAY_FROM_SCENE_NEEDS_UPGRADE, arguments = listOf("levels/1-1")) })
        assertEquals(2, channel.expectedSessions)
        assertEquals(SessionState.Starting(SessionMode.PLAY, isFirstBuild = true, number = 2), playing.sessionState.value)
    }

    @Test
    fun aFirstSceneIsPlayedWithoutAWordOnceTheTemplateFilesAreUpToDate() = runTest {
        File(root, "Main.kt").writeText("fun main() {\n    KubrikoWiring.firstSceneOverride = System.getProperty(\"kubriko.creator.scene\")\n}\n")
        playing().play(start = GameStart(scene = "levels/1-1"))
        assertEquals(listOf(ConsoleEntry.Status(WorkspaceStatus.BUILDING)), statuses)
    }

    @Test
    fun aGameWhoseCodeNeverReadsWhereItStartsIsSaidToMaybeStartElsewhere() = runTest {
        File(root, "Main.kt").writeText("fun main() = Game()\n")
        val playing = playing()
        playing.play(start = GameStart(scene = "levels/1-1"))
        assertEquals(1, statuses.count { it == ConsoleEntry.Status(WorkspaceStatus.PLAY_FROM_SCENE_NOT_READ, arguments = listOf("levels/1-1", root.name)) })
        playing.stop()
        playing(model = null).play(start = GameStart(scene = "levels/1-1"))
        assertEquals(1, statuses.count { it == ConsoleEntry.Status(WorkspaceStatus.PLAY_FROM_SCENE_NOT_OPTED_IN, arguments = listOf("levels/1-1")) })
    }

    @Test
    fun logBlocksNothingTurnsOnAreSaidOnceAndOnlyWhenThereAreAny() = runTest {
        fun silent() = statuses.count { it == ConsoleEntry.Status(WorkspaceStatus.LOG_BLOCKS_NOT_READ, arguments = listOf(root.name)) }
        playing().run {
            play()
            stop()
        }
        assertEquals(0, silent())
        val model = ProjectModel.EMPTY.withType(ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Log("Hello"))))))
        val main = File(root, "Main.kt").apply { writeText("fun main() {\n    KubrikoWiring.isLoggingEnabled = true\n}\n") }
        playing(model = model).run {
            play()
            stop()
        }
        assertEquals(0, silent())
        main.writeText("fun main() = Game()\n")
        playing(model = model).run {
            repeat(2) {
                play()
                stop()
            }
        }
        assertEquals(1, silent())
    }

    @Test
    fun aBeatTheFileTheGameStartsFromDoesNotReadIsSaid() = runTest {
        File(root, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        val main = "src/desktopMain/kotlin/com/example/game/Main.kt"
        val mainFile = File(root, main).apply { parentFile.mkdirs() }
        val unread = ConsoleEntry.Status(WorkspaceStatus.PLAY_FROM_BEAT_NOT_READ, arguments = listOf("FeedTheDucks", main))
        val playing = playing()
        mainFile.writeText("fun main() {\n    KubrikoWiring.firstBeatOverride = startingBeat\n}\n")
        playing.play(start = GameStart(beat = "FeedTheDucks"))
        assertEquals(0, statuses.count { it == unread })
        playing.stop()
        mainFile.writeText("fun main() {\n    KubrikoWiring.firstSceneOverride = startingScene\n}\n")
        playing.play()
        assertEquals(0, statuses.count { it == unread })
        playing.stop()
        playing.play(start = GameStart(beat = "FeedTheDucks"))
        assertEquals(1, statuses.count { it == unread })
        assertEquals(3, channel.expectedSessions, "It is played all the same.")
    }

    @Test
    fun theEmulatorGuideOpensInTheBrowser() = runTest {
        playing().openAndroidEmulatorGuide()
        assertEquals(listOf(AndroidEmulatorGuide.ADDRESS), opened)
    }
}
