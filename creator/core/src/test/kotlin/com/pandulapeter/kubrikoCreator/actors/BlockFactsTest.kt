/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFamilies
import com.pandulapeter.kubrikoCreator.actors.codegen.NavigationCode
import com.pandulapeter.kubrikoCreator.actors.codegen.PluginUse
import com.pandulapeter.kubrikoCreator.actors.codegen.SolidCode
import com.pandulapeter.kubrikoCreator.project.KubrikoArtifact
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Holds every kind of Block to the facts about it that code asks with an `else` for the kinds it isn't true of, which nothing
 * else asks the author of a new kind: it fails here until the kind is in [facts] or in [without].
 */
class BlockFactsTest {

    private enum class Fact {
        /**
         * It moves the Actor whose Block it is, so a solid one is pushed out of what it overlaps.
         */
        MOVES,

        /**
         * It finds a way around the solid Actors.
         */
        GOES_AROUND,

        /**
         * It waits, so it works only in a routine.
         */
        TAKES_TIME,

        /**
         * It needs the keyboard input plugin, or the audio playback one.
         */
        USES_KEYBOARD,
        USES_AUDIO,
    }

    private val facts = mapOf(
        BlockKind.SET_VELOCITY to setOf(Fact.MOVES),
        BlockKind.ADD_TO_VELOCITY to setOf(Fact.MOVES),
        BlockKind.MOVE_IN_DIRECTION to setOf(Fact.MOVES),
        BlockKind.MOVE_WITH_KEYS to setOf(Fact.MOVES, Fact.USES_KEYBOARD),
        BlockKind.JUMP_TO to setOf(Fact.MOVES),
        BlockKind.MOVE_TOWARDS_NEAREST to setOf(Fact.MOVES),
        BlockKind.MOVE_TOWARDS_OTHER to setOf(Fact.MOVES),
        BlockKind.WALK_TO to setOf(Fact.MOVES, Fact.GOES_AROUND, Fact.TAKES_TIME),
        BlockKind.FOLLOW to setOf(Fact.MOVES, Fact.GOES_AROUND, Fact.TAKES_TIME),
        BlockKind.KEEP_AWAY to setOf(Fact.MOVES, Fact.TAKES_TIME),
        BlockKind.WANDER to setOf(Fact.MOVES, Fact.GOES_AROUND, Fact.TAKES_TIME),
        BlockKind.PATROL to setOf(Fact.MOVES, Fact.GOES_AROUND, Fact.TAKES_TIME),
        BlockKind.TURN_TOWARDS to setOf(Fact.TAKES_TIME),
        BlockKind.SLOW_TO_STOP to setOf(Fact.TAKES_TIME),
        BlockKind.WAIT to setOf(Fact.TAKES_TIME),
        BlockKind.WAIT_UNTIL to setOf(Fact.TAKES_TIME),
        BlockKind.REPEAT_FOREVER to setOf(Fact.TAKES_TIME),
        BlockKind.WAIT_FOR_EVENT to setOf(Fact.TAKES_TIME),
        BlockKind.GO_TO_BEAT to setOf(Fact.TAKES_TIME),
        BlockKind.END_STORY to setOf(Fact.TAKES_TIME),
        BlockKind.SAY to setOf(Fact.TAKES_TIME),
        BlockKind.CHOICE to setOf(Fact.TAKES_TIME),
        BlockKind.SECTION to setOf(Fact.TAKES_TIME),
        BlockKind.GO_TO_SECTION to setOf(Fact.TAKES_TIME),
        BlockKind.ANIMATE to setOf(Fact.MOVES),
        BlockKind.KOTLIN to setOf(Fact.MOVES),
        BlockKind.PLAY_SOUND to setOf(Fact.USES_AUDIO),
        BlockKind.PLAY_MUSIC to setOf(Fact.USES_AUDIO),
        BlockKind.STOP_MUSIC to setOf(Fact.USES_AUDIO),
    )

