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

    private suspend fun run(permission: FakeRunPermission) = builds.buildAndRun(permission, build = { "code".also { events += "built" } }) { _, built -> built.also { events += "ran" } }

    @Test
    fun nothingElseBuildsFromTheBuildUntilWhatItMadeRan() = runTest {
        val compared = CompletableDeferred<Boolean>()
        val running = async { run(FakeRunPermission { compared.await() }) }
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
        val permission = FakeRunPermission(whenAsked = { answer.await().also { isAllowed = it } }) { isAllowed.also { events += "compared" } }
        val running = async { run(permission) }
        runCurrent()
        assertFalse(builds.isHeld)
        builds.holding { events += "built by another" }
        answer.complete(true)
        assertEquals("code", running.await())
        assertEquals(listOf("built", "compared", "built by another", "built", "compared", "ran"), events)
    }

    @Test
    fun whatIsRefusedOrCouldNotBeBuiltNeverRuns() = runTest {
        assertNull(run(FakeRunPermission { false }))
        assertEquals(listOf("built"), events)
        assertNull(builds.buildAndRun(FakeRunPermission { error("Asked about nothing.") }, build = { null as String? }) { _, built -> built.also { events += "ran" } })
        assertEquals(listOf("built"), events)
    }

    @Test
    fun aRunCancelledWhileItIsComparedOrAskedAboutLeavesTheBuildsFree() = runTest {
        val never = CompletableDeferred<Boolean>()
        listOf(FakeRunPermission { never.await() }, FakeRunPermission(whenAsked = never::await) { false }).forEachIndexed { index, permission ->
            val running = launch { run(permission) }
            runCurrent()
            assertEquals(index == 0, builds.isHeld)
            running.cancelAndJoin()
            assertFalse(builds.isHeld)
        }
        assertTrue("ran" !in events)
    }
}
