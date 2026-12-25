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

import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.commands.UnapprovedChanges
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.session.WebGameServer
import com.pandulapeter.kubrikoCreator.testing.blockingTest
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WebPlayerTest {
    private val moduleDirectory = testDirectory()
    private val distribution = File(moduleDirectory, WebPlayer.DISTRIBUTION_PATH)
    private val console = ConsoleLog()
    private val builds = Channel<Unit>(Channel.UNLIMITED)
    private var isBuildSuccessful = true
    private val opened = mutableListOf<URI>()
    private var canOpenBrowser = true
    private val http = HttpClient.newHttpClient()

    private val statuses get() = console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().map { it.text }

    private fun player() = WebPlayer(
        builds = FakeProjectBuilds(templateEntryPoints(moduleDirectory)) { taskName, _ ->
            assertEquals(":wasmJsBrowserDevelopmentExecutableDistribution", taskName)
            builds.send(Unit)
            isBuildSuccessful
        },
        openBrowser = { address ->
            opened += address
            canOpenBrowser
        },
        console = console,
        ioDispatcher = Dispatchers.IO,
        settlingTimeInMilliseconds = 0,
    )

    private fun page(address: URI) = http.send(HttpRequest.newBuilder(address).build(), HttpResponse.BodyHandlers.ofString())

    @Test
    fun theGameIsBuiltServedAndOpenedInTheBrowserUntilItIsStopped() = blockingTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        val left = File(moduleDirectory, "${WebPlayer.COPIES_PATH}/b/left.js").apply { parentFile.mkdirs() }.apply { writeText("left by an earlier play") }
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player().play(start = GameStart(scene = "levels/1-1")) { isUp.complete(Unit) } }
        withTimeout(10_000) { isUp.await() }
        assertFalse(left.exists())
        val address = opened.single()
        assertContains(address.toString(), "kubriko.creator.scene=levels%2F1-1")
        assertEquals(200, page(address).statusCode())
        assertEquals(listOf(WorkspaceStatus.WEB_GAME_SERVED), statuses)
        playing.cancelAndJoin()
        assertFailsWith<IOException> { page(address) }
    }

    @Test
    fun aChangeWhilePlayingBuildsAgainAndReloadsThePage() = blockingTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        val player = player()
        player.onCodeChanged()
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player.play(start = GameStart()) { isUp.complete(Unit) } }
        withTimeout(10_000) { isUp.await() }
        builds.receive()
        assertTrue(builds.tryReceive().isFailure, "A change before playing built the game again.")
        player.onCodeChanged()
        withTimeout(10_000) { builds.receive() }
        withTimeout(10_000) { while (WorkspaceStatus.WEB_GAME_RELOADED !in statuses) delay(10) }
        playing.cancelAndJoin()
    }

    @Test
    fun aGameGoesOnBeingBuiltFromWhereItStartedOnceAnotherIsChosen() = blockingTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        val tasks = Channel<String>(Channel.UNLIMITED)
        val fakeBuilds = FakeProjectBuilds(templateEntryPoints(moduleDirectory)) { taskPath, _ -> tasks.trySend(taskPath).isSuccess }
        val player = WebPlayer(fakeBuilds, openBrowser = { true }, console = console, ioDispatcher = Dispatchers.IO, settlingTimeInMilliseconds = 0)
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player.play(start = GameStart()) { isUp.complete(Unit) } }
        withTimeout(10_000) { isUp.await() }
        val started = tasks.receive()
        fakeBuilds.entryPoints = listOf(entryPoint(EntryPoint.Kind.WEB, ":demo:web", moduleDirectory))
        player.onCodeChanged()
        assertEquals(started, withTimeout(10_000) { tasks.receive() })
        playing.cancelAndJoin()
    }

    @Test
    fun aChangeDuringTheFirstBuildIsBuiltOnceTheGameIsUp() = blockingTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        val player = player()
        val playing = launch { player.play(start = GameStart()) {} }
        builds.receive()
        player.onCodeChanged()
        withTimeout(10_000) { builds.receive() }
        withTimeout(10_000) { while (WorkspaceStatus.WEB_GAME_RELOADED !in statuses) delay(10) }
        playing.cancelAndJoin()
    }

    @Test
    fun stoppingTheGameStopsTheBuildThatRuns() = blockingTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        val rebuildStarted = CompletableDeferred<Unit>()
        val rebuildCancelled = CompletableDeferred<Unit>()
        var buildCount = 0
        val player = WebPlayer(
            builds = FakeProjectBuilds(templateEntryPoints(moduleDirectory)) { _, _ ->
                if (++buildCount == 1) {
                    true
                } else {
                    rebuildStarted.complete(Unit)
                    try {
                        awaitCancellation()
                    } finally {
                        rebuildCancelled.complete(Unit)
                    }
                }
            },
            openBrowser = { true },
            console = console,
            ioDispatcher = Dispatchers.IO,
            settlingTimeInMilliseconds = 0,
        )
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player.play(start = GameStart()) { isUp.complete(Unit) } }
        withTimeout(10_000) { isUp.await() }
        player.onCodeChanged()
        withTimeout(10_000) { rebuildStarted.await() }
        playing.cancelAndJoin()
        withTimeout(10_000) { rebuildCancelled.await() }
    }

    @Test
    fun aChangeWaitingForApprovalIsNotBuilt() = runTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        var buildCount = 0
        val heldChange = HeldGameChange(console) { false }
        val player = WebPlayer(
            builds = FakeProjectBuilds(templateEntryPoints(moduleDirectory)) { _, _ -> true.also { buildCount++ } },
            openBrowser = { true },
            console = console,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            heldChange = heldChange,
        )
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player.play(start = GameStart()) { isUp.complete(Unit) } }
        isUp.await()
        repeat(2) {
            player.onCodeChanged()
            advanceTimeBy(WebPlayer.SETTLING_TIME_IN_MILLISECONDS + 1)
            runCurrent()
        }
        assertEquals(1, buildCount, "Only the user's Play built it.")
        assertEquals(1, statuses.count { it == WorkspaceStatus.WEB_GAME_WAITING_FOR_APPROVAL }, "The console says so once.")
        assertTrue(heldChange.isWaiting.value)
        playing.cancelAndJoin()
    }

    @Test
    fun whatAnAgentChangesWhileAChangeIsBuiltKeepsThePageAsItIs() = runTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        var buildCount = 0
        val heldChange = HeldGameChange(console, { UnapprovedChanges.FOUND }) { buildCount < 2 }
        val player = WebPlayer(
            builds = FakeProjectBuilds(templateEntryPoints(moduleDirectory)) { _, _ -> true.also { buildCount++ } },
            openBrowser = { true },
            console = console,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            heldChange = heldChange,
        )
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player.play(start = GameStart()) { isUp.complete(Unit) } }
        isUp.await()
        player.onCodeChanged()
        advanceTimeBy(WebPlayer.SETTLING_TIME_IN_MILLISECONDS + 1)
        runCurrent()
        assertEquals(2, buildCount)
        assertTrue(heldChange.isWaiting.value)
        assertEquals(0, statuses.count { it == WorkspaceStatus.WEB_GAME_RELOADED })
        playing.cancelAndJoin()
    }

    @Test
    fun aPageLoadedAgainByHandIsTheOneThatMayRun() = blockingTest {
        val index = File(distribution, "index.html").apply { parentFile.mkdirs() }.apply { writeText("allowed") }
        var changes = UnapprovedChanges.FOUND
        val heldChange = HeldGameChange(console, { changes }) { index.readText() == "allowed" }
        val player = WebPlayer(
            builds = FakeProjectBuilds(templateEntryPoints(moduleDirectory)) { _, _ ->
                if (opened.isNotEmpty()) index.writeText("built")
                true
            },
            openBrowser = { opened.add(it) },
            console = console,
            ioDispatcher = Dispatchers.IO,
            settlingTimeInMilliseconds = 0,
            heldChange = heldChange,
        )
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player.play(start = GameStart()) { isUp.complete(Unit) } }
        withTimeout(10_000) { isUp.await() }
        player.onCodeChanged()
        withTimeout(10_000) { heldChange.isWaiting.first { it } }
        assertContains(page(opened.single()).body(), "allowed")
        changes = UnapprovedChanges.NONE
        heldChange.applyApproved()
        withTimeout(10_000) { while (WorkspaceStatus.WEB_GAME_RELOADED !in statuses) delay(10) }
        assertContains(page(opened.single()).body(), "built")
        playing.cancelAndJoin()
        assertFalse(File(moduleDirectory, WebPlayer.COPIES_PATH).exists())
    }

    @Test
    fun itIsBuiltOnceAllowed() = runTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        var buildCount = 0
        var mayLoad = false
        val heldChange = HeldGameChange(console) { mayLoad }
        val player = WebPlayer(
            builds = FakeProjectBuilds(templateEntryPoints(moduleDirectory)) { _, _ -> true.also { buildCount++ } },
            openBrowser = { true },
            console = console,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            heldChange = heldChange,
        )
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player.play(start = GameStart()) { isUp.complete(Unit) } }
        isUp.await()
        heldChange.applyApproved()
        advanceTimeBy(WebPlayer.SETTLING_TIME_IN_MILLISECONDS + 1)
        runCurrent()
        assertEquals(1, buildCount, "Nothing waited, so nothing is built.")
        player.onCodeChanged()
        advanceTimeBy(WebPlayer.SETTLING_TIME_IN_MILLISECONDS + 1)
        runCurrent()
        heldChange.applyApproved()
        advanceTimeBy(WebPlayer.SETTLING_TIME_IN_MILLISECONDS + 1)
        runCurrent()
        assertEquals(2, buildCount, "The user's permission builds it though the gate is still closed.")
        assertFalse(heldChange.isWaiting.value)
        player.onCodeChanged()
        advanceTimeBy(WebPlayer.SETTLING_TIME_IN_MILLISECONDS + 1)
        runCurrent()
        assertEquals(2, buildCount, "The permission was for that change only.")
        mayLoad = true
        heldChange.applyApproved()
        advanceTimeBy(WebPlayer.SETTLING_TIME_IN_MILLISECONDS + 1)
        runCurrent()
        assertEquals(3, buildCount)
        playing.cancelAndJoin()
    }

    @Test
    fun aBurstOfChangesIsBuiltOnceAfterItsLastOne() = runTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        var buildCount = 0
        val player = WebPlayer(
            builds = FakeProjectBuilds(templateEntryPoints(moduleDirectory)) { _, _ ->
                buildCount++
                true
            },
            openBrowser = { true },
            console = console,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player.play(start = GameStart()) { isUp.complete(Unit) } }
        isUp.await()
        player.onCodeChanged()
        advanceTimeBy(WebPlayer.SETTLING_TIME_IN_MILLISECONDS - 1)
        runCurrent()
        assertEquals(1, buildCount, "Built again while more changes may follow.")
        player.onCodeChanged()
        advanceTimeBy(WebPlayer.SETTLING_TIME_IN_MILLISECONDS - 1)
        runCurrent()
        assertEquals(1, buildCount, "A change that followed didn't start the wait again.")
        advanceTimeBy(1)
        runCurrent()
        assertEquals(2, buildCount)
        playing.cancelAndJoin()
    }

    @Test
    fun aGameThatMayNoLongerStartOnceItIsBuiltIsNotServed() = blockingTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        assertFalse(player().play(start = GameStart(), permission = FakeRunPermission { builds.isEmpty }) { error("Up without being allowed to") })
        builds.receive()
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aGameThatReplacesTheOneInTheBrowserIsServedOnceThatOneIsGone() = blockingTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        val player = player()
        val isFirstUp = CompletableDeferred<Unit>()
        val first = launch { player.play(start = GameStart()) { isFirstUp.complete(Unit) } }
        withTimeout(10_000) { isFirstUp.await() }
        builds.receive()
        val isSecondUp = CompletableDeferred<Unit>()
        val second = launch {
            val takeOver: suspend () -> Unit = {
                assertEquals(200, page(opened.single()).statusCode(), "the first one plays until then")
                first.cancelAndJoin()
            }
            player.play(start = GameStart(), takeOver = takeOver) { isSecondUp.complete(Unit) }
        }
        withTimeout(10_000) { isSecondUp.await() }
        builds.receive()
        assertEquals(200, page(opened.last()).statusCode())
        player.onCodeChanged()
        withTimeout(10_000) { builds.receive() }
        second.cancelAndJoin()
    }

    @Test
    fun whatChangesWhileAGameWaitsToStartIsInItsBuild() = blockingTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        val player = player()
        var isAllowed = false
        val isUp = CompletableDeferred<Unit>()
        val permission = FakeRunPermission(whenAsked = {
            player.onCodeChanged()
            true.also { isAllowed = true }
        }) { isAllowed }
        val playing = launch { player.play(start = GameStart(), permission = permission) { isUp.complete(Unit) } }
        withTimeout(10_000) { isUp.await() }
        builds.receive()
        delay(200)
        assertTrue(builds.tryReceive().isFailure, "It was built again for a change its first build had.")
        playing.cancelAndJoin()
    }

    @Test
    fun aFailedBuildOrAMissingPageServesNothing() = blockingTest {
        isBuildSuccessful = false
        assertFalse(player().play(start = GameStart()) { error("Up without a build") })
        isBuildSuccessful = true
        assertFalse(player().play(start = GameStart()) { error("Up without a page") })
        assertEquals(listOf(WorkspaceStatus.WEB_GAME_MISSING), statuses)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aBrowserThatCantBeOpenedLeavesTheAddressInTheConsole() = blockingTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        canOpenBrowser = false
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player().play(start = GameStart()) { isUp.complete(Unit) } }
        withTimeout(10_000) { isUp.await() }
        withTimeout(10_000) { while (WorkspaceStatus.BROWSER_NOT_OPENED !in statuses) delay(10) }
        playing.cancelAndJoin()
    }

    @Test
    fun theServedPageListensForReloads() = blockingTest {
        File(distribution, "index.html").apply { parentFile.mkdirs() }.writeText("<body></body>")
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player().play(start = GameStart()) { isUp.complete(Unit) } }
        withTimeout(10_000) { isUp.await() }
        assertContains(page(opened.single()).body(), WebGameServer.EVENTS_PATH)
        playing.cancelAndJoin()
    }

    @Test
    fun theAddressEndsItsMessageSoNothingIsTakenForPartOfIt() {
        listOf(WorkspaceStatus.WEB_GAME_SERVED, WorkspaceStatus.BROWSER_NOT_OPENED).forEach { status ->
            assertTrue(status.english.endsWith("%1\$s"), "\${status.name} has text after the address, which a link detector or an agent would take for part of it.")
        }
    }
}
