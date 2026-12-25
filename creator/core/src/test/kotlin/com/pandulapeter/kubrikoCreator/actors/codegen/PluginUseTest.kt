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
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.GamepadButtonChoice
import com.pandulapeter.kubrikoCreator.actors.Interactor
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.SteeringKeys
import com.pandulapeter.kubrikoCreator.project.KubrikoArtifact
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PluginUseTest {

    @Test
    fun eachUseNamesWhatNeedsThePluginOnce() {
        val ball = ActorTypeDefinition(
            name = "Ball",
            sprite = "drawable/ball.png",
            events = listOf(
                EventDefinition(EventType.COLLISION, otherActorType = "Paddle", blocks = listOf(BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav")))),
                EventDefinition(EventType.COLLISION, otherActorType = "Paddle", blocks = listOf(BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav")))),
                EventDefinition(EventType.COLLISION, otherActorType = "Deleted"),
            ),
        )
        val game = ManagerTypeDefinition(
            name = "Game",
            events = listOf(
                EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = listOf(BlockDefinition.StopMusic)),
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.KeyHeld(KeyChoice.A)), BlockDefinition.PlayMusic(MusicValue.Fixed("files/music/theme.mp3")), BlockDefinition.PlayMusic())),
            ),
        )
        assertEquals(
            listOf(
                PluginUse(KubrikoArtifact.COLLISION, PluginReason.COLLISION_EVENT, "Ball", "Paddle"),
                PluginUse(KubrikoArtifact.AUDIO_PLAYBACK, PluginReason.PLAYS_SOUND, "Ball", "files/sounds/hit.wav"),
                PluginUse(KubrikoArtifact.SPRITES, PluginReason.SPRITE, "Ball", "drawable/ball.png"),
                PluginUse(KubrikoArtifact.KEYBOARD_INPUT, PluginReason.KEY_EVENT, "Game", "Spacebar"),
                PluginUse(KubrikoArtifact.AUDIO_PLAYBACK, PluginReason.STOPS_MUSIC, "Game"),
                PluginUse(KubrikoArtifact.KEYBOARD_INPUT, PluginReason.KEY_HELD_CONDITION, "Game", "A"),
                PluginUse(KubrikoArtifact.AUDIO_PLAYBACK, PluginReason.PLAYS_MUSIC, "Game", "files/music/theme.mp3"),
                PluginUse(KubrikoArtifact.AUDIO_PLAYBACK, PluginReason.SCENE_MUSIC, "levels/1-1", "files/music/level.mp3"),
            ),
            PluginUse.of(listOf(ball, ActorTypeDefinition(name = "Paddle"), game), sceneMusic = mapOf("levels/1-1" to "files/music/level.mp3")),
        )
    }

    @Test
    fun aKeyHeldInsideACombinedConditionUsesTheKeyboard() {
        val nested = ConditionDefinition.Combined(listOf(ConditionDefinition.Toggle(), ConditionDefinition.Combined(listOf(ConditionDefinition.KeyHeld(KeyChoice.A)), isAll = false)))
        val game = ManagerTypeDefinition(name = "Game", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(nested), BlockDefinition.End))))
        assertEquals(listOf(PluginUse(KubrikoArtifact.KEYBOARD_INPUT, PluginReason.KEY_HELD_CONDITION, "Game", "A")), PluginUse.of(listOf(game)))
        assertTrue(PluginManagers.of(listOf(game)).usesKeyboard)
    }

    @Test
    fun aSolidActorTypeUsesTheCollisionPluginWithoutACollisionEvent() {
        val types = listOf(ActorTypeDefinition(name = "Wall", isSolid = true), ActorTypeDefinition(name = "Fence", parent = "Wall"), ActorTypeDefinition(name = "Smoke", parent = "Wall", isSolid = false))
        assertEquals(listOf("Wall", "Fence").map { PluginUse(KubrikoArtifact.COLLISION, PluginReason.SOLID, it) }, PluginUse.of(types))
        assertEquals(setOf("Wall", "Fence"), PluginManagers.of(types).collidableActorTypeNames)
        assertTrue(PluginManagers.of(types).usesSolids)
        assertFalse(PluginManagers.of(listOf(ActorTypeDefinition(name = "Wall", isSolid = false))).usesCollisions)
    }

    @Test
    fun aTypeThatGoesSomewhereUsesNavigationOnceIfAnActorOfItsFamilyIsSolid() {
        val walks = listOf(EventDefinition(EventType.ROUTINE, routine = "walk", blocks = listOf(MovingBlock.WalkTo(), MovingBlock.Patrol())))
        val walker = ActorTypeDefinition(name = "Walker", events = walks)
        assertEquals(emptyList(), PluginUse.of(listOf(walker, ActorTypeDefinition(name = "Wall"))))
        val types = listOf(walker, ActorTypeDefinition(name = "Guard", parent = "Walker", isSolid = true))
        assertEquals(
            listOf(PluginUse(KubrikoArtifact.NAVIGATION, PluginReason.GOES_AROUND, "Walker"), PluginUse(KubrikoArtifact.COLLISION, PluginReason.SOLID, "Guard")),
            PluginUse.of(types),
        )
        assertTrue(PluginManagers.of(types).usesNavigation)
        assertTrue("com.pandulapeter.kubriko.navigation.NavigationManager" in PluginManagers.of(types).managerNames)
        assertFalse(PluginManagers.of(listOf(ActorTypeDefinition(name = "Wall", isSolid = true))).usesNavigation)
    }

    @Test
    fun whatNeedsNoPluginIsntAUse() {
        val paddle = ActorTypeDefinition(
            name = "Paddle",
            sprite = "files/paddle.png",
            events = listOf(EventDefinition(EventType.KEY_PRESSED), EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.PlaySound()))),
        )
        assertEquals(emptyList(), PluginUse.of(listOf(paddle)))
    }

    @Test
    fun theActorTypeThatInteractsUsesTheKeyboardByItsKeyAndGamepadsByItsButton() {
        val player = ActorTypeDefinition(name = "Player", interacts = Interactor())
        assertEquals(listOf(PluginUse(KubrikoArtifact.KEYBOARD_INPUT, PluginReason.INTERACTS_BY_KEY, "Player", "E")), PluginUse.of(listOf(player)))
        val withButton = player.copy(interacts = Interactor(KeyChoice("Nope"), button = GamepadButtonChoice.SOUTH))
        assertEquals(listOf(PluginUse(KubrikoArtifact.GAMEPAD_INPUT, PluginReason.INTERACTS_BY_BUTTON, "Player", "SOUTH")), PluginUse.of(listOf(withButton)))
        assertEquals(true, PluginManagers.of(listOf(withButton)).usesGamepad)
        assertEquals(false, PluginManagers.of(listOf(player)).usesGamepad)
    }

    @Test
    fun movingWithKeysUsesTheKeyboardOnlyWhereItsCodeIsGenerated() {
        val hero = ActorTypeDefinition(
            name = "Hero",
            events = listOf(
                EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.MoveWithKeys())),
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.MoveWithKeys(), BlockDefinition.MoveWithKeys(keys = SteeringKeys.WASD))),
            ),
        )
        val game = ManagerTypeDefinition(name = "Game", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.MoveWithKeys()))))
        assertEquals(listOf(PluginUse(KubrikoArtifact.KEYBOARD_INPUT, PluginReason.MOVES_WITH_KEYS, "Hero")), PluginUse.of(listOf(hero, game)))
        assertEquals(emptyList(), PluginUse.of(listOf(hero.copy(events = hero.events.take(1)), game)))
    }

    @Test
    fun theIntegrationProjectUsesEveryPluginTheGeneratedCodeCanNeed() {
        assertEquals(
            setOf(KubrikoArtifact.AUDIO_PLAYBACK, KubrikoArtifact.COLLISION, KubrikoArtifact.GAMEPAD_INPUT, KubrikoArtifact.KEYBOARD_INPUT, KubrikoArtifact.NAVIGATION, KubrikoArtifact.PERSISTENCE, KubrikoArtifact.SPRITES),
            PluginUse.of(EveryBlockTypes.all).mapTo(HashSet()) { it.artifact },
        )
    }
}
