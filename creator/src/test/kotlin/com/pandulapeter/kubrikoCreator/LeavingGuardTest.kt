/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LeavingGuardTest {
    private val events = mutableListOf<String>()
    private var isWorking = false
    private val guard = LeavingGuard(isAssistantWorking = { isWorking }, stopAssistant = { events += "stop" })
    private val spriteGuardThatProceeds: (() -> Unit) -> Unit = { proceed ->
        events += "sprite"
        proceed()
    }

    @Test
    fun leavingWithNoProjectOpenProceedsAtOnce() {
        isWorking = true
        guard.leave(projectGuard = null) { events += "left" }
        assertEquals(listOf("left"), events)
        assertFalse(guard.isAsking.value)
    }

    @Test
    fun leavingWhileIdleProceeds() {
        guard.leave(spriteGuardThatProceeds) { events += "left" }
        assertEquals(listOf("sprite", "stop", "left"), events)
        assertFalse(guard.isAsking.value)
    }

    @Test
    fun leavingWhileWorkingWaitsForConfirm() {
        isWorking = true
        guard.leave(spriteGuardThatProceeds) { events += "left" }
        assertTrue(guard.isAsking.value)
        assertEquals(emptyList(), events)
        guard.confirm()
        assertFalse(guard.isAsking.value)
        assertEquals(listOf("sprite", "stop", "left"), events)
    }

    @Test
    fun dismissKeepsTheProject() {
        isWorking = true
        guard.leave(spriteGuardThatProceeds) { events += "left" }
        guard.dismiss()
        assertFalse(guard.isAsking.value)
        guard.confirm()
        assertEquals(emptyList(), events, "a confirm after the dismissal has nothing to leave")
    }

    @Test
    fun theAssistantIsAskedBeforeTheSpriteGuard() {
        isWorking = true
        guard.leave(spriteGuardThatProceeds) { events += "left" }
        guard.dismiss()
        assertEquals(emptyList(), events, "keeping the assistant working never reaches the sprite editor's dialog")
    }

    @Test
    fun aSpriteGuardThatKeepsTheProjectLeavesTheTurnRunning() {
        isWorking = true
        guard.leave({ events += "sprite kept" }) { events += "left" }
        guard.confirm()
        assertEquals(listOf("sprite kept"), events)
    }

    @Test
    fun aSecondLeaveWhileAskingReplacesTheFirst() {
        isWorking = true
        guard.leave(spriteGuardThatProceeds) { events += "closed" }
        guard.leave(spriteGuardThatProceeds) { events += "quit" }
        guard.confirm()
        assertEquals(listOf("sprite", "stop", "quit"), events)
    }
}
