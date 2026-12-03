/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActingBlock
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AnimatedValue
import com.pandulapeter.kubrikoCreator.actors.AnimationEasing
import com.pandulapeter.kubrikoCreator.actors.Axis
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.CallsCustomBlock
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ColorValue
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FULL_VOLUME
import com.pandulapeter.kubrikoCreator.actors.KeyValue
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ListChange
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PauseAction
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.SteeringKeys
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.actors.fixedPath
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.readsEdges
import com.pandulapeter.kubrikoCreator.foundation.ColorHex

/**
 * Events and Blocks written as the editor shows them, one short line each, for tool results that are cheaper to read than
 * their JSON: `When it collides with Brick` and `Change score of Game by 10`. Values left at nothing read `(none)`.
 * It is for the AI, so it stays in English, like the tools' descriptions.
 */
internal object BlockNotation {

    fun of(event: EventDefinition): String = trigger(event) +
        (if (event.locals.isEmpty()) "" else event.locals.joinToString(prefix = ", with local values ") { "${it.name} (${PropertyKind.of(it).name.lowercase()}, from ${initialValue(it)})" })

    private fun trigger(event: EventDefinition): String = when (event.type) {
        EventType.GAME_STARTED -> "When the game starts"
        EventType.ADDED_TO_SCENE -> "When added to the Scene"
        EventType.EVERY_FRAME -> "Every frame"
        EventType.KEY_PRESSED -> "When ${event.key?.composeKeyName ?: NONE} is pressed"
        EventType.KEY_RELEASED -> "When ${event.key?.composeKeyName ?: NONE} is released"
        EventType.KEY_HELD -> "While ${event.key?.composeKeyName ?: NONE} is held"
        EventType.EDGE_TOUCHED -> "When it reaches an edge of the Scene"
        EventType.LEFT_SCENE -> "When it leaves the Scene"
        EventType.REMOVED_FROM_SCENE -> "When it is removed from the Scene"
        EventType.COLLISION -> "When it collides with ${event.otherActorType ?: NONE}"
        EventType.TIMER_FINISHED -> "When Timer ${event.timer ?: NONE} finishes"
        EventType.ACTOR_ADDED -> "When an Actor of ${event.otherActorType ?: NONE} is added"
        EventType.ACTOR_REMOVED -> "When an Actor of ${event.otherActorType ?: NONE} is removed"
        EventType.CUSTOM_BLOCK -> "Custom Block ${name(event.name.orEmpty())}" +
            (if (event.parameters.isEmpty()) "" else event.parameters.joinToString(prefix = " taking ") { "${it.name} (${PropertyKind.of(it).name.lowercase()}, ${initialValue(it)} if left out)" }) +
            (event.result?.let { ", working out a ${it.kind.name.lowercase()}" } ?: "") +
            (event.sentence?.let { ", reading ${text(it)}" } ?: "")
        EventType.CUSTOM_EVENT -> "When it receives ${event.customEvent?.let(::name) ?: NONE}"
    }

    /**
     * A custom Event: `Custom Event Hit, reaching its sender as other, taking damage (number, 1 if left out)`.
     */
    fun of(event: CustomEventDefinition): String = "Custom Event ${event.name}" +
        (if (event.hasSender) ", reaching its sender as other" else "") +
        (if (event.parameters.isEmpty()) "" else event.parameters.joinToString(prefix = ", taking ") { "${it.name} (${PropertyKind.of(it).name.lowercase()}, ${initialValue(it)} if left out)" }) +
        (event.description?.let { ": $it" } ?: "")

    private fun initialValue(parameter: PropertyDefinition) = when (parameter) {
        is PropertyDefinition.Number -> number(parameter.initialValue)
        is PropertyDefinition.Text -> text(parameter.initialValue)
        is PropertyDefinition.Toggle -> if (parameter.initialValue) "on" else "off"
        is PropertyDefinition.Color -> ColorHex.format(parameter.initialValue)
        is PropertyDefinition.ActorType -> name(parameter.initialValue)
        is PropertyDefinition.AudioFile -> name(parameter.initialValue)
        is PropertyDefinition.Scene -> name(parameter.initialValue)
        is PropertyDefinition.Key -> parameter.initialValue.composeKeyName
        is PropertyDefinition.NumberList, is PropertyDefinition.TextList -> items(parameter)
    }

