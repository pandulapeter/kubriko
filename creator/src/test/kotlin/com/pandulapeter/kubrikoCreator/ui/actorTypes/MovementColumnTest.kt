/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetMovement
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MovementColumnTest {

    @Test
    fun stayingInsideTheSceneIsSwitchedAndSaysWhatItMeans() = uiTest {
        var definition by mutableStateOf(ActorTypeDefinition(name = "Enemy"))
        val changes = mutableListOf<SetMovement.Input>()
        showing {
            MovementColumn(
                definition = definition,
                family = null,
                onChange = { changes += it },
            )
        }
        onNodeWithText("Moves on past the edges. When it leaves the Scene can remove it.").assertExists()
        onNode(isToggleable() and hasText("Stays inside the Scene")).performClick()
        assertEquals(listOf(SetMovement.Input("Enemy", staysInsideScene = true)), changes)
        definition = definition.copy(staysInsideScene = true)
        waitForIdle()
        onNodeWithText("Pushed back whenever it reaches past an edge.").assertExists()
        saveSnapshot("movement-stays-inside")
    }

    @Test
    fun beingSolidIsSwitchedAndTakenBackFromTheParent() = uiTest {
        var enemy by mutableStateOf(ActorTypeDefinition(name = "Enemy", parent = "Character"))
        val changes = mutableListOf<SetMovement.Input>()
        showing {
            MovementColumn(
                definition = enemy,
                family = ActorTypeFamily(listOf(ActorTypeDefinition(name = "Character", isSolid = true), enemy)),
                onChange = { changes += it },
            )
        }
        val switch = onNode(isToggleable() and hasText("Solid"))
        switch.assertIsOn()
        onNodeWithText("Stops at other solid Actors, or slides along them, and they do at it.").assertExists()
        onNodeWithContentDescription("Solid only if Character is").assertDoesNotExist()
        switch.performClick()
        enemy = enemy.copy(isSolid = false)
        waitForIdle()
        switch.assertIsOff()
        onNodeWithText("Passes through other Actors.").assertExists()
        onNodeWithContentDescription("Solid only if Character is").performClick()
        assertEquals(listOf(SetMovement.Input("Enemy", isSolid = false), SetMovement.Input("Enemy", inheritsSolid = true)), changes)
        saveSnapshot("movement-solid")
    }

    @Test
    fun sleepingFarOffScreenIsSwitchedAndTakenBackFromTheParent() = uiTest {
        var enemy by mutableStateOf(ActorTypeDefinition(name = "Enemy", parent = "Character"))
        val changes = mutableListOf<SetMovement.Input>()
        showing {
            MovementColumn(
                definition = enemy,
                family = ActorTypeFamily(listOf(ActorTypeDefinition(name = "Character", sleepsFarAway = true), enemy)),
                onChange = { changes += it },
            )
        }
        val switch = onNode(isToggleable() and hasText("Sleeps far off screen"))
        switch.assertIsOn()
        saveSnapshot("movement-sleeps")
        switch.performClick()
        enemy = enemy.copy(sleepsFarAway = false)
        waitForIdle()
        switch.assertIsOff()
        onNodeWithText("Goes on wherever it is. Let it sleep in large Scenes with many Actors.").assertExists()
        onNodeWithContentDescription("Sleep only if Character does").performClick()
        assertEquals(listOf(SetMovement.Input("Enemy", sleepsFarAway = false), SetMovement.Input("Enemy", inheritsSleeping = true)), changes)
    }

    @Test
    fun stayingWhenTheSceneChangesIsSwitchedAndTakenBackFromTheParent() = uiTest {
        var enemy by mutableStateOf(ActorTypeDefinition(name = "Enemy", parent = "Character"))
        val changes = mutableListOf<SetMovement.Input>()
        showing {
            MovementColumn(
                definition = enemy,
                family = ActorTypeFamily(listOf(ActorTypeDefinition(name = "Character", staysBetweenScenes = true), enemy)),
                onChange = { changes += it },
            )
        }
        val switch = onNode(isToggleable() and hasText("Stays when the Scene changes"))
        switch.assertIsOn()
        saveSnapshot("movement-stays-between-scenes")
        switch.performClick()
        enemy = enemy.copy(staysBetweenScenes = false)
        waitForIdle()
        switch.assertIsOff()
        onNodeWithText("Leaves with its Scene.").assertExists()
        onNodeWithContentDescription("Stay only if Character does").performClick()
        assertEquals(listOf(SetMovement.Input("Enemy", staysBetweenScenes = false), SetMovement.Input("Enemy", inheritsStaying = true)), changes)
    }
}
