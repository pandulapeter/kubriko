/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.ActingBlock
import com.pandulapeter.kubrikoCreator.actors.AnimatedValue
import com.pandulapeter.kubrikoCreator.actors.AnimationEasing
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationPartner
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.FULL_VOLUME
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ListChange
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.PauseAction
import com.pandulapeter.kubrikoCreator.actors.PropertyBlock
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.SteeringKeys
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.foundation.Phrase

/**
 * Words the Blocks of [scope]'s type, for [SentenceWriter].
 */
internal class BlockWording(
    private val scope: BlockScope,
    private val values: ValueWording,
    private val conditions: ConditionWording,
) {
    fun of(block: BlockDefinition): Phrase = when (block) {
        is ActingBlock -> acting(block).let { if (block.onOther) Phrase.Of(BlockPhrase.ON_OTHER, it) else it }
        is PropertyBlock -> property(block)
        is MovingBlock -> moving(block)
        is BlockDefinition.MoveWithKeys -> Phrase.Of(if (block.movesDiagonally) BlockPhrase.MOVE_WITH_KEYS_DIAGONALLY else BlockPhrase.MOVE_WITH_KEYS, Phrase.Of(block.keys.wording), values.of(block.speed))
        BlockDefinition.RunParentEvent -> Phrase.Of(BlockPhrase.RUN_PARENT_EVENT)
        BlockDefinition.BounceOffEdge -> Phrase.Of(BlockPhrase.BOUNCE_OFF_EDGE)
        BlockDefinition.RemoveSelf -> Phrase.Of(BlockPhrase.REMOVE_SELF)
        BlockDefinition.BounceOffOther -> Phrase.Of(BlockPhrase.BOUNCE_OFF_OTHER)
        BlockDefinition.RemoveOther -> Phrase.Of(BlockPhrase.REMOVE_OTHER)
        is BlockDefinition.AddActor -> values.withArguments(
            Phrase.Of(adding(block), values.of(block.actorType), values.of(block.x), values.of(block.y)),
            block.arguments,
        )
        is BlockDefinition.MoveTowardsNearest -> Phrase.Of(if (values.isMember(block.actorType)) BlockPhrase.MOVE_TOWARDS else BlockPhrase.MOVE_TOWARDS_NEAREST, values.of(block.actorType), values.of(block.speed))
        is BlockDefinition.MoveTowardsOther -> Phrase.Of(BlockPhrase.MOVE_TOWARDS_OTHER, values.of(block.speed))
        is TimeBlock.Wait -> Phrase.Of(BlockPhrase.WAIT, values.seconds(block.seconds))
        is TimeBlock.WaitUntil -> Phrase.Of(BlockPhrase.WAIT_UNTIL, conditions.of(block.condition))
        is TimeBlock.WaitForEvent -> Phrase.Of(BlockPhrase.WAIT_FOR_EVENT, values.named(block.event))
        is StoryBlock.GoToBeat -> Phrase.Of(BlockPhrase.GO_TO_BEAT, values.named(block.beat))
        StoryBlock.EndStory -> Phrase.Of(BlockPhrase.END_STORY)
        is BlockDefinition.StartTimer -> Phrase.Of(if (block.isRepeating) BlockPhrase.START_TIMER_REPEATING else BlockPhrase.START_TIMER, values.named(block.timer), values.seconds(block.seconds))
        is BlockDefinition.StopTimer -> Phrase.Of(BlockPhrase.STOP_TIMER, values.named(block.timer))
        is BlockDefinition.SwitchState -> block.minimumSeconds?.let { Phrase.Of(BlockPhrase.SWITCH_STATE_KEPT, values.named(block.state), values.seconds(it)) } ?: Phrase.Of(BlockPhrase.SWITCH_STATE, values.named(block.state))
        is RoutineBlock.StartRoutine -> Phrase.Of(if (block.restarts) BlockPhrase.START_ROUTINE_AGAIN else BlockPhrase.START_ROUTINE, values.named(block.routine))
        is RoutineBlock.StopRoutine -> Phrase.Of(BlockPhrase.STOP_ROUTINE, values.named(block.routine))
        is ConversationBlock -> conversation(block)
        is OfferInteraction -> Phrase.Of(BlockPhrase.OFFER_INTERACTION, values.of(block.prompt), values.units(block.reach))
        is BlockDefinition.GoToScene -> Phrase.Of(BlockPhrase.GO_TO_SCENE, values.of(block.scene))
        BlockDefinition.RestartScene -> Phrase.Of(BlockPhrase.RESTART_SCENE)
        SavingBlock.SaveGame -> Phrase.Of(BlockPhrase.SAVE_GAME)
        SavingBlock.LoadGame -> Phrase.Of(BlockPhrase.LOAD_GAME)
        is SavingBlock.StartNewGame -> Phrase.Of(BlockPhrase.START_NEW_GAME, values.of(block.scene))
        is BlockDefinition.PauseGame -> Phrase.Of(
            when (block.action) {
                PauseAction.PAUSE -> BlockPhrase.PAUSE_GAME
                PauseAction.RESUME -> BlockPhrase.RESUME_GAME
                PauseAction.TOGGLE -> BlockPhrase.PAUSE_OR_RESUME_GAME
            },
        )
        is BlockDefinition.PlaySound -> Phrase.Of(BlockPhrase.PLAY_SOUND, values.of(block.sound)).atVolume(block.volume)
        is BlockDefinition.PlayMusic -> Phrase.Of(if (block.isLooping) BlockPhrase.PLAY_MUSIC else BlockPhrase.PLAY_MUSIC_ONCE, values.of(block.music)).atVolume(block.volume)
        BlockDefinition.StopMusic -> Phrase.Of(BlockPhrase.STOP_MUSIC)
        CameraBlock.FollowWithCamera -> Phrase.Of(BlockPhrase.FOLLOW_WITH_CAMERA)
        is CameraBlock.MoveCamera -> Phrase.Of(BlockPhrase.MOVE_CAMERA, values.of(block.x), values.of(block.y))
        is CameraBlock.ShakeCamera -> Phrase.Of(BlockPhrase.SHAKE_CAMERA, values.units(block.strength), values.counted(block.durationInMilliseconds, ValuePhrase.ONE_MILLISECOND, ValuePhrase.MILLISECONDS))
        is CameraBlock.ZoomCamera -> Phrase.Of(BlockPhrase.ZOOM_CAMERA, values.of(block.zoom))
        is BlockDefinition.SetFrame -> Phrase.Of(BlockPhrase.SET_FRAME, values.of(block.frame))
        is BlockDefinition.SetAnimation -> Phrase.Of(if (block.isLooping) BlockPhrase.SET_ANIMATION else BlockPhrase.SET_ANIMATION_ONCE, values.of(block.speed))
        is BlockDefinition.Animate -> Phrase.Of(if (block.removesActor) BlockPhrase.ANIMATE_REMOVING else BlockPhrase.ANIMATE, animated(block.value), values.seconds(block.seconds), Phrase.Of(block.easing.wording))
        is BlockDefinition.If -> Phrase.Of(if (block.whenBecomesTrue) BlockPhrase.WHEN else BlockPhrase.IF, conditions.of(block.condition)).let { check ->
            block.checkedEvery?.let { Phrase.Of(BlockPhrase.CHECKED_EVERY, check, values.seconds(it)) } ?: check
        }
        BlockDefinition.Else -> Phrase.Of(BlockPhrase.ELSE)
        is BlockDefinition.Repeat -> Phrase.Of(BlockPhrase.REPEAT, values.counted(block.times, ValuePhrase.ONE_TIME, ValuePhrase.TIMES))
        TimeBlock.RepeatForever -> Phrase.Of(BlockPhrase.REPEAT_FOREVER)
        is BlockDefinition.WithActors -> when (block.which) {
            WhichActors.EVERY -> Phrase.Of(if (values.isMember(block.actorType)) BlockPhrase.WITH_MEMBER else BlockPhrase.WITH_EVERY, values.named(block.actorType))
            WhichActors.NEAREST -> Phrase.Of(BlockPhrase.WITH_NEAREST, values.named(block.actorType))
            WhichActors.RANDOM -> Phrase.Of(BlockPhrase.WITH_RANDOM, values.named(block.actorType))
            WhichActors.NAMED -> Phrase.Of(BlockPhrase.WITH_NAMED, values.named(block.actorType), block.name?.takeIf { it != TextValue.Fixed("") }?.let(values::of) ?: values.named(""))
        }
        BlockDefinition.End -> Phrase.Of(BlockPhrase.END)
        is BlockDefinition.CallBlock -> values.sentenceOf(block) ?: Phrase.Of(BlockPhrase.CALL, values.nameOf(block))
        is BlockDefinition.SendEvent -> values.withArguments(sending(block), block.arguments)
        is BlockDefinition.ResultNumber -> Phrase.Of(BlockPhrase.WORK_OUT, values.of(block.value))
        is BlockDefinition.ResultText -> Phrase.Of(BlockPhrase.WORK_OUT, values.of(block.value))
        is BlockDefinition.ResultToggle -> Phrase.Of(BlockPhrase.WORK_OUT, values.of(block.value))
        is NoteBlock -> Phrase.Of(BlockPhrase.NOTE, values.quoted(block.text))
        is BlockDefinition.Log -> Phrase.Of(BlockPhrase.LOG, values.quoted(block.message))
        is BlockDefinition.Kotlin -> Phrase.Of(BlockPhrase.KOTLIN, values.quoted(block.code))
    }

    private fun conversation(block: ConversationBlock): Phrase = when (block) {
        is ConversationBlock.Say -> block.speaker.let { speaker ->
            val name = when (speaker) {
                Speaker.Narrator -> Phrase.Of(BlockPhrase.NARRATOR)
                Speaker.Player -> Phrase.Of(BlockPhrase.PLAYER)
                Speaker.Other -> Phrase.Of(BlockPhrase.OTHER_SPEAKER)
                is Speaker.Member -> values.named(speaker.name)
            }
            block.seconds?.let { Phrase.Of(BlockPhrase.SAY_FOR, name, values.quoted(block.text), values.seconds(it)) } ?: Phrase.Of(BlockPhrase.SAY, name, values.quoted(block.text))
        }
        is ConversationBlock.Choice -> Phrase.Of(BlockPhrase.CHOICE, values.quoted(block.text))
        is ConversationBlock.Section -> Phrase.Of(BlockPhrase.SECTION, values.quoted(block.name))
        is ConversationBlock.GoToSection -> Phrase.Of(BlockPhrase.GO_TO_SECTION, values.quoted(block.name))
        is ConversationBlock.SayAloud -> Phrase.Of(BlockPhrase.SAY_ALOUD, values.quoted(block.text), values.seconds(block.seconds))
        is ConversationBlock.StartConversation -> Phrase.Of(
            when (block.with) {
                ConversationPartner.NONE -> BlockPhrase.START_CONVERSATION
                ConversationPartner.THIS -> BlockPhrase.START_CONVERSATION_WITH_THIS
                ConversationPartner.OTHER -> BlockPhrase.START_CONVERSATION_WITH_OTHER
            },
            values.named(block.conversation),
        )
        ConversationBlock.EndConversation -> Phrase.Of(BlockPhrase.END_CONVERSATION)
        ConversationBlock.AdvanceConversation -> Phrase.Of(BlockPhrase.ADVANCE_CONVERSATION)
        is ConversationBlock.HighlightChoice -> Phrase.Of(BlockPhrase.HIGHLIGHT_CHOICE, values.of(block.by))
    }

    private fun acting(block: ActingBlock): Phrase = when (block) {
        is BlockDefinition.SetVelocity -> Phrase.Of(BlockPhrase.SET_VELOCITY, values.of(block.x), values.of(block.y))
        is BlockDefinition.AddToVelocity -> Phrase.Of(BlockPhrase.ADD_TO_VELOCITY, values.of(block.x), values.of(block.y))
        is BlockDefinition.MoveInDirection -> Phrase.Of(BlockPhrase.MOVE_IN_DIRECTION, values.direction(block.direction), values.of(block.speed))
        is BlockDefinition.Stop -> Phrase.Of(BlockPhrase.STOP)
        is BlockDefinition.JumpTo -> Phrase.Of(BlockPhrase.JUMP_TO, values.of(block.x), values.of(block.y))
        is BlockDefinition.SetColor -> Phrase.Of(BlockPhrase.SET_COLOR, if (block.colors.isEmpty()) values.named("") else joined(block.colors.map(values::of), isAll = false))
        is BlockDefinition.SetOpacity -> Phrase.Of(BlockPhrase.SET_OPACITY, values.of(block.percent))
        is BlockDefinition.ChangeOpacity -> Phrase.Of(BlockPhrase.CHANGE_OPACITY, values.of(block.by))
        is BlockDefinition.SetSize -> Phrase.Of(BlockPhrase.SET_SIZE, values.of(block.width), values.of(block.height))
        is BlockDefinition.SetScale -> Phrase.Of(BlockPhrase.SET_SCALE, values.of(block.scale))
        is BlockDefinition.ChangeScale -> Phrase.Of(BlockPhrase.CHANGE_SCALE, values.of(block.by))
    }

    private fun property(block: PropertyBlock): Phrase {
        val property = values.named(block.property, block.manager)
        return when (block) {
            is BlockDefinition.SetNumber -> Phrase.Of(BlockPhrase.SET, property, values.of(block.value))
            is BlockDefinition.ChangeNumber -> Phrase.Of(BlockPhrase.CHANGE_NUMBER, property, values.of(block.by))
            is BlockDefinition.SetText -> Phrase.Of(BlockPhrase.SET, property, values.of(block.value))
            is BlockDefinition.SetToggle -> when (val value = block.value) {
                is ToggleValue.Fixed -> Phrase.Of(if (value.isOn) BlockPhrase.TURN_ON else BlockPhrase.TURN_OFF, property)
                is ToggleValue.Property -> Phrase.Of(BlockPhrase.TURN_AS, property, values.of(value))
            }
            is BlockDefinition.SetColorProperty -> Phrase.Of(BlockPhrase.SET, property, values.of(block.value))
            is ListBlock.ChangeNumberList -> listChange(block.change, property, values.of(block.value))
            is ListBlock.ChangeTextList -> listChange(block.change, property, values.of(block.value))
        }
    }

    private fun listChange(change: ListChange, list: Phrase, item: Phrase): Phrase = when (change) {
        ListChange.ADD -> Phrase.Of(BlockPhrase.LIST_ADD, item, list)
        ListChange.REMOVE -> Phrase.Of(BlockPhrase.LIST_REMOVE, item, list)
        ListChange.REMOVE_FIRST -> Phrase.Of(BlockPhrase.LIST_REMOVE_FIRST, list)
        ListChange.REMOVE_LAST -> Phrase.Of(BlockPhrase.LIST_REMOVE_LAST, list)
        ListChange.CLEAR -> Phrase.Of(BlockPhrase.LIST_CLEAR, list)
    }

    private fun moving(block: MovingBlock): Phrase = when (block) {
        is MovingBlock.WalkTo -> Phrase.Of(BlockPhrase.WALK_TO, values.of(block.place), values.of(block.speed))
        is MovingBlock.Follow -> Phrase.Of(BlockPhrase.FOLLOW, values.of(block.place), values.units(block.distance), values.of(block.speed))
        is MovingBlock.KeepAway -> Phrase.Of(BlockPhrase.KEEP_AWAY, values.of(block.place), values.units(block.distance), values.of(block.speed))
        is MovingBlock.Wander -> Phrase.Of(BlockPhrase.WANDER, values.of(block.place), values.units(block.distance), values.of(block.speed), values.seconds(block.pauseSeconds))
        is MovingBlock.TurnTowards -> Phrase.Of(BlockPhrase.TURN_TOWARDS, values.of(block.place), values.counted(block.speed, ValuePhrase.ONE_DEGREE, ValuePhrase.DEGREES))
        is MovingBlock.Patrol -> Phrase.Of(BlockPhrase.PATROL, if (block.places.isEmpty()) Phrase.Of(ValuePhrase.NO_PLACE) else joined(block.places.map(values::of), isAll = true), values.of(block.speed))
        is MovingBlock.SlowToStop -> Phrase.Of(BlockPhrase.SLOW_TO_STOP, values.units(block.speed))
    }

    private fun animated(value: AnimatedValue): Phrase = when (value) {
        is AnimatedValue.Scale -> Phrase.Of(ValuePhrase.SCALE, values.of(value.from), values.of(value.to))
        is AnimatedValue.Opacity -> Phrase.Of(ValuePhrase.OPACITY, values.of(value.from), values.of(value.to))
        is AnimatedValue.Color -> Phrase.Of(ValuePhrase.COLOR, values.of(value.from), values.of(value.to))
        is AnimatedValue.Position -> Phrase.Of(if (value.isRelative) ValuePhrase.POSITION_BY else ValuePhrase.POSITION_TO, values.of(value.x), values.of(value.y))
    }

    private fun sending(block: BlockDefinition.SendEvent): Phrase {
        val event = values.named(block.event)
        return when (block.to) {
            EventReceivers.EVERYONE -> Phrase.Of(BlockPhrase.SEND_TO_EVERYONE, event)
            EventReceivers.ACTORS_OF_TYPE -> Phrase.Of(if (values.isMember(block.actorType)) BlockPhrase.SEND_TO_MEMBER else BlockPhrase.SEND_TO_TYPE, event, values.named(block.actorType.orEmpty()))
            EventReceivers.OTHER -> Phrase.Of(BlockPhrase.SEND_TO_OTHER, event)
            EventReceivers.THIS -> Phrase.Of(BlockPhrase.SEND_TO_THIS, event)
        }
    }

    private fun adding(block: BlockDefinition.AddActor) = if (values.isMember(block.actorType)) {
        if (isFromThisActor(block)) BlockPhrase.ADD_MEMBER_RELATIVE else BlockPhrase.ADD_MEMBER
    } else {
        if (isFromThisActor(block)) BlockPhrase.ADD_ACTOR_RELATIVE else BlockPhrase.ADD_ACTOR
    }

    /**
     * A Manager type's Blocks place Actors in the Scene whatever the switch says, since it isn't in the Scene itself.
     */
    private fun isFromThisActor(block: BlockDefinition.AddActor) = block.isRelative && scope.kind == BlockTypeKind.ACTOR

    private fun Phrase.atVolume(volume: NumberValue) = if (volume == NumberValue.Fixed(FULL_VOLUME)) this else Phrase.Of(BlockPhrase.AT_VOLUME, this, values.of(volume))
}

internal val SteeringKeys.wording: ValuePhrase
    get() = when (this) {
        SteeringKeys.ARROWS -> ValuePhrase.ARROW_KEYS
        SteeringKeys.WASD -> ValuePhrase.WASD
        SteeringKeys.ARROWS_AND_WASD -> ValuePhrase.ARROW_KEYS_AND_WASD
    }

internal val AnimationEasing.wording: ValuePhrase
    get() = when (this) {
        AnimationEasing.LINEAR -> ValuePhrase.EVENLY
        AnimationEasing.EASE_IN -> ValuePhrase.STARTING_SLOWLY
        AnimationEasing.EASE_OUT -> ValuePhrase.ENDING_SLOWLY
        AnimationEasing.EASE_IN_OUT -> ValuePhrase.STARTING_AND_ENDING_SLOWLY
    }