    /**
     * The items [property] starts with, if it is a list: `[1, 2.5]`, or `["key"]`.
     */
    fun items(property: PropertyDefinition): String = when (property) {
        is PropertyDefinition.NumberList -> property.initialValue.map(::number)
        is PropertyDefinition.TextList -> property.initialValue.map(::text)
        else -> emptyList()
    }.joinToString(prefix = "[", postfix = "]")

    private fun scene(value: SceneValue) = when (value) {
        is SceneValue.Fixed -> name(value.name)
        is SceneValue.Property -> "the Scene in " + property(value.property, value.manager)
    }

    private fun key(value: KeyValue) = when (value) {
        is KeyValue.Fixed -> value.key.composeKeyName
        is KeyValue.Property -> "the key in " + property(value.property, value.manager)
    }

    /**
     * The Event's title and its Blocks, each on a line of its own after its index, indented by the sections
     * it is in.
     */
    fun withBlocks(event: EventDefinition): String {
        val (nesting, _) = BlockNesting.of(event.blocks)
        return buildString {
            append(of(event))
            event.blocks.forEachIndexed { index, block ->
                append('\n')
                append("  ".repeat(nesting[index].depth + 1))
                append(index)
                append(' ')
                append(of(block))
            }
        }
    }

    fun of(block: BlockDefinition): String = if (block is ActingBlock && block.onOther) "On the other Actor: " + actionOf(block) else actionOf(block)

