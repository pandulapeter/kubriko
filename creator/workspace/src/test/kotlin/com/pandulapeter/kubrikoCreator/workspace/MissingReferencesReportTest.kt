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

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class MissingReferencesReportTest {
    private val changes = MutableSharedFlow<Unit>()
    private val console = mutableListOf<ConsoleEntry>()
    private val failures = mutableListOf<Throwable>()
    private var findings = listOf(missing("Gone", RelationPlace.Type("Door", 0, 0)))
    private var isFailing = false

    private fun missing(name: String, place: RelationPlace) = HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, place.owner, place.toString(), usage = name, place = place)

    private fun entry(status: WorkspaceStatus, vararg arguments: String): ConsoleEntry = ConsoleEntry.Status(status, isError = true, arguments = arguments.toList())

    private fun TestScope.report() = MissingReferencesReport(
        changes = changes,
        compute = {
            check(!isFailing) { "boom" }
            findings
        },
        scope = CoroutineScope(backgroundScope.coroutineContext + StandardTestDispatcher(testScheduler)),
        report = { console += it },
        reportFailure = { failures += it },
        computeDispatcher = StandardTestDispatcher(testScheduler),
        now = { testScheduler.currentTime },
    )

    private suspend fun TestScope.change() {
        changes.emit(Unit)
        advanceTimeBy(MissingReferencesReport.DEBOUNCE_IN_MILLISECONDS + 1)
        runCurrent()
    }

    @Test
    fun whatStartsToDangleAfterAChangeOutsideIsReportedOnce() = runTest {
        val report = report()
        runCurrent()
        assertEquals(emptyList(), console)
        report.onChangedOutside()
        findings = findings + missing("Brick", RelationPlace.Type("Ball", 1, 2))
        change()
        change()
        assertEquals(listOf(entry(WorkspaceStatus.REFERENCE_MISSING_IN_BLOCK, "Ball", "2", "3", "Brick")), console)
    }

    @Test
    fun aPlaceIsCountedFromOneAsFarAsItGoes() = runTest {
        val report = report()
        runCurrent()
        report.onChangedOutside()
        findings = listOf(missing("Brick", RelationPlace.Type("Game", 0)), missing("files/hit.wav", RelationPlace.Type("Game")), missing("files/theme.mp3", RelationPlace.Scene("level")))
        change()
        assertEquals(
            listOf(
                entry(WorkspaceStatus.REFERENCE_MISSING_IN_EVENT, "Game", "1", "Brick"),
                entry(WorkspaceStatus.REFERENCE_MISSING, "Game", "files/hit.wav"),
                entry(WorkspaceStatus.REFERENCE_MISSING, "Scene level", "files/theme.mp3"),
            ),
            console,
        )
    }

    @Test
    fun whatStartsToDangleThroughCreatorsOwnChangesOrLongAfterOneOutsideIsLeftToTheHealthChecks() = runTest {
        val report = report()
        runCurrent()
        findings = findings + missing("Brick", RelationPlace.Type("Ball", 1, 2))
        change()
        report.onChangedOutside()
        advanceTimeBy(MissingReferencesReport.REPORT_WINDOW_IN_MILLISECONDS + 1)
        findings = findings + missing("Wall", RelationPlace.Type("Ball", 2, 0))
        change()
        assertEquals(emptyList(), console)
    }

    @Test
    fun aFailedCheckIsReportedAndTheNextChangeChecksAgain() = runTest {
        val report = report()
        runCurrent()
        report.onChangedOutside()
        isFailing = true
        findings = findings + missing("Brick", RelationPlace.Type("Ball", 1, 2))
        change()
        assertEquals(1, failures.size)
        isFailing = false
        change()
        assertEquals(1, console.size)
    }
}
