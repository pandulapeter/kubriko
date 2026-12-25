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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SceneAddActorButtonTest {

    @Test
    fun blockBuiltTypesComeFirstThenThoseWrittenByHandWithoutManagerTypesOrTheSceneSettingsThenAMarker() {
        val registered = setOf("Wall", "Ball", "Spawner", "Clouds", "Game", SceneSettingsCodeGenerator.SETTINGS_NAME, SceneMarkerCode.NAME)
        assertEquals(listOf("Ball", "Wall", "Clouds", "Spawner", SceneMarkerCode.NAME), placeableActorTypesOf(registered, listOf(ActorTypeDefinition("Wall"), ActorTypeDefinition("Ball"), ActorTypeDefinition("Enemy", isOnlyParent = true)), setOf("Game"), hasMarkers = true))
        assertEquals(listOf("Ball", SceneMarkerCode.NAME), placeableActorTypesOf(emptySet(), listOf(ActorTypeDefinition("Ball")), emptySet(), hasMarkers = true))
        assertEquals(listOf("Spawner"), placeableActorTypesOf(setOf("Spawner"), emptyList(), emptySet(), hasMarkers = false), "A project without generated code has no Markers.")
    }

    @Test
    fun aMarkerIsOfferedByWhatItIsAndTheHintStaysWhileThereIsNoActorType() = uiTest(width = 480, height = 360) {
        val placed = mutableListOf<String>()
        showing { SceneAddActorButton(listOf(SceneMarkerCode.NAME), onPlace = { placed += it }) }
        onNodeWithContentDescription("Add an Actor").performClick()
        waitForIdle()
        saveSnapshot("scene-add-marker")
        onNodeWithText("no Actor types yet", substring = true).assertExists()
        onNodeWithText("Marker", substring = true).performClick()
        waitForIdle()
        assertEquals(listOf(SceneMarkerCode.NAME), placed)
    }

    @Test
    fun choosingATypePlacesAnActorOfIt() = uiTest(width = 480, height = 360) {
        val placed = mutableListOf<String>()
        showing { SceneAddActorButton(listOf("Ball", "Spawner"), onPlace = { placed += it }) }
        onNodeWithContentDescription("Add an Actor").performClick()
        waitForIdle()
        saveSnapshot("scene-add-actor")
        onNodeWithText("Spawner").performClick()
        waitForIdle()
        assertEquals(listOf("Spawner"), placed)
    }

    @Test
    fun aMemberOfTheCastIsOfferedUntilTheSceneHasIt() {
        val types = listOf(ActorTypeDefinition("Villager"), ActorTypeDefinition("Person", isOnlyParent = true))
        val cast = listOf(CastMemberDefinition("Smith", "Villager"), CastMemberDefinition("Baker", "Villager"), CastMemberDefinition("Nobody", "Person"), CastMemberDefinition("Ghost"))
        assertEquals(listOf("Baker", "Smith"), placeableMembersOf(cast, types, emptyList()))
        assertEquals(listOf("Baker"), placeableMembersOf(cast, types, listOf(SceneActorEntry("Villager", """{"castMember":"Smith"}""", "a"), SceneActorEntry("Villager", "{}", "b"))))
    }
}