    private fun actionOf(block: BlockDefinition): String = when (block) {
        is BlockDefinition.SetVelocity -> "Set velocity to ${point(block.x, block.y)}"
        is BlockDefinition.AddToVelocity -> "Add ${point(block.x, block.y)} to velocity"
        is BlockDefinition.MoveInDirection -> "Move in a direction: ${value(block.direction)} degrees at speed ${value(block.speed)}"
        is BlockDefinition.MoveWithKeys -> "Move with " + when (block.keys) {
            SteeringKeys.ARROWS -> "the arrow keys"
            SteeringKeys.WASD -> "WASD"
            SteeringKeys.ARROWS_AND_WASD -> "the arrow keys or WASD"
        } + " at speed ${value(block.speed)}, " + if (block.movesDiagonally) "in eight directions" else "in four directions"
        is BlockDefinition.Stop -> "Stop"
        BlockDefinition.RunParentEvent -> "Run the parent's Event"
        is BlockDefinition.JumpTo -> "Jump to position ${point(block.x, block.y)}"
        BlockDefinition.BounceOffEdge -> "Bounce off the edge"
        BlockDefinition.RemoveSelf -> "Remove this Actor"
        BlockDefinition.BounceOffOther -> "Bounce off it"
        BlockDefinition.RemoveOther -> "Remove the other Actor"
        is BlockDefinition.SetNumber -> "Set ${property(block.property, block.manager)} to ${value(block.value)}"
        is BlockDefinition.ChangeNumber -> "Change ${property(block.property, block.manager)} by ${value(block.by)}"
        is BlockDefinition.SetText -> "Set ${property(block.property, block.manager)} to ${text(block.value)}"
        is BlockDefinition.SetToggle -> when (val value = block.value) {
            is ToggleValue.Fixed -> "Turn ${property(block.property, block.manager)} ${if (value.isOn) "on" else "off"}"
            is ToggleValue.Property -> "Turn ${property(block.property, block.manager)} on or off as ${property(value.property, value.manager)} is"
        }
        is BlockDefinition.SetColorProperty -> "Set ${property(block.property, block.manager)} to ${color(block.value)}"
        is ListBlock.ChangeNumberList -> listChange(block, value(block.value))
        is ListBlock.ChangeTextList -> listChange(block, text(block.value))
        is BlockDefinition.AddActor -> "Add an Actor of ${actorType(block.actorType)} at ${point(block.x, block.y)} " + when {
            !block.isRelative -> "from the center"
            block.x.readsEdges || block.y.readsEdges -> "from this Actor (an edge is the Scene's own)"
            else -> "from this Actor"
        } + (if (block.arguments.isEmpty()) "" else block.arguments.joinToString(prefix = " with ") { "${it.parameter} ${of(it)}" })
        is BlockDefinition.MoveTowardsNearest -> "Move towards the nearest ${actorType(block.actorType)} at speed ${value(block.speed)}"
        is BlockDefinition.MoveTowardsOther -> "Move towards the other Actor at speed ${value(block.speed)}"
        is BlockDefinition.StartTimer -> "Start Timer ${block.timer} for ${value(block.seconds)} s" + if (block.isRepeating) ", repeating" else ""
        is BlockDefinition.StopTimer -> "Stop Timer ${block.timer}"
        is BlockDefinition.GoToScene -> "Go to Scene ${scene(block.scene)}"
        BlockDefinition.RestartScene -> "Restart the Scene"
        is BlockDefinition.PauseGame -> when (block.action) {
            PauseAction.PAUSE -> "Pause the game"
            PauseAction.RESUME -> "Resume the game"
            PauseAction.TOGGLE -> "Pause or resume the game"
        }
        is BlockDefinition.PlaySound -> "Play sound ${block.sound.fixedPath?.let(::name) ?: block.sound.propertyReference?.let { "the sound in " + property(it.name, it.manager) } ?: NONE}" + volume(block.volume)
        is BlockDefinition.PlayMusic -> "Play music ${block.music.fixedPath?.let(::name) ?: block.music.propertyReference?.let { "the music in " + property(it.name, it.manager) } ?: NONE}" +
            (if (block.isLooping) "" else ", once") + volume(block.volume)
        BlockDefinition.StopMusic -> "Stop the music"
        CameraBlock.FollowWithCamera -> "Follow this Actor with the camera"
        is CameraBlock.MoveCamera -> "Move the camera to ${point(block.x, block.y)}"
        is CameraBlock.ShakeCamera -> "Shake the camera ${value(block.strength)} far for ${value(block.durationInMilliseconds)} ms"
        is CameraBlock.ZoomCamera -> "Zoom the camera to ${value(block.zoom)} percent"
        is BlockDefinition.SetFrame -> "Show frame ${value(block.frame)} of the sprite"
        is BlockDefinition.SetAnimation -> "Play the sprite's frames at speed ${value(block.speed)}" + if (block.isLooping) ", looping" else ", once"
        is BlockDefinition.SetColor -> "Set the color to " + when (block.colors.size) {
            0 -> NONE
            1 -> color(block.colors.single())
            else -> "one of ${block.colors.joinToString { color(it) }} at random"
        }
        is BlockDefinition.SetOpacity -> "Set the opacity to ${value(block.percent)} percent"
        is BlockDefinition.ChangeOpacity -> "Change the opacity by ${value(block.by)} percent"
        is BlockDefinition.SetSize -> "Set the size to ${value(block.width)} by ${value(block.height)}"
        is BlockDefinition.SetScale -> "Set the scale to ${value(block.scale)}"
        is BlockDefinition.ChangeScale -> "Change the scale by ${value(block.by)}"
        is BlockDefinition.Animate -> "Animate ${of(block.value)} in ${value(block.seconds)} s, ${of(block.easing)}" + if (block.removesActor) ", then remove this Actor" else ""
        is BlockDefinition.If -> "If ${of(block.condition)}"
        BlockDefinition.Else -> "Else"
        is BlockDefinition.Repeat -> "Repeat ${value(block.times)} times"
        is BlockDefinition.WithActors -> "With " + when (block.which) {
            WhichActors.EVERY -> "every Actor"
            WhichActors.NEAREST -> "the nearest Actor"
            WhichActors.RANDOM -> "a random Actor"
            WhichActors.NAMED -> "the Actors named ${text(block.name ?: TextValue.Fixed(""))}"
        } + " of ${name(block.actorType)} (other)"
        BlockDefinition.End -> "End"
        is BlockDefinition.CallBlock -> "Run custom Block ${call(block)}"
        is BlockDefinition.SendEvent -> "Send ${name(block.event)} to " + when (block.to) {
            EventReceivers.EVERYONE -> "everyone"
            EventReceivers.ACTORS_OF_TYPE -> "every Actor of ${block.actorType?.let(::name) ?: NONE}"
            EventReceivers.OTHER -> "the other Actor"
            EventReceivers.THIS -> "this Actor"
        } + (if (block.arguments.isEmpty()) "" else block.arguments.joinToString(prefix = " with ") { "${it.parameter} ${of(it)}" })
        is BlockDefinition.ResultNumber -> "Work out ${value(block.value)} (the result)"
        is BlockDefinition.ResultText -> "Work out ${text(block.value)} (the result)"
        is BlockDefinition.ResultToggle -> "Work out ${toggle(block.value)} (the result)"
        is BlockDefinition.Log -> "Write to the console ${text(block.message)}"
        is BlockDefinition.Kotlin -> "Run Kotlin code ${text(block.code)}"
    }

