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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.PageSummary
import com.pandulapeter.kubrikoCreator.context.ProjectDigest
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Game map, rendered offscreen as the center shows it.
 */
@OptIn(ExperimentalTestApi::class)
class GameMapViewTest {

    @Test
    fun theMapListsWhatIsWorthALookFirst() = uiTest(width = 1000, height = 600) {
        val opened = mutableListOf<String>()
        showing {
            GameMapView(
                digest = ProjectDigest(
                    projectName = "breakout",
                    actorTypes = listOf(ProjectDigest.Type("Ball", "", "the ball", null, listOf("speed"), listOf("When added to the Scene"))),
                    managerTypes = emptyList(),
                    scenes = listOf(ProjectDigest.Scene("level-1", null, mapOf("Ball" to 1))),
                    relations = emptyList(),
                ),
                onTypeSelected = { opened += it },
                onSceneSelected = { opened += it },
                findings = listOf(
                    HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Ball", "speed")),
                    HealthFinding(HealthFinding.Kind.TIMER_NEVER_STARTED, RelationSubject.Type("Ball"), "spawn"),
                    HealthFinding(HealthFinding.Kind.STATES_SWITCH_ENDLESSLY, RelationSubject.Type("Ball"), "resting, rolling"),
                ),
            )
        }
        onNodeWithText("Worth a look").assertExists()
        onNodeWithText("Ball: its states switch to each other as they start, which never ends (resting, rolling).", substring = true).assertExists()
        onNodeWithText("the Timer spawn never starts", substring = true).performClick()
        assertEquals(listOf("Ball"), opened)
        saveSnapshot("map-worth-a-look")
    }

    @Test
    fun theSameFindingTwiceIsTwoRows() = uiTest(width = 1000, height = 600) {
        val finding = HealthFinding(HealthFinding.Kind.TIMER_NEVER_STARTED, RelationSubject.Type("Ball"), "spawn")
        val digest = ProjectDigest(projectName = "breakout", actorTypes = emptyList(), managerTypes = emptyList(), scenes = emptyList(), relations = emptyList())
        showing { GameMapView(digest = digest, onTypeSelected = {}, onSceneSelected = {}, findings = listOf(finding, finding)) }
        onAllNodesWithText("the Timer spawn never starts", substring = true).assertCountEquals(2)
    }

    @Test
    fun theMapListsThePagesFirstAndAPageFindingOpensItsPage() = uiTest(width = 1000, height = 600) {
        val opened = mutableListOf<String>()
        showing {
            GameMapView(
                digest = ProjectDigest(projectName = "breakout", actorTypes = emptyList(), managerTypes = emptyList(), scenes = emptyList(), relations = emptyList()),
                onTypeSelected = {},
                onSceneSelected = {},
                findings = listOf(HealthFinding(HealthFinding.Kind.PAGE_IMAGE_MISSING, RelationSubject.Page("hero"), usage = "screenplay/hero-1.png")),
                pages = listOf(PageSummary("README", "Breakout", "Bounce the ball off the paddle."), PageSummary("hero", null, null)),
                onPageSelected = { opened += it },
            )
        }
        onNodeWithText("The screenplay").assertExists()
        onNodeWithText("README: Breakout").performClick()
        onNodeWithText("hero shows screenplay/hero-1.png, which is gone.").performClick()
        assertEquals(listOf("README", "hero"), opened)
        saveSnapshot("map-pages")
    }

    @Test
    fun aMissingFirstSceneOpensTheGameSettingsAndAnUnreachedSceneItsScene() = uiTest(width = 1000, height = 600) {
        val opened = mutableListOf<String>()
        showing {
            GameMapView(
                digest = ProjectDigest(projectName = "breakout", actorTypes = emptyList(), managerTypes = emptyList(), scenes = listOf(ProjectDigest.Scene("bonus", null, emptyMap())), relations = emptyList()),
                onTypeSelected = {},
                onSceneSelected = { opened += it },
                findings = listOf(
                    HealthFinding(HealthFinding.Kind.FIRST_SCENE_MISSING, RelationSubject.Scene("intro")),
                    HealthFinding(HealthFinding.Kind.UNREACHED_SCENE, RelationSubject.Scene("bonus"), "intro"),
                ),
                onGameSettingsSelected = { opened += "settings" },
            )
        }
        onNodeWithText("The game starts with intro, which doesn't exist. Choose another in Project settings.").performClick()
        onNodeWithText("bonus: nothing goes to it, and the game starts with intro.").performClick()
        assertEquals(listOf("settings", "bonus"), opened)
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
