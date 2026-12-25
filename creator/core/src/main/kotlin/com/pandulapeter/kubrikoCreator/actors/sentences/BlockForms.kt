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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AnimatedValue
import com.pandulapeter.kubrikoCreator.actors.AnimationEasing
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ColorValue
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ListChange
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.PauseAction
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.SteeringKeys
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.actors.acting

/**
 * Reads Blocks, as [BlockWording] words them. While a line is typed, what it doesn't say yet is as a new Block has it.
 */
internal class BlockForms(
    private val scope: BlockScope,
    private val values: ValueForms,
    private val conditions: ConditionForms,
) {
    private val number = values.number
    private val typeName = values.typeName or ""
    private val typeOrMember = anyOf(values.typeName, values.castName) or ""
    private val member = values.castName or ""
    private val aMember = values.castName.map { ActorTypeValue.Fixed(it) } or ActorTypeValue.Fixed("")
    private val anActorType = values.actorType or ActorTypeValue.Fixed("")

    val block: SentenceRule<BlockDefinition> = anyOf(actingBlocks(), anyOf(properties()), anyOf(movements()), anyOf(actors()), anyOf(time()), anyOf(game()), anyOf(looks()), anyOf(flow()), anyOf(words()), values.callBlock, StoryForms(scope).blocks, ConversationForms(scope, values).blocks)

    private fun fixed(value: Float): NumberValue = NumberValue.Fixed(value)

    private infix fun SentenceRule<NumberValue>.or(default: Float) = this or fixed(default)

    /**
     * A Manager type has only those that act on the other Actor, which one typing a line needn't say.
     */
    private fun actingBlocks(): SentenceRule<BlockDefinition> {
        val acting = anyOf(acting())
        return anyOf(
            acting.map { it as BlockDefinition },
            values.aboutOther(form(BlockPhrase.ON_OTHER, acting or null) { it?.acting(onOther = true) as BlockDefinition? }),
            if (scope.kind == BlockTypeKind.MANAGER) values.aboutOther(acting.map { it.acting(onOther = true) as BlockDefinition }.whileTyping(cost = 0)) else anyOf(),
        )
    }

    private fun acting(): List<SentenceRule<ActingBlock>> = listOf(
        form(BlockPhrase.SET_VELOCITY, number or 0f, number or 0f) { x, y -> BlockDefinition.SetVelocity(x, y) },
        form(BlockPhrase.ADD_TO_VELOCITY, number or 0f, number or 0f) { x, y -> BlockDefinition.AddToVelocity(x, y) },
        form(BlockPhrase.MOVE_IN_DIRECTION, values.direction or 0f, number or 200f) { direction, speed -> BlockDefinition.MoveInDirection(direction, speed) },
        form(BlockPhrase.STOP) { BlockDefinition.Stop() },
        form(BlockPhrase.JUMP_TO, number or 0f, number or 0f) { x, y -> BlockDefinition.JumpTo(x, y) },
        form(BlockPhrase.SET_COLOR, colors() or listOf(ColorValue.Fixed(BlockDefinition.SetColor.DEFAULT_COLOR))) { BlockDefinition.SetColor(it) },
        form(BlockPhrase.SET_OPACITY, number or 50f) { BlockDefinition.SetOpacity(it) },
        form(BlockPhrase.CHANGE_OPACITY, number or -10f) { BlockDefinition.ChangeOpacity(it) },
        BlockDefinition.SetSize().let { new -> form(BlockPhrase.SET_SIZE, number or new.width, number or new.height) { width, height -> BlockDefinition.SetSize(width, height) } },
        form(BlockPhrase.SET_SCALE, number or 2f) { BlockDefinition.SetScale(it) },
        form(BlockPhrase.CHANGE_SCALE, number or 0.1f) { BlockDefinition.ChangeScale(it) },
    )

    private fun colors(): SentenceRule<List<ColorValue>> = ListRule(values.color, isAll = false, minimum = 1).map { colors -> if (colors == listOf(ColorValue.Property(""))) emptyList() else colors }

    private fun properties(): List<SentenceRule<BlockDefinition>> {
        fun slot(vararg kinds: PropertyKind) = values.property(*kinds) or values.defaultProperty(*kinds)
        val number = slot(PropertyKind.NUMBER)
        val toggle = slot(PropertyKind.TOGGLE)
        val numbers = slot(PropertyKind.NUMBER_LIST)
        val texts = slot(PropertyKind.TEXT_LIST)
        val aText: SentenceSlot<TextValue> = values.text or TextValue.Fixed("")
        val set = listOf(BlockPhrase.SET.english, "%1\$s = %2\$s").flatMap { text ->
            listOf<SentenceRule<BlockDefinition>>(
                form(text, number, values.number or 0f) { of, value -> BlockDefinition.SetNumber(of.name, value, of.owner) },
                form(text, slot(PropertyKind.TEXT), aText) { of, value -> BlockDefinition.SetText(of.name, value, of.owner) },
                form(text, toggle, values.toggle or ToggleValue.Fixed(true)) { of, value -> BlockDefinition.SetToggle(of.name, value, of.owner) },
                form(text, slot(PropertyKind.COLOR), values.color or ColorValue.Fixed(0xFFFFFFFF)) { of, value -> BlockDefinition.SetColorProperty(of.name, value, of.owner) },
            )
        }
        return set + listOf(
            form(BlockPhrase.CHANGE_NUMBER, number, values.number or 1f) { of, by -> BlockDefinition.ChangeNumber(of.name, by, of.owner) },
            form("%1\$s += %2\$s", number, values.number or 1f) { of, by -> BlockDefinition.ChangeNumber(of.name, by, of.owner) },
            form(BlockPhrase.TURN_ON, toggle) { BlockDefinition.SetToggle(it.name, ToggleValue.Fixed(true), it.owner) },
            form(BlockPhrase.TURN_OFF, toggle) { BlockDefinition.SetToggle(it.name, ToggleValue.Fixed(false), it.owner) },
            form(BlockPhrase.TURN_AS, toggle, toggle) { of, value -> BlockDefinition.SetToggle(of.name, ToggleValue.Property(value.name, value.owner), of.owner) },
            form(BlockPhrase.LIST_ADD, values.number or 0f, numbers) { value, of -> ListBlock.ChangeNumberList(of.name, ListChange.ADD, value, of.owner) },
            form(BlockPhrase.LIST_REMOVE, values.number or 0f, numbers) { value, of -> ListBlock.ChangeNumberList(of.name, ListChange.REMOVE, value, of.owner) },
            form(BlockPhrase.LIST_ADD, aText, texts) { value, of -> ListBlock.ChangeTextList(of.name, ListChange.ADD, value, of.owner) },
            form(BlockPhrase.LIST_REMOVE, aText, texts) { value, of -> ListBlock.ChangeTextList(of.name, ListChange.REMOVE, value, of.owner) },
        ) + mapOf(BlockPhrase.LIST_REMOVE_FIRST to ListChange.REMOVE_FIRST, BlockPhrase.LIST_REMOVE_LAST to ListChange.REMOVE_LAST, BlockPhrase.LIST_CLEAR to ListChange.CLEAR).flatMap { (text, change) ->
            listOf(
                form(text, numbers) { ListBlock.ChangeNumberList(it.name, change, manager = it.owner) },
                form(text, texts) { ListBlock.ChangeTextList(it.name, change, manager = it.owner) },
            )
        }
    }

    private fun movements(): List<SentenceRule<BlockDefinition>> {
        val keys = anyOf(SteeringKeys.entries.map { choice -> form(choice.wording) { choice } }) or SteeringKeys.ARROWS
        val nearest: SentenceSlot<PlaceValue> = values.place or PlaceValue.Nearest()
        return listOf(
            form(BlockPhrase.MOVE_WITH_KEYS_DIAGONALLY, keys, number or 200f) { with, speed -> BlockDefinition.MoveWithKeys(with, movesDiagonally = true, speed) },
            form(BlockPhrase.MOVE_WITH_KEYS, keys, number or 200f) { with, speed -> BlockDefinition.MoveWithKeys(with, movesDiagonally = false, speed) },
            form(BlockPhrase.BOUNCE_OFF_EDGE) { BlockDefinition.BounceOffEdge },
            values.aboutOther(form(BlockPhrase.BOUNCE_OFF_OTHER) { BlockDefinition.BounceOffOther }),
            form(BlockPhrase.MOVE_TOWARDS_NEAREST, anActorType, number or 200f) { type, speed -> BlockDefinition.MoveTowardsNearest(type, speed) },
            values.aboutCast(form(BlockPhrase.MOVE_TOWARDS, aMember, number or 200f) { type, speed -> BlockDefinition.MoveTowardsNearest(type, speed) }),
            values.aboutOther(form(BlockPhrase.MOVE_TOWARDS_OTHER, number or 200f) { BlockDefinition.MoveTowardsOther(it) }),
            form(BlockPhrase.WALK_TO, values.place or PlaceValue.Point(), number or 150f) { place, speed -> MovingBlock.WalkTo(place, speed) },
            form(BlockPhrase.FOLLOW, nearest, values.units or 50f, number or 150f) { place, distance, speed -> MovingBlock.Follow(place, distance, speed) },
            form(BlockPhrase.KEEP_AWAY, nearest, values.units or 200f, number or 150f) { place, distance, speed -> MovingBlock.KeepAway(place, distance, speed) },
            form(BlockPhrase.WANDER, values.place or PlaceValue.Start, values.units or 100f, number or 100f, values.seconds or 1f) { place, distance, speed, pause -> MovingBlock.Wander(place, distance, speed, pause) },
            form(BlockPhrase.PATROL, places() or MovingBlock.Patrol().places, number or 100f) { through, speed -> MovingBlock.Patrol(through, speed) },
            form(BlockPhrase.TURN_TOWARDS, nearest, values.degrees or 180f) { place, speed -> MovingBlock.TurnTowards(place, speed) },
            form(BlockPhrase.SLOW_TO_STOP, values.units or 300f) { MovingBlock.SlowToStop(it) },
        )
    }

    private fun places(): SentenceRule<List<PlaceValue>> = anyOf(ListRule(values.place, isAll = true, minimum = 1), form(ValuePhrase.NO_PLACE) { emptyList() })

    private fun actors(): List<SentenceRule<BlockDefinition>> {
        val isFromScene = scope.kind == BlockTypeKind.MANAGER
        val added = anyOf(
            form("Add an Actor of %1\$s", anActorType) { BlockDefinition.AddActor(it) }.whileTyping(cost = 0),
            form(BlockPhrase.ADD_ACTOR_RELATIVE, anActorType, number or 0f, number or 0f) { type, x, y -> BlockDefinition.AddActor(type, x, y, isRelative = true) },
            form(BlockPhrase.ADD_ACTOR, anActorType, number or 0f, number or 0f) { type, x, y -> BlockDefinition.AddActor(type, x, y, isRelative = isFromScene) },
            values.aboutCast(form(BlockPhrase.ADD_MEMBER_RELATIVE, aMember, number or 0f, number or 0f) { type, x, y -> BlockDefinition.AddActor(type, x, y, isRelative = true) }),
            values.aboutCast(form(BlockPhrase.ADD_MEMBER, aMember, number or 0f, number or 0f) { type, x, y -> BlockDefinition.AddActor(type, x, y, isRelative = isFromScene) }),
        )
        return listOf(
            values.withArguments(added, scope::propertiesOfNew) { block, arguments -> block.copy(arguments = arguments) },
            form(BlockPhrase.REMOVE_SELF) { BlockDefinition.RemoveSelf },
            form("Destroy this Actor") { BlockDefinition.RemoveSelf }.whileTyping(cost = 1),
            form("Delete this Actor") { BlockDefinition.RemoveSelf }.whileTyping(cost = 1),
            values.aboutOther(form(BlockPhrase.REMOVE_OTHER) { BlockDefinition.RemoveOther }),
            form(BlockPhrase.WITH_EVERY, typeName) { BlockDefinition.WithActors(it, WhichActors.EVERY) },
            values.aboutCast(form(BlockPhrase.WITH_MEMBER, member) { BlockDefinition.WithActors(it, WhichActors.EVERY) }),
            form(BlockPhrase.WITH_NEAREST, typeOrMember) { BlockDefinition.WithActors(it, WhichActors.NEAREST) },
            form(BlockPhrase.WITH_RANDOM, typeOrMember) { BlockDefinition.WithActors(it, WhichActors.RANDOM) },
            form(BlockPhrase.WITH_NAMED, typeOrMember, values.text or TextValue.Property("")) { type, name -> BlockDefinition.WithActors(type, WhichActors.NAMED, name.takeIf { it != TextValue.Property("") }) },
        )
    }

    private fun time(): List<SentenceRule<BlockDefinition>> {
        val timer = newName(scope.timerNames, TimerNaming::isValid) or (scope.timerNames.firstOrNull() ?: TimerNaming.DEFAULT_NAME)
        val routine = NameRule(scope.routineNames.map { it to it } + (UNCHOSEN to "")) or scope.routineNames.firstOrNull().orEmpty()
        val state = NameRule(scope.stateNames.map { it to it } + (UNCHOSEN to "")) or ""
        return listOf(
            form(BlockPhrase.WAIT, values.seconds or 1f) { TimeBlock.Wait(it) },
            form(BlockPhrase.WAIT_UNTIL, conditions.condition or ConditionDefinition.Chance()) { TimeBlock.WaitUntil(it) },
            form(BlockPhrase.START_TIMER, timer, values.seconds or 1f) { name, seconds -> BlockDefinition.StartTimer(name, seconds) },
            form(BlockPhrase.START_TIMER_REPEATING, timer, values.seconds or 1f) { name, seconds -> BlockDefinition.StartTimer(name, seconds, isRepeating = true) },
            form(BlockPhrase.STOP_TIMER, timer) { BlockDefinition.StopTimer(it) },
            form(BlockPhrase.START_ROUTINE, routine) { RoutineBlock.StartRoutine(it) },
            form(BlockPhrase.START_ROUTINE_AGAIN, routine) { RoutineBlock.StartRoutine(it, restarts = true) },
            form(BlockPhrase.STOP_ROUTINE, routine) { RoutineBlock.StopRoutine(it) },
            form(BlockPhrase.SWITCH_STATE, state) { BlockDefinition.SwitchState(it) },
            form(BlockPhrase.SWITCH_STATE_KEPT, state, values.seconds or 1f) { to, seconds -> BlockDefinition.SwitchState(to, seconds) },
        )
    }

    /**
     * One of [names], or another that [isValid].
     */
    private fun newName(names: List<String>, isValid: (String) -> Boolean): SentenceRule<String> = anyOf(
        NameRule(names.map { it to it } + (UNCHOSEN to "")),
        SentenceRule { line, at -> listOfNotNull(line.tokens.getOrNull(at)?.text?.takeIf(isValid)?.let { Reading(it, at + 1, if (it in names) 0 else 1) }) },
    )

    private fun game(): List<SentenceRule<BlockDefinition>> {
        val sound = form(BlockPhrase.PLAY_SOUND, values.sound or SoundValue.Fixed("")) { BlockDefinition.PlaySound(it) }
        val music = anyOf(
            form(BlockPhrase.PLAY_MUSIC, values.music or MusicValue.Fixed("")) { BlockDefinition.PlayMusic(it) },
            form(BlockPhrase.PLAY_MUSIC_ONCE, values.music or MusicValue.Fixed("")) { BlockDefinition.PlayMusic(it, isLooping = false) },
        )
        return listOf(
            sound,
            music,
            form(BlockPhrase.AT_VOLUME, sound or BlockDefinition.PlaySound(), number or 100f) { block, volume -> block.copy(volume = volume) },
            form(BlockPhrase.AT_VOLUME, music or BlockDefinition.PlayMusic(), number or 100f) { block, volume -> block.copy(volume = volume) },
            form(BlockPhrase.STOP_MUSIC) { BlockDefinition.StopMusic },
            form(BlockPhrase.GO_TO_SCENE, values.scene or SceneValue.Fixed("")) { BlockDefinition.GoToScene(it) },
            form(BlockPhrase.RESTART_SCENE) { BlockDefinition.RestartScene },
            form(BlockPhrase.SAVE_GAME) { SavingBlock.SaveGame },
            form(BlockPhrase.LOAD_GAME) { SavingBlock.LoadGame },
            form(BlockPhrase.START_NEW_GAME, values.scene or SceneValue.Fixed("")) { SavingBlock.StartNewGame(it) },
            form(BlockPhrase.PAUSE_GAME) { BlockDefinition.PauseGame(PauseAction.PAUSE) },
            form(BlockPhrase.RESUME_GAME) { BlockDefinition.PauseGame(PauseAction.RESUME) },
            form(BlockPhrase.PAUSE_OR_RESUME_GAME) { BlockDefinition.PauseGame(PauseAction.TOGGLE) },
            form(BlockPhrase.FOLLOW_WITH_CAMERA) { CameraBlock.FollowWithCamera },
            form(BlockPhrase.MOVE_CAMERA, number or 0f, number or 0f) { x, y -> CameraBlock.MoveCamera(x, y) },
            CameraBlock.ShakeCamera().let { new -> form(BlockPhrase.SHAKE_CAMERA, values.units or new.strength, values.milliseconds or new.durationInMilliseconds) { strength, duration -> CameraBlock.ShakeCamera(strength, duration) } },
            form(BlockPhrase.ZOOM_CAMERA, number or CameraBlock.ZoomCamera().zoom) { CameraBlock.ZoomCamera(it) },
            form(BlockPhrase.OFFER_INTERACTION, values.text or OfferInteraction().prompt, values.units or OfferInteraction.DEFAULT_REACH) { prompt, reach -> OfferInteraction(prompt, reach) },
        )
    }

    private fun looks(): List<SentenceRule<BlockDefinition>> {
        val color = values.color
        val animated: SentenceSlot<AnimatedValue> = anyOf<AnimatedValue>(
            form(ValuePhrase.SCALE, number or 1f, number or 2f) { from, to -> AnimatedValue.Scale(from, to) },
            form(ValuePhrase.OPACITY, number or 100f, number or 0f) { from, to -> AnimatedValue.Opacity(from, to) },
            AnimatedValue.Color().let { new -> form(ValuePhrase.COLOR, color or new.from, color or new.to) { from, to -> AnimatedValue.Color(from, to) } },
            form(ValuePhrase.POSITION_BY, number or 0f, number or -100f) { x, y -> AnimatedValue.Position(x, y, isRelative = true) },
            form(ValuePhrase.POSITION_TO, number or 0f, number or 0f) { x, y -> AnimatedValue.Position(x, y, isRelative = false) },
        ) or AnimatedValue.Scale()
        val easing = anyOf(AnimationEasing.entries.map { choice -> form(choice.wording) { choice } }) or AnimationEasing.EASE_OUT
        return listOf(
            form(BlockPhrase.SET_FRAME, number or 0f) { BlockDefinition.SetFrame(it) },
            form(BlockPhrase.SET_ANIMATION, number or 1f) { BlockDefinition.SetAnimation(it) },
            form(BlockPhrase.SET_ANIMATION_ONCE, number or 1f) { BlockDefinition.SetAnimation(it, isLooping = false) },
            form(BlockPhrase.ANIMATE, animated, values.seconds or 0.5f, easing) { value, seconds, ease -> BlockDefinition.Animate(value, seconds, ease) },
            form(BlockPhrase.ANIMATE_REMOVING, animated, values.seconds or 0.5f, easing) { value, seconds, ease -> BlockDefinition.Animate(value, seconds, ease, removesActor = true) },
        )
    }

    private fun flow(): List<SentenceRule<BlockDefinition>> {
        val condition = conditions.condition or ConditionDefinition.Chance()
        val check = anyOf(
            form(BlockPhrase.IF, condition) { BlockDefinition.If(it) },
            form(BlockPhrase.WHEN, condition) { BlockDefinition.If(it, whenBecomesTrue = true) },
        )
        return listOf(
            check,
            form(BlockPhrase.CHECKED_EVERY, check or BlockDefinition.If(), values.seconds or 1f) { block, seconds -> block.copy(checkedEvery = seconds) },
            conditions.condition.map { BlockDefinition.If(it) }.whileTyping(cost = BARE_CONDITION_COST),
            form(BlockPhrase.ELSE) { BlockDefinition.Else },
            form("Else") { BlockDefinition.Else },
            form(BlockPhrase.REPEAT, values.times or 3f) { BlockDefinition.Repeat(it) },
            form(BlockPhrase.REPEAT_FOREVER) { TimeBlock.RepeatForever },
            form(BlockPhrase.END) { BlockDefinition.End },
            form(BlockPhrase.RUN_PARENT_EVENT) { BlockDefinition.RunParentEvent },
            form(BlockPhrase.WORK_OUT, number or 0f) { BlockDefinition.ResultNumber(it) },
            form(BlockPhrase.WORK_OUT, values.text or TextValue.Fixed("")) { BlockDefinition.ResultText(it) },
            form(BlockPhrase.WORK_OUT, values.toggle or ToggleValue.Fixed(true)) { BlockDefinition.ResultToggle(it) },
        ) + listOf(
            BlockPhrase.SEND_TO_EVERYONE to EventReceivers.EVERYONE,
            BlockPhrase.SEND_TO_OTHER to EventReceivers.OTHER,
            BlockPhrase.SEND_TO_THIS to EventReceivers.THIS,
        ).filter { (_, to) -> to != EventReceivers.OTHER || scope.otherActor != null }.map { (text, to) -> sending(form(text, customEvent) { BlockDefinition.SendEvent(it, to) }) } +
            sending(form(BlockPhrase.SEND_TO_TYPE, customEvent, typeName) { event, type -> BlockDefinition.SendEvent(event, EventReceivers.ACTORS_OF_TYPE, type.ifEmpty { null }) }) +
            values.aboutCast(sending(form(BlockPhrase.SEND_TO_MEMBER, customEvent, member) { event, to -> BlockDefinition.SendEvent(event, EventReceivers.ACTORS_OF_TYPE, to.ifEmpty { null }) }))
    }

    private val customEvent get() = NameRule(scope.customEvents.keys.map { it to it } + (UNCHOSEN to "")) or ""

    private fun sending(send: SentenceRule<BlockDefinition.SendEvent>): SentenceRule<BlockDefinition> =
        values.withArguments(send, { scope.customEvents[it.event]?.parameters.orEmpty() }) { block, arguments: List<BlockArgument> -> block.copy(arguments = arguments) }

    private fun words(): List<SentenceRule<BlockDefinition>> = listOf(
        form(BlockPhrase.NOTE, values.quoted or "") { NoteBlock(it) },
        form(BlockPhrase.LOG, values.quoted or "") { BlockDefinition.Log(it) },
        form(BlockPhrase.KOTLIN, values.quoted or "") { BlockDefinition.Kotlin(it) },
    ) + listOf("Log %1\$s", "Print %1\$s").map { text -> form(text, values.quoted or "") { BlockDefinition.Log(it) }.whileTyping(cost = 1) }

    private companion object {
        /**
         * What a condition typed without its "if" costs, so that every Block it may be comes first.
         */
        const val BARE_CONDITION_COST = 4
    }
}
