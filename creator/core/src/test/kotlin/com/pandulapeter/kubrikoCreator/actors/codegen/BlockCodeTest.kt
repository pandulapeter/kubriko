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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AnimatedValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.ACTOR_LISTS
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.ACTOR_MANAGER
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.AUDIO
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.BOUNCE_OFF
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.CAMERA
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.COLOR_TWEEN
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.DIRECTION
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.KEYBOARD_INPUT_MANAGER
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.MOVEMENT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.NUMBER_TEXT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.OPACITY_TWEEN
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.POSITION_TWEEN
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.SCALE
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.SCALE_TWEEN
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.SCENES
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.SIZE
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.STATE_MANAGER
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.STEERING
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.TOUCHED_EDGES
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockNeed.VIEWPORT_MANAGER
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class BlockCodeTest {
    private val game = ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Number("score")))
    private val actorScope = BlockScope(
        typeName = "Ball",
        properties = listOf(PropertyDefinition.Number("speed")),
        actorTypeNames = listOf("Ball"),
        managerTypes = listOf(game),
    )

    private data class Expected(
        val needs: Set<BlockNeed> = emptySet(),
        val imports: Set<String> = emptySet(),
        val managers: Set<String> = emptySet(),
    )

    @Test
    fun everyBlockStatesWhatItsCodeNeeds() {
        val sceneOffset = "com.pandulapeter.kubriko.types.SceneOffset"
        val logger = "com.pandulapeter.kubriko.logger.Logger"
        val color = "androidx.compose.ui.graphics.Color"
        val defaults = mapOf(
            BlockKind.SET_VELOCITY to Expected(setOf(MOVEMENT), setOf(sceneOffset)),
            BlockKind.ADD_TO_VELOCITY to Expected(setOf(MOVEMENT), setOf(sceneOffset)),
            BlockKind.MOVE_IN_DIRECTION to Expected(setOf(MOVEMENT, DIRECTION)),
            BlockKind.MOVE_WITH_KEYS to Expected(setOf(MOVEMENT, KEYBOARD_INPUT_MANAGER, STEERING), setOf("androidx.compose.ui.input.key.Key")),
            BlockKind.STOP to Expected(setOf(MOVEMENT), setOf(sceneOffset)),
            BlockKind.RUN_PARENT_EVENT to Expected(),
            BlockKind.JUMP_TO to Expected(setOf(MOVEMENT), setOf(sceneOffset)),
            BlockKind.BOUNCE_OFF_EDGE to Expected(setOf(MOVEMENT, TOUCHED_EDGES), setOf(sceneOffset)),
            BlockKind.REMOVE_SELF to Expected(setOf(ACTOR_MANAGER)),
            BlockKind.BOUNCE_OFF_OTHER to Expected(setOf(MOVEMENT, BOUNCE_OFF)),
            BlockKind.REMOVE_OTHER to Expected(setOf(ACTOR_MANAGER)),
            BlockKind.SET_NUMBER to Expected(),
            BlockKind.CHANGE_NUMBER to Expected(),
            BlockKind.SET_TEXT to Expected(),
            BlockKind.SET_TOGGLE to Expected(),
            BlockKind.SET_COLOR_PROPERTY to Expected(imports = setOf(color)),
            BlockKind.CHANGE_NUMBER_LIST to Expected(),
            BlockKind.CHANGE_TEXT_LIST to Expected(),
            BlockKind.ADD_ACTOR to Expected(),
            BlockKind.MOVE_TOWARDS_NEAREST to Expected(),
            BlockKind.MOVE_TOWARDS_OTHER to Expected(setOf(MOVEMENT), setOf("com.pandulapeter.kubriko.helpers.extensions.normalized", sceneOffset)),
            BlockKind.WAIT to Expected(),
            BlockKind.WALK_TO to Expected(),
            BlockKind.FOLLOW to Expected(),
            BlockKind.KEEP_AWAY to Expected(),
            BlockKind.WANDER to Expected(),
            BlockKind.TURN_TOWARDS to Expected(),
            BlockKind.PATROL to Expected(),
            BlockKind.SLOW_TO_STOP to Expected(),
            BlockKind.WAIT_UNTIL to Expected(),
            BlockKind.REPEAT_FOREVER to Expected(),
            BlockKind.START_TIMER to Expected(),
            BlockKind.STOP_TIMER to Expected(),
            BlockKind.SWITCH_STATE to Expected(),
            BlockKind.START_ROUTINE to Expected(),
            BlockKind.OFFER_INTERACTION to Expected(),
            BlockKind.STOP_ROUTINE to Expected(),
            BlockKind.GO_TO_SCENE to Expected(),
            BlockKind.RESTART_SCENE to Expected(setOf(SCENES)),
            BlockKind.PAUSE_GAME to Expected(setOf(STATE_MANAGER)),
            BlockKind.SAVE_GAME to Expected(setOf(BlockNeed.PROGRESS)),
            BlockKind.LOAD_GAME to Expected(setOf(BlockNeed.PROGRESS)),
            BlockKind.START_NEW_GAME to Expected(),
            BlockKind.PLAY_SOUND to Expected(),
            BlockKind.PLAY_MUSIC to Expected(),
            BlockKind.STOP_MUSIC to Expected(setOf(AUDIO)),
            BlockKind.FOLLOW_WITH_CAMERA to Expected(setOf(SCENES, CAMERA)),
            BlockKind.MOVE_CAMERA to Expected(setOf(SCENES, CAMERA)),
            BlockKind.SHAKE_CAMERA to Expected(setOf(SCENES, CAMERA)),
            BlockKind.ZOOM_CAMERA to Expected(setOf(SCENES, CAMERA)),
            BlockKind.SET_FRAME to Expected(),
            BlockKind.SET_ANIMATION to Expected(),
            BlockKind.SET_COLOR to Expected(imports = setOf(color)),
            BlockKind.SET_OPACITY to Expected(),
            BlockKind.CHANGE_OPACITY to Expected(),
            BlockKind.SET_SIZE to Expected(setOf(SIZE)),
            BlockKind.SET_SCALE to Expected(setOf(SCALE)),
            BlockKind.CHANGE_SCALE to Expected(setOf(SCALE)),
            BlockKind.ANIMATE to Expected(setOf(MOVEMENT, ACTOR_MANAGER, SCALE_TWEEN)),
            BlockKind.IF to Expected(),
            BlockKind.ELSE to Expected(),
            BlockKind.REPEAT to Expected(),
            BlockKind.WITH_ACTORS to Expected(),
            BlockKind.END to Expected(),
            BlockKind.CALL_BLOCK to Expected(),
            BlockKind.SEND_EVENT to Expected(),
            BlockKind.RESULT_NUMBER to Expected(),
            BlockKind.RESULT_TEXT to Expected(),
            BlockKind.RESULT_TOGGLE to Expected(),
            BlockKind.NOTE to Expected(),
            BlockKind.WAIT_FOR_EVENT to Expected(),
            BlockKind.GO_TO_BEAT to Expected(),
            BlockKind.END_STORY to Expected(),
            BlockKind.SAY to Expected(),
            BlockKind.CHOICE to Expected(),
            BlockKind.SECTION to Expected(),
            BlockKind.GO_TO_SECTION to Expected(),
            BlockKind.SAY_ALOUD to Expected(needs = setOf(BlockNeed.CONVERSATIONS)),
            BlockKind.START_CONVERSATION to Expected(),
            BlockKind.END_CONVERSATION to Expected(),
            BlockKind.ADVANCE_CONVERSATION to Expected(),
            BlockKind.HIGHLIGHT_CHOICE to Expected(),
            BlockKind.LOG to Expected(imports = setOf(logger)),
            BlockKind.KOTLIN to Expected(),
        )
        assertEquals(BlockKind.entries.toSet(), defaults.keys)
        // What a conversation is made of, and what a beat goes on with, are steps of their own code (RoutineCode).
        defaults.filterKeys { it.onlyIn != EventType.CONVERSATION && it.onlyIn != EventType.BEAT }.forEach { (kind, expected) ->
            assertEquals(expected, codeOf(kind.createDefault(), kind.onlyIn ?: EventType.EVERY_FRAME, actorScope.copy(otherActor = OtherActor("Ball").takeIf { kind.needsOther })), kind.name)
        }
        val variants = listOf(
            BlockDefinition.BounceOffOther to Expected(),
            BlockDefinition.RemoveOther to Expected(),
            BlockDefinition.WithActors("Ball") to Expected(setOf(ACTOR_LISTS)),
            BlockDefinition.WithActors("Missing") to Expected(),
            BlockDefinition.PlaySound(SoundValue.Fixed("hit.wav")) to Expected(setOf(AUDIO)),
            BlockDefinition.PlayMusic(MusicValue.Fixed("level.mp3")) to Expected(setOf(AUDIO)),
            BlockDefinition.GoToScene("Level") to Expected(setOf(SCENES)),
            SavingBlock.StartNewGame(SceneValue.Fixed("Level")) to Expected(setOf(BlockNeed.PROGRESS)),
            BlockDefinition.If(ConditionDefinition.SavedGame()) to Expected(setOf(BlockNeed.PROGRESS)),
            BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball")) to Expected(setOf(ACTOR_MANAGER), setOf(sceneOffset)),
            BlockDefinition.AddActor(ActorTypeValue.Fixed("Missing")) to Expected(),
            BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Ball")) to Expected(setOf(MOVEMENT, ACTOR_LISTS), setOf("com.pandulapeter.kubriko.helpers.extensions.normalized", sceneOffset)),
            BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Missing")) to Expected(),
            BlockDefinition.SetNumber("speed", NumberValue.Fixed(1f)) to Expected(),
            BlockDefinition.SetNumber("score", NumberValue.Fixed(1f), manager = "Game") to Expected(managers = setOf("Game")),
            BlockDefinition.If(ConditionDefinition.Number("speed")) to Expected(),
            BlockDefinition.If(ConditionDefinition.Number("score", manager = "Game")) to Expected(managers = setOf("Game")),
            BlockDefinition.If(ConditionDefinition.Text("missing")) to Expected(),
            BlockDefinition.If(ConditionDefinition.Toggle("missing")) to Expected(),
            BlockDefinition.If(ConditionDefinition.KeyHeld()) to Expected(setOf(KEYBOARD_INPUT_MANAGER), setOf("androidx.compose.ui.input.key.Key")),
            BlockDefinition.If(ConditionDefinition.KeyHeld(KeyChoice("NoSuchKey"))) to Expected(),
            BlockDefinition.If(ConditionDefinition.Velocity()) to Expected(setOf(MOVEMENT)),
            BlockDefinition.If(ConditionDefinition.Chance()) to Expected(),
            BlockDefinition.If(ConditionDefinition.Chance(NumberValue.Property("score", manager = "Game"))) to Expected(managers = setOf("Game")),
            BlockDefinition.SetVelocity(x = NumberValue.Property("score", manager = "Game"), y = NumberValue.Random()) to Expected(setOf(MOVEMENT), setOf(sceneOffset), setOf("Game")),
            BlockDefinition.SetVelocity(x = NumberValue.Property("missing", manager = "Game")) to Expected(setOf(MOVEMENT), setOf(sceneOffset)),
            BlockDefinition.SetVelocity(x = NumberValue.Property("speed")) to Expected(setOf(MOVEMENT), setOf(sceneOffset)),
            BlockDefinition.StartTimer(seconds = NumberValue.Random()) to Expected(),
            BlockDefinition.Animate(AnimatedValue.Opacity()) to Expected(setOf(MOVEMENT, ACTOR_MANAGER, OPACITY_TWEEN)),
            BlockDefinition.Animate(AnimatedValue.Color()) to Expected(setOf(MOVEMENT, ACTOR_MANAGER, COLOR_TWEEN), setOf(color)),
            BlockDefinition.Animate(AnimatedValue.Position()) to Expected(setOf(MOVEMENT, ACTOR_MANAGER, POSITION_TWEEN), setOf(sceneOffset)),
            BlockDefinition.Animate(AnimatedValue.Position(x = NumberValue.Edge(SceneEdge.LEFT))) to Expected(setOf(MOVEMENT, ACTOR_MANAGER, POSITION_TWEEN, SCENES), setOf(sceneOffset)),
            BlockDefinition.Animate(seconds = NumberValue.Property("score", manager = "Game")) to Expected(setOf(MOVEMENT, ACTOR_MANAGER, SCALE_TWEEN), managers = setOf("Game")),
            BlockDefinition.If(ConditionDefinition.Paused()) to Expected(setOf(STATE_MANAGER)),
            BlockDefinition.If(ConditionDefinition.LostActor()) to Expected(setOf(BlockNeed.LOST_ACTOR)),
            BlockDefinition.Log("{speed}") to Expected(setOf(NUMBER_TEXT), setOf(logger)),
            BlockDefinition.Log("{Game.score}") to Expected(setOf(NUMBER_TEXT), setOf(logger), setOf("Game")),
            BlockDefinition.Kotlin("velocity = SceneOffset.Zero") to Expected(setOf(MOVEMENT, ACTOR_MANAGER, VIEWPORT_MANAGER), setOf(sceneOffset)),
            BlockDefinition.Kotlin("score = Random.nextInt(3)") to Expected(setOf(MOVEMENT, ACTOR_MANAGER, VIEWPORT_MANAGER), setOf(sceneOffset, "kotlin.random.Random")),
            BlockDefinition.Kotlin("import java.util.Random\nscore = Random().nextInt(3)") to Expected(setOf(MOVEMENT, ACTOR_MANAGER, VIEWPORT_MANAGER), setOf(sceneOffset, "java.util.Random")),
            BlockDefinition.Kotlin("val random = kotlin.random.Random.nextInt(3)") to Expected(setOf(MOVEMENT, ACTOR_MANAGER, VIEWPORT_MANAGER), setOf(sceneOffset)),
        )
        variants.forEach { (block, expected) -> assertEquals(expected, codeOf(block, EventType.EVERY_FRAME), block.toString()) }
    }

    @Test
    fun theAnimationBlocksPlayOnlyASpriteCutIntoFrames() {
        val animatedScope = actorScope.copy(isAnimated = true)
        assertEquals(
            BlockCode(listOf("setFrame(0)"), needs = setOf(BlockNeed.FRAME)),
            BlockCodeGenerator.blockCode(BlockDefinition.SetFrame(frame = NumberValue.Fixed(-3f)), EventType.EVERY_FRAME, animatedScope),
        )
        assertEquals(
            BlockCode(listOf("animationSpeed = 0f", "isAnimationLooping = false"), needs = setOf(BlockNeed.ANIMATION)),
            BlockCodeGenerator.blockCode(BlockDefinition.SetAnimation(speed = NumberValue.Fixed(0f), isLooping = false), EventType.EVERY_FRAME, animatedScope),
        )
        listOf(BlockDefinition.SetFrame(), BlockDefinition.SetAnimation()).forEach { block ->
            assertEquals(
                BlockCode(listOf("// This Block only works in an Actor type whose sprite is cut into frames.")),
                BlockCodeGenerator.blockCode(block, EventType.EVERY_FRAME, actorScope),
            )
        }
    }

    @Test
    fun aKotlinBlockNamingAbsoluteValueImportsItInEveryEvent() {
        val ball = ActorTypeDefinition(
            name = "Ball",
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("velocity = SceneOffset(velocity.x.raw.absoluteValue.sceneUnit, velocity.y)")))),
        )
        assertContains(ActorTypeCodeGenerator.generateActorType(ball, "com.example.game"), "import kotlin.math.absoluteValue\n")
    }

    @Test
    fun anImportOnlyKotlinBlockGeneratesNoStatements() {
        val code = BlockCodeGenerator.blockCode(BlockDefinition.Kotlin("import kotlin.math.sin"), EventType.EVERY_FRAME, actorScope)
        assertEquals(emptyList(), code.lines)
        assertEquals(setOf("kotlin.math.sin"), code.imports)
    }

    @Test
    fun aManagersActorOnlyBlocksNeedNothing() {
        val managerScope = BlockScope("Game", BlockTypeKind.MANAGER, game.properties, listOf("Ball"), listOf(game))
        listOf(BlockDefinition.BounceOffOther, BlockDefinition.RemoveSelf, BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Ball"))).forEach { block ->
            assertEquals(BlockCode(listOf("// This Block only works in an Actor type.")), BlockCodeGenerator.blockCode(block, EventType.EVERY_FRAME, managerScope), block.toString())
        }
    }

    private fun codeOf(block: BlockDefinition, eventType: EventType, scope: BlockScope = actorScope) = BlockCodeGenerator.blockCode(block, eventType, scope).let { Expected(it.needs, it.imports, it.managers) }
}