    private fun item(position: NumberValue, property: String, manager: String?) =
        "item ${value(position).let { if (position is NumberValue.Fixed) it else "($it)" }} of ${property(property, manager)}"

    private fun listChange(block: ListBlock, value: String) = property(block.property, block.manager).let { list ->
        when (block.change) {
            ListChange.ADD -> "Add $value to $list"
            ListChange.REMOVE -> "Remove $value from $list"
            ListChange.REMOVE_FIRST -> "Remove the first item of $list"
            ListChange.REMOVE_LAST -> "Remove the last item of $list"
            ListChange.CLEAR -> "Remove every item of $list"
        }
    }

    private fun of(animated: AnimatedValue) = when (animated) {
        is AnimatedValue.Scale -> "the scale from ${value(animated.from)} to ${value(animated.to)}"
        is AnimatedValue.Opacity -> "the opacity from ${value(animated.from)} to ${value(animated.to)} percent"
        is AnimatedValue.Color -> "the color from ${color(animated.from)} to ${color(animated.to)}"
        is AnimatedValue.Position -> "the position " + when {
            !animated.isRelative -> "to ${point(animated.x, animated.y)}"
            animated.x.readsEdges || animated.y.readsEdges -> "by ${point(animated.x, animated.y)} (an edge is the Scene's own)"
            else -> "by ${point(animated.x, animated.y)}"
        }
    }

    private fun of(argument: BlockArgument): String = when (argument) {
        is BlockArgument.Number -> value(argument.value)
        is BlockArgument.Text -> text(argument.value)
        is BlockArgument.Toggle -> toggle(argument.value)
        is BlockArgument.Color -> color(argument.value)
        is BlockArgument.ActorType -> actorType(argument.value)
        is BlockArgument.Sound -> argument.value.fixedPath?.let(::name) ?: argument.value.propertyReference?.let { "the sound in " + property(it.name, it.manager) } ?: NONE
        is BlockArgument.Scene -> scene(argument.value)
        is BlockArgument.Key -> key(argument.value)
        is BlockArgument.Music -> argument.value.fixedPath?.let(::name) ?: argument.value.propertyReference?.let { "the music in " + property(it.name, it.manager) } ?: NONE
    }

    private fun toggle(value: ToggleValue) = when (value) {
        is ToggleValue.Fixed -> if (value.isOn) "on" else "off"
        is ToggleValue.Property -> "on or off as ${property(value.property, value.manager)} is"
    }

    /**
     * A call of a custom Block: `explode of Game with strength 3`.
     */
    private fun call(call: CallsCustomBlock): String = name(call.block) + (call.manager?.let { " of $it" } ?: "") +
        (if (call.arguments.isEmpty()) "" else call.arguments.joinToString(prefix = " with ") { "${it.parameter} ${of(it)}" })

    private fun of(easing: AnimationEasing) = when (easing) {
        AnimationEasing.LINEAR -> "evenly"
        AnimationEasing.EASE_IN -> "starting slowly"
        AnimationEasing.EASE_OUT -> "ending slowly"
        AnimationEasing.EASE_IN_OUT -> "starting and ending slowly"
    }

    fun of(condition: ConditionDefinition): String = when (condition) {
        is ConditionDefinition.Number -> "${property(condition.property, condition.manager)} ${of(condition.comparison)} ${value(condition.value)}"
        is ConditionDefinition.Text -> "${property(condition.property, condition.manager)} ${if (condition.isEqual) "is" else "isn't"} ${text(condition.value)}"
        is ConditionDefinition.Toggle -> when (val isOn = condition.isOn) {
            is ToggleValue.Fixed -> "${property(condition.property, condition.manager)} ${if (isOn.isOn) "is on" else "is off"}"
            is ToggleValue.Property -> "${property(condition.property, condition.manager)} is on or off as ${property(isOn.property, isOn.manager)} is"
        }
        is ConditionDefinition.NumberList -> "${property(condition.property, condition.manager)} ${if (condition.isHeld) "holds" else "doesn't hold"} ${value(condition.value)}"
        is ConditionDefinition.TextList -> "${property(condition.property, condition.manager)} ${if (condition.isHeld) "holds" else "doesn't hold"} ${text(condition.value)}"
        is ConditionDefinition.ListCount -> "the number of items of ${property(condition.property, condition.manager)} ${of(condition.comparison)} ${value(condition.value)}"
        is ConditionDefinition.KeyHeld -> "${key(condition.key)} ${if (condition.isHeld) "is held" else "isn't held"}"
        is ConditionDefinition.Velocity -> "the ${if (condition.axis == Axis.HORIZONTAL) "horizontal" else "vertical"} velocity ${of(condition.comparison)} ${value(condition.value)}"
        is ConditionDefinition.Distance -> "the distance to the nearest Actor of ${actorType(condition.actorType)} ${of(condition.comparison)} ${value(condition.value)}"
        is ConditionDefinition.ActorCount -> "the number of Actors of ${condition.actorType.ifEmpty { NONE }} ${of(condition.comparison)} ${value(condition.value)}"
        is ConditionDefinition.Chance -> "by chance (${value(condition.percent)}%)"
        is ConditionDefinition.Result -> "the result of ${call(condition)} ${if (condition.isOn) "is on" else "is off"}"
        is ConditionDefinition.Paused -> if (condition.isPaused) "the game is paused" else "the game isn't paused"
        is ConditionDefinition.Combined -> condition.conditions.joinToString(if (condition.isAll) " and " else " or ") { "(${of(it)})" }.ifEmpty { if (condition.isAll) "always" else "never" }
    }

