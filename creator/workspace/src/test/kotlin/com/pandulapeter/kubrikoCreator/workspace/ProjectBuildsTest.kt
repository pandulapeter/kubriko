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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * How the project's code is built, compared, and run ([buildAndRun]).
 */
class ProjectBuildsTest {
    private val events = mutableListOf<String>()
    private val builds = FakeProjectBuilds()

    private suspend fun run(permission: RunPermission) = builds.buildAndRun(permission, build = { "code".also { events += "built" } }) { _, built -> built.also { events += "ran" } }

    @Test
    fun nothingElseBuildsFromTheBuildUntilWhatItMadeRan() = runTest {
        val compared = CompletableDeferred<Boolean>()
        val running = async { run(FakeRunPermission { "built" !in events || compared.await() }) }
        runCurrent()
        launch { builds.holding { events += "built by another" } }
        runCurrent()
        assertEquals(listOf("built"), events)
        compared.complete(true)
        assertEquals("code", running.await())
        runCurrent()
        assertEquals(listOf("built", "ran", "built by another"), events)
    }

    @Test
    fun othersBuildWhileTheUserIsAskedAndWhatTheyAllowedIsBuiltAndComparedAgain() = runTest {
        val answer = CompletableDeferred<Boolean>()
        var isAllowed = false
        val permission = FakeRunPermission(whenAsked = { answer.await().also { isAllowed = it } }) { (isAllowed || "built" !in events).also { events += "compared" } }
        val running = async { run(permission) }
        runCurrent()
        assertFalse(builds.isHeld)
        builds.holding { events += "built by another" }
        answer.complete(true)
        assertEquals("code", running.await())
        assertEquals(listOf("compared", "built", "compared", "built by another", "compared", "built", "compared", "ran"), events)
    }

    @Test
    fun whatIsRefusedOrCouldNotBeBuiltNeverRuns() = runTest {
        assertNull(run(FakeRunPermission { "built" !in events }))
        assertEquals(listOf("built"), events)
        assertNull(builds.buildAndRun(RunPermission.Given, build = { null as String? }) { _, built -> built.also { events += "ran" } })
        assertEquals(listOf("built"), events)
    }

    @Test
    fun whatMayNotRunBeforeItIsBuiltIsNotBuilt() = runTest {
        assertNull(run(FakeRunPermission { false }))
        assertFalse(builds.buildOnly(FakeRunPermission { false }) { true.also { events += "built" } })
        assertEquals(emptyList(), events)
    }

    @Test
    fun aBuildOfWhichNothingRunsIsComparedOnlyBeforeIt() = runTest {
        assertTrue(builds.buildOnly(FakeRunPermission { "built" !in events }) { true.also { events += "built" } })
        assertFalse(builds.buildOnly(RunPermission.Given) { false })
        assertEquals(listOf("built"), events)
    }

    @Test
    fun buildFilesThatChangedAreSaidOnceTheBuildThatReadThemIsOverWhateverCameOfIt() = runTest {
        builds.whenReporting = { false.also { events += "said" } }
        run(FakeRunPermission { true })
        builds.buildAndRun(RunPermission.Given, build = { null as String? }) { _, built -> built }
        builds.buildOnly(RunPermission.Given) { false }
        assertEquals(listOf("built", "said", "ran", "said", "said"), events)
    }

    @Test
    fun buildFilesThatChangedAreSaidOnceForARunHoweverOftenItIsBuilt() = runTest {
        builds.whenReporting = { true.also { events += "said" } }
        var isAllowed = false
        val permission = FakeRunPermission(whenAsked = { true.also { isAllowed = it } }) { isAllowed || "built" !in events }
        builds.buildAndRun(permission, rehearse = { true.also { events += "compiled" } }, build = { "code".also { events += "built" } }) { _, built -> built.also { events += "ran" } }
        assertEquals(listOf("compiled", "said", "built", "compiled", "built", "ran"), events)
    }

    @Test
    fun aRunCancelledWhileItIsComparedOrAskedAboutLeavesTheBuildsFree() = runTest {
        val never = CompletableDeferred<Boolean>()
        listOf(FakeRunPermission { "built" !in events || never.await() }, FakeRunPermission(whenAsked = never::await) { false }).forEachIndexed { index, permission ->
            val running = launch { run(permission) }
            runCurrent()
            assertEquals(index == 0, builds.isHeld)
            running.cancelAndJoin()
            assertFalse(builds.isHeld)
        }
        assertTrue("ran" !in events)
    }
}
