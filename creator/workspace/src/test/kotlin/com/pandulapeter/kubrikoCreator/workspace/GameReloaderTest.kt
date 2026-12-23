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
import com.pandulapeter.kubrikoCreator.commands.UnapprovedChanges
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.session.ClassShape
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GameReloaderTest {
    private val ball = ClassShape(superName = "java/lang/Object", interfaces = emptyList(), instanceFields = setOf("color:J"), stateHash = null)
    private val ballWithLabel = ball.copy(instanceFields = ball.instanceFields + "label:Ljava/lang/String;")
    private val folders = listOf(File("/game/build/classes"))
    private val console = ConsoleLog()
    private var builtShapes = mapOf("game/Ball" to ball)
    private var buildResult: () -> List<File>? = { folders }
    private var isGameRunning = true

    /**
     * What a game that starts waits for before it is up.
     */
    private var isUp = CompletableDeferred(Unit)
    private val reloads = mutableListOf<String>()
    private var reloadResult: suspend () -> Boolean = { true }
    private var builds = 0
    private var shapesFailure: Exception? = null
    private var restarts = 0
    private var restartPermission: RunPermission = RunPermission.Given
    private val projectBuilds = FakeProjectBuilds()
    private var mayLoadChangedCode = true
    private var unapprovedChanges: suspend () -> UnapprovedChanges = { UnapprovedChanges.NONE }
    private var unapprovedBuildChanges = UnapprovedChanges.NONE
    private val heldChange = HeldGameChange(console, { unapprovedChanges() }, { unapprovedBuildChanges }) { mayLoadChangedCode }

    private suspend fun mayStart(permission: RunPermission) = permission.isGiven() || permission.ask()

    private fun TestScope.createReloader() = GameReloader(
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        builds = projectBuilds,
        buildClasses = {
            builds++
            buildResult()
        },
        readShapes = {
            assertEquals(folders, it)
            shapesFailure?.let { failure -> throw failure }
            builtShapes
        },
        isGameRunning = {
            isUp.await()
            isGameRunning
        },
        isGamePlaying = { isGameRunning && isUp.isCompleted },
        reload = { _, taskName ->
            reloads += taskName
            reloadResult()
        },
        restartGame = { permission ->
            restarts++
            restartPermission = permission
        },
        console = console,
        heldChange = heldChange,
        currentTimeMillis = { 0L },
    )

    private val statuses get() = console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>()

    @Test
    fun aChangeToCodeOnlyIsReloadedIntoTheRunningGame() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        reloader.onCodeChanged()
        assertEquals(listOf("hotReloadDesktopMain"), reloads)
        assertEquals(0, restarts)
        assertEquals(ConsoleEntry.Status(WorkspaceStatus.GAME_RELOADED, arguments = listOf("0.0")), statuses.last())
    }

    @Test
    fun classesThatCantBeReadAreReportedAndTheNextChangeIsStillApplied() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        shapesFailure = IOException("Ball.class")
        reloader.onCodeChanged()
        assertEquals(WorkspaceStatus.GAME_CHANGES_NOT_APPLIED, statuses.last().text)
        shapesFailure = null
        reloader.onCodeChanged()
        assertEquals(listOf("hotReloadDesktopMain"), reloads)
    }

    @Test
    fun anUnexpectedFailureIsReportedAndTheNextChangeIsStillApplied() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        shapesFailure = ArrayIndexOutOfBoundsException()
        reloader.onCodeChanged()
        assertEquals(WorkspaceStatus.GAME_CHANGES_NOT_APPLIED, statuses.last().text)
        shapesFailure = null
        reloader.onCodeChanged()
        assertEquals(listOf("hotReloadDesktopMain"), reloads)
    }

    @Test
    fun aClassWhoseShapeChangedRestartsTheGameNamingItsType() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball, "game/Ball\$State" to ball))
        builtShapes = mapOf("game/Ball" to ballWithLabel, "game/Ball\$State" to ballWithLabel, "game/Star" to ballWithLabel)
        reloader.onCodeChanged()
        assertTrue(reloads.isEmpty())
        assertEquals(1, restarts)
        assertEquals(ConsoleEntry.Status(WorkspaceStatus.GAME_RESTARTING, arguments = listOf("Ball")), statuses.last())
    }

    @Test
    fun theShapesOfReloadedClassesAreWhatTheNextChangeIsComparedWith() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", emptyMap())
        builtShapes = mapOf("game/Star" to ball)
        reloader.onCodeChanged()
        builtShapes = mapOf("game/Star" to ballWithLabel)
        reloader.onCodeChanged()
        assertEquals(1, reloads.size)
        assertEquals(1, restarts, "Star was new to the game with the first reload, and changed shape with the second")
    }

    @Test
    fun aReloadThatFailedBecauseTheGameWasStoppedStartsNothingAndReportsNothing() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        reloadResult = {
            isGameRunning = false
            false
        }
        reloader.onCodeChanged()
        assertEquals(listOf("hotReloadDesktopMain"), reloads)
        assertEquals(0, restarts)
        assertTrue(statuses.none { it.isError }, "$statuses")
    }

    @Test
    fun aGameStoppedWhileItsChangesBuildIsntStartedAgainForAChangedShape() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        builtShapes = mapOf("game/Ball" to ballWithLabel)
        buildResult = {
            isGameRunning = false
            folders
        }
        reloader.onCodeChanged()
        assertEquals(0, restarts)
        assertTrue(statuses.none { it.text == WorkspaceStatus.GAME_RESTARTING }, "$statuses")
    }

    @Test
    fun changesWaitWhileTheCodeMayNotRunAndAreAppliedTogetherOnceItMay() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        heldChange.applyApproved()
        mayLoadChangedCode = false
        reloader.onCodeChanged()
        reloader.onCodeChanged()
        assertEquals(0, builds)
        assertTrue(heldChange.isWaiting.value)
        assertEquals(listOf(ConsoleEntry.Status(WorkspaceStatus.GAME_WAITING_FOR_APPROVAL)), statuses, "The console says so once.")
        mayLoadChangedCode = true
        heldChange.applyApproved()
        assertEquals(listOf("hotReloadDesktopMain"), reloads)
        assertFalse(heldChange.isWaiting.value)
        assertEquals(WorkspaceStatus.GAME_RELOADED, statuses.last().text)
    }

    @Test
    fun aChangeTheUserAllowedIsAppliedThoughAnAgentStillWorksAndTheNextOneWaits() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        mayLoadChangedCode = false
        builtShapes = mapOf("game/Ball" to ballWithLabel)
        reloader.onCodeChanged()
        assertEquals(0, restarts)
        heldChange.applyApproved()
        assertEquals(1, restarts)
        reloader.onCodeChanged()
        assertEquals(1, builds)
        assertTrue(heldChange.isWaiting.value)
    }

    @Test
    fun whatAnAgentChangedAfterTheUserAllowedItIsHeldAgain() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        mayLoadChangedCode = false
        reloader.onCodeChanged()
        unapprovedChanges = { UnapprovedChanges.FOUND }
        heldChange.applyApproved()
        assertEquals(0, builds)
        assertTrue(heldChange.isWaiting.value)
        assertEquals(2, statuses.count { it.text == WorkspaceStatus.GAME_WAITING_FOR_APPROVAL }, "the console says why nothing ran")
        unapprovedChanges = { UnapprovedChanges.NONE }
        heldChange.applyApproved()
        assertEquals(1, builds)
        assertFalse(heldChange.isWaiting.value)
    }

    @Test
    fun whatAnAgentChangesWhileTheGameIsBuiltToStartAgainKeepsItFromStarting() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        builtShapes = mapOf("game/Ball" to ballWithLabel)
        reloader.onCodeChanged()
        assertEquals(1, restarts)
        assertTrue(mayStart(restartPermission))
        mayLoadChangedCode = false
        assertTrue(mayStart(restartPermission), "an agent at work changed nothing yet")
        unapprovedChanges = { UnapprovedChanges.FOUND }
        assertFalse(mayStart(restartPermission))
        assertEquals(WorkspaceStatus.GAME_NOT_RESTARTED, statuses.last().text)
    }

    @Test
    fun whatCantBeToldIsNotSaidToHaveChanged() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        mayLoadChangedCode = false
        unapprovedChanges = { UnapprovedChanges.UNKNOWN }
        reloader.onCodeChanged()
        assertTrue(heldChange.isWaiting.value)
        assertFalse(mayStart(heldChange.permissionToRestart))
        assertEquals(listOf(WorkspaceStatus.GAME_WAITING_UNCOMPARED, WorkspaceStatus.GAME_NOT_RESTARTED_UNCOMPARED), statuses.map { it.text })
    }

    @Test
    fun aChangeThatMayRunByTheTimeTheFilesAreComparedIsNotHeld() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        mayLoadChangedCode = false
        unapprovedChanges = {
            mayLoadChangedCode = true
            UnapprovedChanges.NONE
        }
        reloader.onCodeChanged()
        assertFalse(heldChange.isWaiting.value)
        assertEquals(listOf("hotReloadDesktopMain"), reloads)
    }

    @Test
    fun whatAnAgentChangesWhileAnAllowedChangeIsBuiltHoldsIt() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        buildResult = {
            mayLoadChangedCode = false
            unapprovedChanges = { UnapprovedChanges.FOUND }
            folders
        }
        reloader.onCodeChanged()
        assertEquals(1, builds)
        assertEquals(emptyList(), reloads)
        assertTrue(heldChange.isWaiting.value)
        buildResult = { folders }
        unapprovedChanges = { UnapprovedChanges.NONE }
        heldChange.applyApproved()
        assertEquals(listOf("hotReloadDesktopMain"), reloads)
        assertFalse(heldChange.isWaiting.value)
    }

    @Test
    fun aGameThatEndsWhileItsAllowedChangeIsLookedAtLeavesNothingWaiting() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        mayLoadChangedCode = false
        reloader.onCodeChanged()
        val answer = CompletableDeferred<UnapprovedChanges>()
        unapprovedChanges = { answer.await() }
        heldChange.applyApproved()
        isGameRunning = false
        heldChange.clear()
        answer.complete(UnapprovedChanges.FOUND)
        assertFalse(heldChange.isWaiting.value)
        assertEquals(0, builds)
    }

    @Test
    fun aChangeMadeWhileTheGameStartsIsHeldOnlyIfAnAgentMadeItSinceTheUserPlayed() = runTest {
        val reloader = createReloader()
        mayLoadChangedCode = false
        isUp = CompletableDeferred()
        reloader.onCodeChanged()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        isUp.complete(Unit)
        assertEquals(1, builds)
        isUp = CompletableDeferred()
        unapprovedChanges = { UnapprovedChanges.FOUND }
        reloader.onCodeChanged()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        isUp.complete(Unit)
        assertEquals(1, builds)
        assertTrue(heldChange.isWaiting.value)
    }

    @Test
    fun aChangeForAGameThatEndedIsNotHeld() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", emptyMap())
        mayLoadChangedCode = false
        reloader.onCodeChanged()
        isGameRunning = false
        heldChange.clear()
        reloader.onCodeChanged()
        mayLoadChangedCode = true
        heldChange.applyApproved()
        assertFalse(heldChange.isWaiting.value)
        assertEquals(1, statuses.size)
        assertEquals(0, builds)
    }

    @Test
    fun nothingIsBuiltForAGameStartedWithoutHotReloadOrForNoGame() = runTest {
        val reloader = createReloader()
        reloader.onCodeChanged()
        reloader.onGameStarting(null, emptyMap())
        reloader.onCodeChanged()
        reloader.onGameStarting("hotReloadDesktopMain", emptyMap())
        isGameRunning = false
        reloader.onCodeChanged()
        assertEquals(0, builds)
    }

    @Test
    fun aFailedBuildLeavesTheGameAsItIs() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", emptyMap())
        buildResult = { null }
        reloader.onCodeChanged()
        assertEquals(1, builds)
        assertTrue(reloads.isEmpty())
        assertEquals(0, restarts)
    }

    @Test
    fun aFailedReloadRestartsTheGame() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", emptyMap())
        reloadResult = { false }
        reloader.onCodeChanged()
        assertEquals(1, restarts)
        assertEquals(ConsoleEntry.Status(WorkspaceStatus.GAME_RELOAD_FAILED, isError = true), statuses.last())
    }

    @Test
    fun aChangeMadeWhileTheFirstGameStartsIsAppliedOnceItIsUp() = runTest {
        val reloader = createReloader()
        isUp = CompletableDeferred()
        reloader.onCodeChanged()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        assertEquals(0, builds)
        isUp.complete(Unit)
        assertEquals(1, builds)
        assertEquals(listOf("hotReloadDesktopMain"), reloads)
    }

    @Test
    fun aChangeMadeWhileAGameIsReplacedIsAppliedToTheNewOne() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        isUp = CompletableDeferred()
        reloader.onCodeChanged()
        reloader.onGameStarting("hotReloadDesktopGame", mapOf("game/Ball" to ballWithLabel))
        builtShapes = mapOf("game/Ball" to ballWithLabel)
        isUp.complete(Unit)
        assertEquals(listOf("hotReloadDesktopGame"), reloads)
        assertEquals(0, restarts, "the shapes compared are the new game's")
    }

    @Test
    fun changesMadeWhileOneIsAppliedAreAppliedTogetherAfterIt() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", emptyMap())
        val firstReload = CompletableDeferred<Boolean>()
        reloadResult = { firstReload.await() }
        reloader.onCodeChanged()
        reloadResult = { true }
        reloader.onCodeChanged()
        reloader.onCodeChanged()
        assertEquals(1, builds)
        firstReload.complete(true)
        assertEquals(2, builds)
        assertEquals(2, reloads.size)
    }

    @Test
    fun nothingElseIsBuiltFromTheBuildOfAChangeUntilItIsReloaded() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        val isReloaded = CompletableDeferred<Boolean>()
        val comparison = CompletableDeferred<UnapprovedChanges>()
        reloadResult = { isReloaded.await() }
        buildResult = {
            unapprovedChanges = { comparison.await() }
            folders
        }
        reloader.onCodeChanged()
        val other = async(UnconfinedTestDispatcher(testScheduler)) { projectBuilds.holding { reloads.size } }
        assertFalse(other.isCompleted, "the files are being compared")
        comparison.complete(UnapprovedChanges.NONE)
        assertEquals(listOf("hotReloadDesktopMain"), reloads)
        assertFalse(other.isCompleted, "the reload hands over what is built when it runs")
        isReloaded.complete(true)
        assertEquals(1, other.await())
    }

    @Test
    fun buildFilesAnAgentChangedByTheTimeTheReloadRanAreSaid() = runTest {
        val reloader = createReloader()
        reloader.onGameStarting("hotReloadDesktopMain", mapOf("game/Ball" to ball))
        reloadResult = { true.also { unapprovedBuildChanges = UnapprovedChanges.FOUND } }
        reloader.onCodeChanged()
        assertEquals(listOf(WorkspaceStatus.GAME_RELOADED_WITH_CHANGED_BUILD, WorkspaceStatus.GAME_RELOADED), statuses.map { it.text })
    }
}
