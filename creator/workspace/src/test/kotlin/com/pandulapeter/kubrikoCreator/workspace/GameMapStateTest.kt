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

import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.ProjectDigest
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class GameMapStateTest {
    private val changes = MutableSharedFlow<Unit>()
    private val reports = mutableListOf<Throwable>()
    private var computeCount = 0
    private var computeGate: CompletableDeferred<Unit>? = null
    private var failingComputation = 0
    private val findings = MutableStateFlow<List<HealthFinding>?>(emptyList())

    private fun mapNamed(name: String) = GameMap(ProjectDigest.of(name, ProjectModel.EMPTY, emptyMap(), emptyMap()), emptyList())

    private fun TestScope.gameMapState(
        changes: Flow<Any?> = this@GameMapStateTest.changes,
        scopeDispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
    ): GameMapState {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return GameMapState(
            changes = changes,
            compute = {
                val count = ++computeCount
                if (count == 2) computeGate?.await()
                check(count != failingComputation) { "boom" }
                mapNamed("map $count")
            },
            findings = findings,
            scope = CoroutineScope(backgroundScope.coroutineContext + scopeDispatcher),
            report = { reports += it },
            computeDispatcher = dispatcher,
        )
    }

    private fun TestScope.collect(state: GameMapState) = backgroundScope.launch(StandardTestDispatcher(testScheduler)) { state.gameMap.collect {} }

    private suspend fun TestScope.changeAndWaitOutTheDebounce() {
        changes.emit(Unit)
        advanceTimeBy(GameMapState.DEBOUNCE_IN_MILLISECONDS + 1)
    }

    @Test
    fun nothingIsComputedWhileNothingCollects() = runTest {
        val state = gameMapState()
        runCurrent()
        changes.emit(Unit)
        advanceTimeBy(1_000)
        assertEquals(0, computeCount)
        assertNull(state.gameMap.value)
    }

    @Test
    fun theFirstMapComesAtOnceAndQuickChangesComputeOnce() = runTest {
        val state = gameMapState()
        collect(state)
        runCurrent()
        assertEquals(1, computeCount)
        assertEquals(mapNamed("map 1"), state.gameMap.value)
        changes.emit(Unit)
        advanceTimeBy(50)
        changes.emit(Unit)
        advanceTimeBy(GameMapState.DEBOUNCE_IN_MILLISECONDS - 1)
        assertEquals(1, computeCount)
        advanceTimeBy(2)
        assertEquals(2, computeCount)
        assertEquals(mapNamed("map 2"), state.gameMap.value)
    }

    @Test
    fun aSlowComputationIsCancelledByANewerChange() = runTest {
        val gate = CompletableDeferred<Unit>().also { computeGate = it }
        val state = gameMapState()
        collect(state)
        runCurrent()
        changeAndWaitOutTheDebounce()
        assertEquals(2, computeCount)
        changeAndWaitOutTheDebounce()
        assertEquals(mapNamed("map 3"), state.gameMap.value)
        gate.complete(Unit)
        runCurrent()
        assertEquals(mapNamed("map 3"), state.gameMap.value)
    }

    @Test
    fun aFailedComputationIsReportedAndTheNextChangeComputesAgain() = runTest {
        failingComputation = 2
        val state = gameMapState()
        collect(state)
        runCurrent()
        changeAndWaitOutTheDebounce()
        assertEquals(listOf("boom"), reports.map { it.message })
        assertEquals(mapNamed("map 1"), state.gameMap.value)
        changeAndWaitOutTheDebounce()
        assertEquals(mapNamed("map 3"), state.gameMap.value)
        assertEquals(1, reports.size)
    }

    @Test
    fun stoppingCollectingStopsComputing() = runTest {
        val state = gameMapState()
        val collector = collect(state)
        runCurrent()
        collector.cancel()
        runCurrent()
        changes.emit(Unit)
        advanceTimeBy(1_000)
        assertEquals(1, computeCount)
    }

    @Test
    fun theMapShowsTheHealthChecksFindingsWithoutComputingAgain() = runTest {
        val state = gameMapState()
        collect(state)
        runCurrent()
        val unused = HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Ghost"))
        findings.value = listOf(unused)
        runCurrent()
        assertEquals(mapNamed("map 1").copy(findings = listOf(unused)), state.gameMap.value)
        findings.value = null
        runCurrent()
        assertEquals(mapNamed("map 1"), state.gameMap.value, "Before the findings are worked out, the map shows none.")
        assertEquals(1, computeCount)
    }

    @Test
    fun stateFlowSourcesDontDelayTheFirstMap() = runTest {
        val types = MutableStateFlow(0)
        val resources = MutableStateFlow(0)
        // Unconfined, so the first computation has started by the time the sources would replay their values.
        val state = gameMapState(changes = merge(types.drop(1), resources.drop(1)), scopeDispatcher = UnconfinedTestDispatcher(testScheduler))
        collect(state)
        runCurrent()
        assertEquals(0L, testScheduler.currentTime)
        assertEquals(mapNamed("map 1"), state.gameMap.value)
    }

    @Test
    fun aCustomEventAloneReadAgainIsAChange() = runTest {
        val repository = FakeBlockTypeRepository()
        val blockTypes = blockTypesController(repository = repository).apply { reload() }
        val context = commandContext(blockTypes = blockTypes)
        val state = GameMapState.of(
            blockTypes = blockTypes,
            resources = MutableStateFlow(0),
            scenes = context.scenes,
            commands = CommandExecutor(context, testScope()),
            changedOutside = emptyFlow(),
            findings = findings,
            scope = CoroutineScope(backgroundScope.coroutineContext + StandardTestDispatcher(testScheduler)),
            report = { reports += it },
            computeDispatcher = StandardTestDispatcher(testScheduler),
        )
        collect(state)
        runCurrent()
        assertEquals(emptyList(), state.gameMap.value?.digest?.customEvents)
        repository.storedCustomEvents["Hit"] = CustomEventDefinition("Hit")
        blockTypes.reload()
        advanceTimeBy(GameMapState.DEBOUNCE_IN_MILLISECONDS + 1)
        assertEquals(listOf("Hit"), state.gameMap.value?.digest?.customEvents?.map { it.name })
        assertEquals(emptyList(), reports)
    }
}