    /**
     * [value] without a fraction when it has none: `200`, not `200.0`.
     */
    fun number(value: Float) = if (value.isFinite() && value == value.toLong().toFloat()) value.toLong().toString() else value.toString()

    private fun of(comparison: Comparison) = when (comparison) {
        Comparison.LESS -> "is less than"
        Comparison.LESS_OR_EQUAL -> "is at most"
        Comparison.EQUAL -> "is"
        Comparison.NOT_EQUAL -> "isn't"
        Comparison.GREATER_OR_EQUAL -> "is at least"
        Comparison.GREATER -> "is more than"
    }

    /**
     * An Actor type a Block takes: `Ball`, or `the Actor type in enemyType of Game`.
     */
    private fun actorType(value: ActorTypeValue) = when (value) {
        is ActorTypeValue.Fixed -> name(value.name)
        is ActorTypeValue.Property -> "the Actor type in ${property(value.property, value.manager)}"
    }

    /**
     * A color a Block takes: `#E05050`, or `tint of Game`.
     */
    fun color(value: ColorValue) = when (value) {
        is ColorValue.Fixed -> ColorHex.format(value.argb)
        is ColorValue.Property -> property(value.property, value.manager)
    }

    /**
     * A number a Block takes: `200`, `a random number from 1 to 5`, `speed of Game`, `item 0 of scores`, `the right edge + 50`, or
     * `a random number from the top edge to the bottom edge`.
     */
    fun value(value: NumberValue): String = when (value) {
        is NumberValue.Fixed -> number(value.value)
        is NumberValue.Random -> "a random ${if (value.isWhole) "whole " else ""}number from ${number(value.from)} to ${number(value.to)}"
        is NumberValue.Property -> property(value.property, value.manager)
        is NumberValue.Item -> item(value.position, value.property, value.manager)
        is NumberValue.Count -> "the number of items of ${property(value.property, value.manager)}"
        is NumberValue.Edge -> edge(value.edge, value.offset)
        is NumberValue.BetweenEdges -> "a random number from ${edge(value.from, value.fromOffset)} to ${edge(value.to, value.toOffset)}"
        is NumberValue.Result -> "the result of ${call(value)}"
    }

    private fun edge(edge: SceneEdge, offset: Float) = "the ${edge.name.lowercase()} edge" + when {
        offset > 0f -> " + ${number(offset)}"
        offset < 0f -> " - ${number(-offset)}"
        else -> ""
    }

    private fun point(x: NumberValue, y: NumberValue) = "(${value(x)}, ${value(y)})"

    private fun property(name: String, manager: String?) = name(name) + (manager?.let { " of $it" } ?: "")

    private fun name(value: String) = value.ifEmpty { NONE }

    /**
     * How loud an audio Block plays, unless it is at full volume: `, at 50%`.
     */
    private fun volume(volume: NumberValue) = if (volume == NumberValue.Fixed(FULL_VOLUME)) "" else ", at ${value(volume)}%"

    /**
     * A text a Block or a condition takes: `"Game over"`, or `title of Game`.
     */
    private fun text(value: TextValue): String = when (value) {
        is TextValue.Fixed -> text(value.text)
        is TextValue.Property -> property(value.property, value.manager)
        is TextValue.Item -> item(value.position, value.property, value.manager)
        is TextValue.Result -> "the result of ${call(value)}"
    }

    private fun text(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""

    private const val NONE = "(none)"
}
