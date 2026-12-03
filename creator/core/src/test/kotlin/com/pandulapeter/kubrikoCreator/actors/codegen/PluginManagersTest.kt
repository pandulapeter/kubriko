/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PluginManagersTest {

    @Test
    fun theyFollowWhatEveryTypeUses() {
        val paddle = ActorTypeDefinition(name = "Paddle")
        val ball = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Paddle")))
        val brick = ActorTypeDefinition(name = "Brick", events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Deleted")))
        assertEquals(setOf("Ball", "Paddle"), PluginManagers.of(listOf(paddle, ball, brick)).collidableActorTypeNames)
        assertEquals(PluginManagers(), PluginManagers.of(listOf(paddle, brick)))
        val heldKey = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.KeyHeld())))
        assertTrue(PluginManagers.of(listOf(ManagerTypeDefinition(name = "Game", events = listOf(heldKey)))).usesKeyboard)
        assertTrue(PluginManagers.of(listOf(paddle.copy(events = listOf(EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.A))))).usesKeyboard)
        assertFalse(PluginManagers.of(listOf(paddle.copy(events = listOf(EventDefinition(EventType.KEY_PRESSED))))).usesKeyboard)
    }

    @Test
    fun audioIsUsedByTheBlocksThatPlayOrStopItAndByTheScenesThatHaveMusic() {
        val blocks = listOf(
            BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav")),
            BlockDefinition.PlaySound(),
            BlockDefinition.PlayMusic(MusicValue.Fixed("files/music/theme.mp3")),
            BlockDefinition.PlayMusic(),
        )
        val game = ManagerTypeDefinition(name = "Game", events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = blocks)))
        val audio = PluginManagers.of(listOf(game), sceneMusic = setOf("files/music/level.mp3"))
        assertTrue(audio.usesAudio)
        assertEquals(setOf("files/sounds/hit.wav"), audio.sounds)
        assertEquals(setOf("files/music/level.mp3", "files/music/theme.mp3"), audio.music)
        assertFalse(PluginManagers.of(listOf(game.copy(events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.PlaySound())))))).usesAudio)
        assertTrue(PluginManagers.of(listOf(game.copy(events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.StopMusic)))))).usesAudio)
        assertTrue(PluginManagers.of(emptyList(), sceneMusic = setOf("files/music/level.mp3")).usesAudio)
    }

    @Test
    fun spritesAreUsedByActorTypesDrawnAsOne() {
        assertTrue(PluginManagers.of(listOf(ActorTypeDefinition(name = "Ball", sprite = "drawable/ball.png"))).usesSprites)
        assertFalse(PluginManagers.of(listOf(ActorTypeDefinition(name = "Ball"))).usesSprites)
        assertFalse(PluginManagers.of(listOf(ActorTypeDefinition(name = "Ball", sprite = "files/ball.png"))).usesSprites)
    }

    @Test
    fun theSpritesAreEveryActorTypesSpriteOnceByAccessor() {
        val types = listOf(
            ActorTypeDefinition(name = "Ball", sprite = "drawable/ball-1.png"),
            ActorTypeDefinition(name = "Ghost", sprite = "drawable/ball-1.png"),
            ActorTypeDefinition(name = "Brick", sprite = "drawable/brick.png"),
            ActorTypeDefinition(name = "Paddle"),
        )
        assertEquals(setOf("ball_1", "brick"), PluginManagers.of(types).sprites)
    }

    @Test
    fun theGameHasTheManagersOfTheInputItsHandWrittenParentsHear() {
        val rider = KotlinParent("game.Rider", "Rider.kt", inputTraits = setOf("PointerInputAware", "GamepadInputAware"))
        val horse = ActorTypeDefinition("Horse", parent = "game.Rider")
        val managers = PluginManagers.of(listOf(horse), kotlinParents = listOf(rider))
        val gamepad = "com.pandulapeter.kubriko.gamepadInput.GamepadInputManager"
        assertEquals(listOf("com.pandulapeter.kubriko.pointerInput.PointerInputManager", gamepad), managers.managerNames)
        assertEquals(listOf(gamepad), managers.copy(createdByGame = setOf("PointerInputManager")).managerNames)
        assertEquals(listOf(gamepad), managers.copy(createdByGame = setOf("GamepadInputManager")).sceneEditorManagerNames, "The Scene editor doesn't run the game's own Kotlin.")
        assertEquals(emptyList(), PluginManagers.of(listOf(horse.copy(parent = null)), kotlinParents = listOf(rider)).managerNames)
    }
}
