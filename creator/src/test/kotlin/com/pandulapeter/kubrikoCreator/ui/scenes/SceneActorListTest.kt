/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SceneActorListTest {
    private val brick = SceneActorEntry("Brick", "{}", "b1")
    private val goldBrick = SceneActorEntry("GoldBrick", "{}", "x7")
    private val ball = SceneActorEntry("Ball", "{}", "brk2")

    @Test
    fun anEmptyFilterShowsEveryActorInOrder() = assertEquals(listOf(brick, goldBrick, ball), matchingSceneActors(listOf(brick, goldBrick, ball), " "))

    @Test
    fun theFilterMatchesTypesAndIdsInAnyCase() {
        assertEquals(listOf(brick, goldBrick), matchingSceneActors(listOf(brick, goldBrick, ball), "brick"))
        assertEquals(listOf(ball), matchingSceneActors(listOf(brick, goldBrick, ball), "BRK"))
        assertEquals(emptyList(), matchingSceneActors(listOf(brick, goldBrick, ball), "paddle"))
    }

    @Test
    fun theFilterMatchesNames() {
        val gate = SceneActorEntry("Brick", """{"actorName":"Gate"}""", "b2")
        assertEquals(listOf(gate), matchingSceneActors(listOf(brick, gate, ball), "gate"))
    }

    @Test
    fun aMarkerIsListedAsOneByItsName() = uiTest(width = 300, height = 300) {
        val markers = listOf(SceneActorEntry(SceneMarkerCode.NAME, """{"actorName":"exit"}""", "m1"), SceneActorEntry(SceneMarkerCode.NAME, "{}", "m2"))
        showing { SceneActorList(markers, uncreatedIds = emptySet(), selectedIds = emptyList(), onSelect = {}) }
        onNodeWithText("Marker: exit").assertExists()
        onNodeWithText("Marker").assertExists()
    }
}
