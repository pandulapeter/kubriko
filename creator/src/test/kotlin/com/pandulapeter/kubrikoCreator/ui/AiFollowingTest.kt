/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubrikoCreator.commands.AiStep
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.settings.CreatorSettings
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ActorTypeHighlight
import com.pandulapeter.kubrikoCreator.ui.scenes.SceneHighlight
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AiFollowingTest {
    private fun step(target: CommandTarget?, isRunning: Boolean = false, changesProject: Boolean = true) =
        AiStep(id = 4, toolName = "add_block", target = target, isRunning = isRunning, changesProject = changesProject)

    @Test
    fun theEditorFollowsChangesToTypesAndScenes() {
        assertEquals(WorkspaceSelection.BlockType("Paddle"), step(CommandTarget.BlockType("Paddle", 1), isRunning = true).selectionToFollow())
        assertEquals(WorkspaceSelection.Scene("main"), step(CommandTarget.Scene("main")).selectionToFollow())
        assertNull(step(CommandTarget.Game).selectionToFollow())
        assertNull(step(null).selectionToFollow())
    }

    @Test
    fun readsAreNotFollowed() {
        assertNull(step(CommandTarget.BlockType("Paddle"), changesProject = false).selectionToFollow())
        val change = step(CommandTarget.BlockType("Paddle"))
        val read = step(CommandTarget.BlockType("Ball"), changesProject = false).copy(id = 5)
        assertEquals(change, listOf(change, read).newestChange())
        assertNull(listOf(read).newestChange())
    }

    @Test
    fun theOpenActorTypeLightsUpWhatTheStepIsAbout() {
        val finished = step(CommandTarget.BlockType("Paddle", 1, 2))
        assertEquals(ActorTypeHighlight(key = 4, eventIndex = 1, blockIndex = 2), finished.highlightIn("Paddle"))
        assertNull(finished.highlightIn("Ball"))
        assertNull(step(CommandTarget.BlockType("Paddle", 1, 2), isRunning = true).highlightIn("Paddle"))
        assertNull(step(CommandTarget.BlockType("Paddle"), isRunning = true).flashKey)
    }

    @Test
    fun theOpenSceneLightsUpTheActorsTheStepChanged() {
        val finished = step(CommandTarget.Scene("main", listOf("ball", "paddle")))
        assertEquals(SceneHighlight(key = 4, actorIds = setOf("ball", "paddle")), finished.highlightInScene("main"))
        assertNull(finished.highlightInScene("other"))
        assertNull(step(CommandTarget.Scene("main")).highlightInScene("main"))
        assertNull(step(CommandTarget.Scene("main", listOf("ball")), isRunning = true).highlightInScene("main"))
    }

    @Test
    fun theSidebarLightsUpActorTypesAndScenes() {
        assertEquals("Paddle", step(CommandTarget.BlockType("Paddle")).sidebarName())
        assertEquals("main", step(CommandTarget.Scene("main")).sidebarName())
        assertNull(step(CommandTarget.Game).sidebarName())
    }

    @Test
    fun aStepTheUserWentBackToIsShownUntilTheAiMakesAnotherChange() {
        val latest = step(CommandTarget.BlockType("Paddle"))
        val earlier = step(CommandTarget.Scene("main")).copy(id = 2)
        val revisited = RevisitedAiStep(earlier, latestStepId = 4)
        assertEquals(ShownAiStep(earlier, revisited), shownAiStep(latest, revisited))
        assertEquals(ShownAiStep(latest, flashKey = 4), shownAiStep(latest, null))
        assertEquals(latest, shownAiStep(latest, RevisitedAiStep(earlier, latestStepId = 3))?.step)
        assertNotEquals(shownAiStep(latest, revisited)?.flashKey, shownAiStep(latest, RevisitedAiStep(earlier, latestStepId = 4))?.flashKey)
        assertEquals(ShownAiStep(earlier, revisited), shownAiStep(followed = null, revisited, newestChangeId = 4))
        assertEquals(latest, shownAiStep(latest, revisited, newestChangeId = 6)?.step)
    }

    @Test
    fun onlyTypesAndScenesCanBeGoneTo() {
        assertTrue(step(CommandTarget.BlockType("Paddle")).canBeShown())
        assertTrue(step(CommandTarget.Scene("main")).canBeShown())
        assertFalse(step(CommandTarget.Game).canBeShown())
        assertFalse(step(null).canBeShown())
    }

    @Test
    fun aStepDuringInputIsFollowedOnceTheUserIsIdle() = uiTest(width = 200, height = 100) {
        val following = Following(this)
        following.userActivity.onInput()
        following.show(step(CommandTarget.BlockType("Paddle")))
        assertEquals(emptyList(), following.followed, "the user is working, so the editor stays")
        assertEquals("Paddle", (following.uiState.pendingAiFollow?.target as? CommandTarget.BlockType)?.name)
        following.now = 2_000
        following.userActivity.onInput()
        mainClock.advanceTimeBy(2_900)
        assertEquals(emptyList(), following.followed, "another keystroke waits out three more seconds")
        following.now = 5_000
        mainClock.advanceTimeBy(200)
        assertEquals(listOf("Paddle"), following.followedNames())
        assertNull(following.uiState.pendingAiFollow)
    }

    @Test
    fun onlyTheNewestPendingStepIsFollowed() = uiTest(width = 200, height = 100) {
        val following = Following(this)
        following.userActivity.onInput()
        following.show(step(CommandTarget.BlockType("Paddle")))
        following.show(step(CommandTarget.Scene("main")).copy(id = 5))
        following.now = 3_000
        mainClock.advanceTimeBy(3_100)
        assertEquals(listOf("main"), following.followedNames())
        following.userActivity.onInput()
        following.show(step(CommandTarget.BlockType("Ball")).copy(id = 6))
        following.show(step(CommandTarget.Game).copy(id = 7))
        following.now = 6_000
        mainClock.advanceTimeBy(3_100)
        assertEquals(listOf("main"), following.followedNames(), "a later change the editor can't show drops the one waiting")
    }

    @Test
    fun goingThereFollowsTheWaitingStepAtOnce() = uiTest(width = 200, height = 100) {
        val following = Following(this)
        following.userActivity.onInput()
        following.show(step(CommandTarget.BlockType("Paddle")))
        following.userActivity.forget()
        mainClock.advanceTimeByFrame()
        assertEquals(listOf("Paddle"), following.followedNames())
    }

    @Test
    fun aStepWhileTheUserIsIdleIsFollowedAtOnce() = uiTest(width = 200, height = 100) {
        val following = Following(this)
        following.show(step(CommandTarget.BlockType("Paddle")))
        assertEquals(listOf("Paddle"), following.followedNames())
        assertNull(following.uiState.pendingAiFollow)
    }

    /**
     * [FollowingAiSteps] shown by [test] on a clock the test moves, with the user following the AI.
     */
    private class Following(private val test: ComposeUiTest) {
        var now = 0L
        val userActivity = UserActivity { now }
        val uiState = WorkspaceUiState(userActivity)
        val followed = mutableListOf<AiStep>()
        private var step by mutableStateOf<AiStep?>(null)

        init {
            test.mainClock.autoAdvance = false
            test.showing {
                CompositionLocalProvider(LocalAiActivitySettings provides AiActivitySettings.of(CreatorSettings(isFollowingAi = true), onFollowingChange = {})) {
                    FollowingAiSteps(followedAiStep = step, selection = WorkspaceSelection.None, uiState = uiState, isLeaveGuarded = { false }, onFollow = { followed += it })
                }
            }
            test.mainClock.advanceTimeByFrame()
        }

        fun followedNames() = followed.map { step -> (step.target as? CommandTarget.BlockType)?.name ?: (step.target as? CommandTarget.Scene)?.name }

        fun show(next: AiStep) {
            step = next
            test.mainClock.advanceTimeByFrame()
            test.mainClock.advanceTimeByFrame()
        }
    }
}