    /**
     * The kinds none of the facts are true of, those that only change a velocity another Block gave among them.
     */
    private val without = setOf(
        BlockKind.STOP, BlockKind.RUN_PARENT_EVENT, BlockKind.BOUNCE_OFF_EDGE, BlockKind.REMOVE_SELF, BlockKind.BOUNCE_OFF_OTHER, BlockKind.REMOVE_OTHER, BlockKind.SAVE_GAME, BlockKind.LOAD_GAME, BlockKind.START_NEW_GAME,
        BlockKind.SET_NUMBER, BlockKind.CHANGE_NUMBER, BlockKind.SET_TEXT, BlockKind.SET_TOGGLE, BlockKind.SET_COLOR_PROPERTY, BlockKind.CHANGE_NUMBER_LIST,
        BlockKind.CHANGE_TEXT_LIST, BlockKind.ADD_ACTOR, BlockKind.START_TIMER, BlockKind.STOP_TIMER, BlockKind.SWITCH_STATE, BlockKind.START_ROUTINE,
        BlockKind.OFFER_INTERACTION, BlockKind.STOP_ROUTINE, BlockKind.GO_TO_SCENE, BlockKind.RESTART_SCENE, BlockKind.PAUSE_GAME, BlockKind.FOLLOW_WITH_CAMERA,
        BlockKind.MOVE_CAMERA, BlockKind.SHAKE_CAMERA, BlockKind.ZOOM_CAMERA, BlockKind.SET_FRAME, BlockKind.SET_ANIMATION, BlockKind.SET_COLOR,
        BlockKind.SET_OPACITY, BlockKind.CHANGE_OPACITY, BlockKind.SET_SIZE, BlockKind.SET_SCALE, BlockKind.CHANGE_SCALE, BlockKind.IF, BlockKind.ELSE,
        BlockKind.REPEAT, BlockKind.WITH_ACTORS, BlockKind.END, BlockKind.CALL_BLOCK, BlockKind.SEND_EVENT, BlockKind.RESULT_NUMBER, BlockKind.RESULT_TEXT,
        BlockKind.RESULT_TOGGLE, BlockKind.NOTE, BlockKind.LOG, BlockKind.START_CONVERSATION, BlockKind.END_CONVERSATION, BlockKind.ADVANCE_CONVERSATION,
        BlockKind.HIGHLIGHT_CHOICE, BlockKind.SAY_ALOUD,
    )

    @Test
    fun everyKindOfBlockHasItsFacts() {
        assertEquals(BlockKind.entries.toSet(), facts.keys + without)
        assertEquals(emptySet(), facts.keys intersect without)
        BlockKind.entries.forEach { kind -> assertEquals(facts[kind].orEmpty(), factsOf(blockOf(kind)), kind.name) }
    }

    @Test
    fun blocksMovingTheOtherActorDontMoveTheirOwn() {
        val blocks = BlockKind.entries.filter { it.canActOnOther }.map { (it.createDefault() as ActingBlock).acting(onOther = true) }
        blocks.forEach { assertEquals(emptySet(), factsOf(it), "$it") }
    }

    /**
     * A Block of [kind] that does all it can: one naming a file, or animating where the Actor is.
     */
    private fun blockOf(kind: BlockKind) = when (kind) {
        BlockKind.PLAY_SOUND -> BlockDefinition.PlaySound(SoundValue.Fixed("files/hit.wav"))
        BlockKind.PLAY_MUSIC -> BlockDefinition.PlayMusic(MusicValue.Fixed("files/theme.mp3"))
        BlockKind.ANIMATE -> BlockDefinition.Animate(AnimatedValue.Position())
        else -> kind.createDefault()
    }

    private fun factsOf(block: BlockDefinition): Set<Fact> {
        val types = listOf(ActorTypeDefinition("Ball", events = listOf(EventDefinition(kindOfEventFor(block), blocks = listOf(block)))))
        val plugins = PluginUse.of(types).map { it.artifact }
        return buildSet {
            if (SolidCode.canMove("Ball", GeneratedFamilies(types, emptyList(), emptySet(), ActorTypeFamily(types)))) add(Fact.MOVES)
            if (NavigationCode.goesAround(block)) add(Fact.GOES_AROUND)
            if (block.takesTime(BlockScope.of(types.single(), types))) add(Fact.TAKES_TIME)
            if (KubrikoArtifact.KEYBOARD_INPUT in plugins) add(Fact.USES_KEYBOARD)
            if (KubrikoArtifact.AUDIO_PLAYBACK in plugins) add(Fact.USES_AUDIO)
        }
    }

    private fun kindOfEventFor(block: BlockDefinition) = BlockKind.of(block).let { kind ->
        EventType.entries.firstOrNull { it.isAvailableIn(BlockTypeKind.ACTOR) && kind.isAvailableIn(it, BlockTypeKind.ACTOR, hasOther = true) } ?: checkNotNull(kind.onlyIn)
    }
}
