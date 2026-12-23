/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.gameMap

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.PageSummary
import com.pandulapeter.kubrikoCreator.context.ProjectDigest
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Game map, rendered offscreen as the center shows it.
 */
@OptIn(ExperimentalTestApi::class)
class GameMapViewTest {

    private val endlessStates = HealthFinding(HealthFinding.Kind.STATES_SWITCH_ENDLESSLY, RelationSubject.Type("Ball"), "resting, rolling")
    private val idleTimer = HealthFinding(HealthFinding.Kind.TIMER_NEVER_STARTED, RelationSubject.Type("Ball"), "spawn")
    private val emptyDigest = ProjectDigest(projectName = "breakout", actorTypes = emptyList(), managerTypes = emptyList(), scenes = emptyList(), relations = emptyList())

    @Test
    fun theMapListsWhatIsWrongThenWhatIsWorthALookFirstEachLeadingToItsPlace() = uiTest(width = 1000, height = 700) {
        val opened = mutableListOf<Any>()
        showing {
            GameMapView(
                digest = ProjectDigest(
                    projectName = "breakout",
                    actorTypes = listOf(ProjectDigest.Type("Ball", "", "the ball", null, listOf("speed"), listOf("When added to the Scene"))),
                    managerTypes = emptyList(),
                    scenes = listOf(ProjectDigest.Scene("level-1", null, mapOf("Ball" to 1))),
                    relations = emptyList(),
                ),
                onTypeSelected = {},
                onSceneSelected = {},
                findings = listOf(HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Ball", "speed")), idleTimer, endlessStates),
                onFindingSelected = { opened += it },
                onFindingOwnerSelected = { opened += it },
            )
        }
        onNodeWithText("Problems").assertExists()
        onNodeWithText("Worth a look").assertExists()
        onNodeWithText("Its states switch to each other as they start, which never ends (resting, rolling).", substring = true).performClick()
        onNodeWithText("The Timer spawn never starts", substring = true).performClick()
        onAllNodesWithText("Ball")[0].performClick()
        assertEquals(listOf<Any>(endlessStates, idleTimer, HealthFindingPlace.Type("Ball")), opened)
        saveSnapshot("map-worth-a-look")
    }

    @Test
    fun theSameFindingTwiceIsTwoRows() = uiTest(width = 1000, height = 600) {
        showing { GameMapView(digest = emptyDigest, onTypeSelected = {}, onSceneSelected = {}, findings = listOf(idleTimer, idleTimer)) }
        onAllNodesWithText("The Timer spawn never starts", substring = true).assertCountEquals(2)
    }

    @Test
    fun partsNamedAfterEachOthersPlacesAreAllListed() = uiTest(width = 1000, height = 900) {
        val levels = listOf("levels", "levels/0", "levels/more")
        val kinds = listOf(HealthFinding.Kind.UNREACHED_SCENE, HealthFinding.Kind.UNMENTIONED)
        val findings = levels.flatMap { level -> kinds.flatMap { kind -> List(3) { HealthFinding(kind, RelationSubject.Scene(level), "intro") } } }
        showing { GameMapView(digest = emptyDigest, onTypeSelected = {}, onSceneSelected = {}, findings = findings) }
        onAllNodesWithText("Nothing goes to it, and the game starts with intro.").assertCountEquals(levels.size * 3)
        onAllNodesWithText("Show 3 more").assertCountEquals(levels.size)
    }

    @Test
    fun manyHintsShowTheFirstFewPartsAndEveryProblem() = uiTest(width = 1000, height = 900) {
        val unused = (10..59).map { HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Extra$it")) }
        showing { GameMapView(digest = emptyDigest, onTypeSelected = {}, onSceneSelected = {}, findings = unused + endlessStates) }
        onNodeWithText("Its states switch", substring = true).assertExists()
        onNodeWithText("Extra15").assertExists()
        onNodeWithText("Extra16").assertDoesNotExist()
        saveSnapshot("game-map-many-findings")
        onNodeWithText("Show all 50").performClick()
        onNodeWithText("Extra16").assertExists()
        onNode(hasScrollToKeyAction()).performScrollToKey("hints/all")
        onNodeWithText("Show fewer").performClick()
        onNodeWithText("Show all 50").assertExists()
    }

    @Test
    fun aPartWithManyFindingsShowsTheFirstFewUntilAsked() = uiTest(width = 1000, height = 700) {
        val unread = listOf("speed", "lives", "combo", "bonus", "level").map { HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Game", it)) }
        showing { GameMapView(digest = emptyDigest, onTypeSelected = {}, onSceneSelected = {}, findings = unread) }
        onNodeWithText("Nothing reads the Property combo.").assertExists()
        onNodeWithText("Nothing reads the Property bonus.").assertDoesNotExist()
        onNodeWithText("Show 2 more").performClick()
        onNodeWithText("Nothing reads the Property level.").assertExists()
        onNodeWithText("Show fewer").performClick()
        onNodeWithText("Nothing reads the Property level.").assertDoesNotExist()
    }

    @Test
    fun theMapListsThePagesFirstAndAPageFindingOpensItsPage() = uiTest(width = 1000, height = 600) {
        val opened = mutableListOf<Any>()
        val missingImage = HealthFinding(HealthFinding.Kind.PAGE_IMAGE_MISSING, RelationSubject.Page("hero"), usage = "screenplay/hero-1.png")
        showing {
            GameMapView(
                digest = emptyDigest,
                onTypeSelected = {},
                onSceneSelected = {},
                findings = listOf(missingImage),
                pages = listOf(PageSummary("README", "Breakout", "Bounce the ball off the paddle."), PageSummary("hero", null, null)),
                onPageSelected = { opened += it },
                onFindingSelected = { opened += it },
            )
        }
        onNodeWithText("The screenplay").assertExists()
        onNodeWithText("README: Breakout").performClick()
        onNodeWithText("Shows screenplay/hero-1.png, which is gone.").performClick()
        assertEquals(listOf("README", missingImage), opened)
        saveSnapshot("map-pages")
    }

    @Test
    fun aMissingFirstSceneIsAProblemOfTheGameAndAnUnreachedSceneAHintOfTheScene() = uiTest(width = 1000, height = 600) {
        val opened = mutableListOf<HealthFindingPlace>()
        showing {
            GameMapView(
                digest = ProjectDigest(projectName = "breakout", actorTypes = emptyList(), managerTypes = emptyList(), scenes = listOf(ProjectDigest.Scene("bonus", null, emptyMap())), relations = emptyList()),
                onTypeSelected = {},
                onSceneSelected = {},
                findings = listOf(
                    HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("intro")),
                    HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("bonus"), "intro"),
                ),
                onFindingOwnerSelected = { opened += it },
            )
        }
        onNodeWithText("The game starts with intro, which doesn't exist. Choose another in Project settings.").assertExists()
        onNodeWithText("Nothing goes to it, and the game starts with intro.").assertExists()
        onNodeWithText("Game").performClick()
        onAllNodesWithText("bonus")[0].performClick()
        assertEquals(listOf(HealthFindingPlace.GameSettings, HealthFindingPlace.Scene("bonus")), opened)
        saveSnapshot("map-first-scene")
    }

    @Test
    fun theHintSpeaksOfTheAiOnlyWithAiFeaturesOn() = uiTest(width = 320, height = 600) {
        var isAiEnabled by mutableStateOf(true)
        showing {
            CompositionLocalProvider(LocalIsAiEnabled provides isAiEnabled) {
                GameMapView(digest = null, onTypeSelected = {}, onSceneSelected = {})
            }
        }
        onNodeWithText("Game map").assertExists()
        onNodeWithText("The whole game at a glance", substring = true).assertExists()
        onNodeWithText("the AI", substring = true).assertExists()
        isAiEnabled = false
        onNodeWithText("The whole game at a glance", substring = true).assertExists()
        onNodeWithText("the AI", substring = true).assertDoesNotExist()
        saveSnapshot("map-narrow")
    }
}
