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
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutinePlacement
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.project.KubrikoArtifact
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeneratedCodeTest {

    @Test
    fun aBlockIsGeneratedExactlyWhereItsCodeIsntAComment() = BlockTypeKind.entries.forEach { kind ->
        val scope = BlockScope("Type", kind, otherActor = OtherActor())
        BlockKind.entries.forEach { blockKind ->
            // A routine generates the Blocks that take time itself (RoutineCode), around the code of the others, and a conversation and a beat what they are made of.
            EventType.entries.filterNot { it.isRoutine && (blockKind.routines == RoutinePlacement.ONLY_IN_ROUTINES || blockKind.onlyIn == EventType.CONVERSATION || blockKind.onlyIn == EventType.BEAT) }.forEach { eventType ->
                val block = blockKind.createDefault()
                val lines = BlockCodeGenerator.blockCode(block, eventType, scope).lines
                val isLeftOut = lines == listOf("// This Block only works in an Actor type.") || blockKind.misplacedComment?.let { lines == listOf(it) || lines == listOf(it, "run {") } == true
                assertEquals(!isLeftOut, GeneratedCode.isGenerated(block, eventType, kind), "$blockKind in $eventType of a $kind")
            }
        }
    }

    @Test
    fun anEventIsGeneratedOnlyInTheTypesThatHaveItAndWithWhatItNamesExisting() {
        val actorTypes = listOf("Ball")
        fun actor(event: EventDefinition) = GeneratedCode.isGenerated(event, BlockTypeKind.ACTOR, actorTypes, listOf("idle"))
        fun manager(event: EventDefinition) = GeneratedCode.isGenerated(event, BlockTypeKind.MANAGER, actorTypes, listOf("idle"))
        assertTrue(actor(EventDefinition(EventType.COLLISION, otherActorType = "Ball")))
        assertFalse(actor(EventDefinition(EventType.COLLISION, otherActorType = "Deleted")))
        assertFalse(manager(EventDefinition(EventType.COLLISION, otherActorType = "Ball")))
        assertFalse(actor(EventDefinition(EventType.GAME_STARTED)))
        assertTrue(manager(EventDefinition(EventType.GAME_STARTED)))
        assertFalse(manager(EventDefinition(EventType.ADDED_TO_SCENE)))
        assertTrue(actor(EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE)))
        assertFalse(actor(EventDefinition(EventType.KEY_PRESSED, key = KeyChoice("NoSuchKey"))))
        assertFalse(manager(EventDefinition(EventType.TIMER_FINISHED, timer = "not a name")))
        assertTrue(actor(EventDefinition(EventType.STATE_STARTED, state = "idle")))
        assertFalse(actor(EventDefinition(EventType.STATE_ENDED)))
        assertFalse(actor(EventDefinition(EventType.STATE_ENDED, state = "missing")))
        assertFalse(manager(EventDefinition(EventType.STATE_STARTED, state = "idle")))
        assertTrue(actor(EventDefinition(EventType.EVERY_FRAME, state = "idle")))
        assertFalse(actor(EventDefinition(EventType.EVERY_FRAME, state = "missing")))
        assertFalse(manager(EventDefinition(EventType.EVERY_FRAME, state = "idle")))
        // A state where an Event can't be limited to one is ignored, as a file edited by hand may have it.
        assertTrue(actor(EventDefinition(EventType.ADDED_TO_SCENE, state = "missing")))
        assertTrue(manager(EventDefinition(EventType.EVERY_FRAME)))
        // What stands in for the conversations is a Manager type.
        assertTrue(manager(EventDefinition(EventType.CONVERSATION, name = "Greeting")))
        assertFalse(actor(EventDefinition(EventType.CONVERSATION, name = "Greeting")))
    }

    @Test
    fun aParameterMayHideTheNameOfAnActorAndWhateverItsKindOfTypeDoesntUse() {
        fun isGenerated(parameter: String, kind: BlockTypeKind) = GeneratedCode.isCustomBlockGenerated("greet", listOf(PropertyDefinition.Text(parameter)), kind)
        BlockTypeKind.entries.forEach { kind -> assertTrue(isGenerated("actorName", kind)) }
        assertTrue(GeneratedCode.isCustomEventGenerated(CustomEventDefinition("Greet", parameters = listOf(PropertyDefinition.Text("actorName")))))
        assertTrue(isGenerated("look", BlockTypeKind.MANAGER))
        assertFalse(isGenerated("look", BlockTypeKind.ACTOR))
    }

    @Test
    fun whatIsLeftOutOfTheCodeNeedsNoPlugin() {
        val sound = BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav"))
        val ball = ActorTypeDefinition(
            name = "Ball",
            events = listOf(
                EventDefinition(EventType.COLLISION, otherActorType = "Deleted", blocks = listOf(sound)),
                EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.MoveWithKeys(), sound)),
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.KeyHeld(KeyChoice("NoSuchKey"))))),
            ),
        )
        val game = ManagerTypeDefinition(name = "Game", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.MoveWithKeys()))))
        assertEquals(emptyList(), PluginUse.of(listOf(ball, game)))
        assertEquals(PluginManagers(), PluginManagers.of(listOf(ball, game)))
        val playing = PluginManagers.of(listOf(ball.copy(events = ball.events + EventDefinition(EventType.EVERY_FRAME, blocks = listOf(sound)))))
        assertEquals(setOf("files/sounds/hit.wav"), playing.sounds)
        assertTrue(playing.usesAudio)
        assertEquals(setOf(KubrikoArtifact.AUDIO_PLAYBACK), PluginUse.of(listOf(ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(sound)))))).mapTo(HashSet()) { it.artifact })
    }
}
