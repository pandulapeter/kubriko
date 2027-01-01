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

import com.pandulapeter.kubrikoCreator.schema.Description
import com.pandulapeter.kubrikoCreator.schema.FieldsTogether
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One action an Event performs, which becomes a few lines of ordinary Kotlin in the generated Actor type. Speeds and
 * velocities are in scene units per second. Every number is a [NumberValue], so it can also be random or a Property's value.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Description("A Block: its type and that type's properties.")
public sealed interface BlockDefinition {

    @Serializable
    @SerialName("setVelocity")
    @Description("Sets the velocity of the Actor, in scene units per second.")
    public data class SetVelocity(
        @Description("The horizontal velocity, positive to the right.")
        @SerialName("x") val x: NumberValue = NumberValue.Fixed(0f),
        @Description("The vertical velocity, positive downwards.")
        @SerialName("y") val y: NumberValue = NumberValue.Fixed(0f),
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock

    @Serializable
    @SerialName("addToVelocity")
    @Description("Adds to the velocity of the Actor, in scene units per second.")
    public data class AddToVelocity(
        @Description("Added to the horizontal velocity, positive to the right.")
        @SerialName("x") val x: NumberValue = NumberValue.Fixed(0f),
        @Description("Added to the vertical velocity, positive downwards.")
        @SerialName("y") val y: NumberValue = NumberValue.Fixed(0f),
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock

    @Serializable
    @SerialName("moveInDirection")
    @Description("Sets the velocity of the Actor to a speed in a direction. Either can be random, so debris can fly out in every direction at different speeds.")
    public data class MoveInDirection(
        @Description("The direction, in degrees: 0 is right, 90 is down, 180 is left, and 270 is up (clockwise, like rotation in the Scene). Not an edge.")
        @SerialName("direction") val direction: NumberValue = NumberValue.Fixed(0f),
        @Description("The speed, in scene units per second. Not an edge.")
        @SerialName("speed") val speed: NumberValue = NumberValue.Fixed(200f),
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock

    @Serializable
    @SerialName("moveWithKeys")
    @Description("Sets the velocity from the arrow keys or WASD held; with none held, it stops. Only in everyFrame Events.")
    public data class MoveWithKeys(
        @Description("Which keys steer it.")
        @SerialName("keys") val keys: SteeringKeys = SteeringKeys.ARROWS,
        @Description("True for eight directions, false for four (left and right win).")
        @SerialName("movesDiagonally") val movesDiagonally: Boolean = true,
        @Description("In scene units per second. Not an edge nor random.")
        @SerialName("speed") val speed: NumberValue = NumberValue.Fixed(200f),
    ) : BlockDefinition

    @Serializable
    @SerialName("runParentEvent")
    @Description("Runs the Blocks of the parent Actor type's Event that this Event replaces (GameMaker's event_inherited), here. Only in an Actor type with a parent.")
    public data object RunParentEvent : BlockDefinition

    @Serializable
    @SerialName("stop")
    @Description("Sets the velocity of the Actor to zero.")
    public data class Stop(
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock

    @Serializable
    @SerialName("jumpTo")
    @Description("Moves the Actor to a position in the Scene at once.")
    public data class JumpTo(
        @Description("The horizontal position, where 0 is the center of the Scene.")
        @SerialName("x") val x: NumberValue = NumberValue.Fixed(0f),
        @Description("The vertical position, where 0 is the center of the Scene, positive downwards.")
        @SerialName("y") val y: NumberValue = NumberValue.Fixed(0f),
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock

    @Serializable
    @SerialName("bounceOffEdge")
    @Description("Turns the velocity of the Actor away from each edge of the Scene (or of the screen, when the Scene has no bounds) it is at, if it still moves towards it: in an edgeTouched Event, or anywhere else, where it does nothing away from the edges.")
    public data object BounceOffEdge : BlockDefinition

    @Serializable
    @SerialName("removeSelf")
    @Description("Removes the Actor from the Scene.")
    public data object RemoveSelf : BlockDefinition

    @Serializable
    @SerialName("bounceOffOther")
    @Description("Turns the velocity of the Actor away from the other Actor, along the axis it was hit on.")
    public data object BounceOffOther : BlockDefinition

    @Serializable
    @SerialName("removeOther")
    @Description("Removes the other Actor from the Scene.")
    public data object RemoveOther : BlockDefinition

    @Serializable
    @SerialName("setNumber")
    @Description("Sets a number Property of the type, or of a Manager type.")
    public data class SetNumber(
        @Description(PROPERTY_DESCRIPTION)
        @SerialName("property") override val property: String = "",
        @Description("The new value.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(0f),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") override val manager: String? = null,
    ) : PropertyBlock

    @Serializable
    @SerialName("changeNumber")
    @Description("Adds to a number Property of the type, or of a Manager type (or subtracts from it, with a negative amount).")
    public data class ChangeNumber(
        @Description(PROPERTY_DESCRIPTION)
        @SerialName("property") override val property: String = "",
        @Description("The amount added.")
        @SerialName("by") val by: NumberValue = NumberValue.Fixed(1f),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") override val manager: String? = null,
    ) : PropertyBlock

    @Serializable
    @SerialName("setText")
    @Description("Sets a text Property of the type, or of a Manager type.")
    public data class SetText(
        @Description(PROPERTY_DESCRIPTION)
        @SerialName("property") override val property: String = "",
        @Description("The new text, or a property text value.")
        @SerialName("value") val value: TextValue = TextValue.Fixed(""),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") override val manager: String? = null,
    ) : PropertyBlock

    @Serializable
    @SerialName("setToggle")
    @Description("Turns a toggle Property of the type, or of a Manager type, on or off.")
    public data class SetToggle(
        @Description(PROPERTY_DESCRIPTION)
        @SerialName("property") override val property: String = "",
        @Description("Whether it is on, or a property toggle value.")
        @SerialName("value") val value: ToggleValue = ToggleValue.Fixed(true),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") override val manager: String? = null,
    ) : PropertyBlock

    @Serializable
    @SerialName("setColorProperty")
    @Description("Sets a color Property of the type, or of a Manager type, to a color, or to another color Property's value.")
    public data class SetColorProperty(
        @Description(PROPERTY_DESCRIPTION)
        @SerialName("property") override val property: String = "",
        @Description("The color, as #RRGGBB, or #AARRGGBB when it isn't opaque, or a property color value.")
        @SerialName("value") val value: ColorValue = ColorValue.Fixed(0xFFFFFFFF),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") override val manager: String? = null,
    ) : PropertyBlock

    @Serializable
    @SerialName("addActor")
    @Description("Adds a new Actor of a block-built Actor type to the Scene, with that type's size and Property values, like one placed in the Scene editor. In a Manager type, the position is always relative to the center of the Scene.")
    public data class AddActor(
        @Description("The Actor type, or a member of the cast, which nothing adds while it is here, and which comes back if it was gone.")
        @SerialName("actorType") val actorType: ActorTypeValue = ActorTypeValue.Fixed(""),
        @Description("The horizontal position, positive to the right.")
        @SerialName("x") val x: NumberValue = NumberValue.Fixed(0f),
        @Description("The vertical position, positive downwards.")
        @SerialName("y") val y: NumberValue = NumberValue.Fixed(0f),
        @Description("True to place it relative to this Actor, false to place it relative to the center of the Scene. An edge value is the Scene's own either way.")
        @SerialName("isRelative") val isRelative: Boolean = true,
        @Description("What Properties of the new Actor start as instead, each named as a parameter; only for a type named here.")
        @SerialName("arguments") val arguments: List<BlockArgument> = emptyList(),
    ) : BlockDefinition

    @Serializable
    @SerialName("moveTowardsNearest")
    @Description("Sets the velocity of the Actor towards the nearest other Actor of an Actor type, at a speed. Does nothing if there is none.")
    public data class MoveTowardsNearest(
        @Description("The name of the Actor type or of a member of the cast, or a property Actor type value.")
        @SerialName("actorType") val actorType: ActorTypeValue = ActorTypeValue.Fixed(""),
        @Description("The speed, in scene units per second; a negative one moves away from that Actor instead. Not an edge.")
        @SerialName("speed") val speed: NumberValue = NumberValue.Fixed(200f),
    ) : BlockDefinition

    @Serializable
    @SerialName("moveTowardsOther")
    @Description("Sets the velocity of the Actor towards the other Actor, at a speed.")
    public data class MoveTowardsOther(
        @Description("The speed, in scene units per second; a negative one moves away from it instead. Not an edge.")
        @SerialName("speed") val speed: NumberValue = NumberValue.Fixed(200f),
    ) : BlockDefinition

    @Serializable
    @SerialName("startTimer")
    @Description("Starts one of the Actor's Timers, or starts it again from the beginning. When it finishes, the timerFinished Event of that Timer runs.")
    public data class StartTimer(
        @Description("The name of the Timer, like spawnEnemy: a letter, then letters and digits, starting lowercase. A Timer exists once a Block or an Event names it.")
        @Serializable(with = TimerNameSerializer::class)
        @SerialName("timer") override val timer: String = TimerNaming.DEFAULT_NAME,
        @Description("How long it takes, in seconds. A random number or a Property's value is worked out when the Block runs, and a repeating Timer keeps it for every round; for a new one each round, start the Timer again in its timerFinished Event instead.")
        @SerialName("seconds") val seconds: NumberValue = NumberValue.Fixed(1f),
        @Description("True to start it again each time it finishes, until a stopTimer Block stops it.")
        @SerialName("isRepeating") val isRepeating: Boolean = false,
    ) : TimerBlock

    @Serializable
    @SerialName("stopTimer")
    @Description("Stops one of the Actor's Timers, so that it doesn't finish.")
    public data class StopTimer(
        @Description("The name of the Timer, like spawnEnemy: a letter, then letters and digits, starting lowercase. A Timer exists once a Block or an Event names it.")
        @Serializable(with = TimerNameSerializer::class)
        @SerialName("timer") override val timer: String = TimerNaming.DEFAULT_NAME,
    ) : TimerBlock

    @Serializable
    @SerialName("switchState")
    @Description("Switches the Actor to another of its Actor type's states: the stateEnded Events of the one it was in run, then the stateStarted Events of the new one. Nothing happens when it is in that state already, but a state that carries an Actor (carriedActors) is handed the other Actor here, which it then carries instead, and nothing happens where there is no other Actor of its type. In a stateEnded Event, it picks the state that starts next instead.")
    public data class SwitchState(
        @Description("The state, one of the Actor type's states (its parent's too).")
        @SerialName("state") val state: String = "",
        @Description("In a decideState Event, the seconds this rule and the ones below it keep the Actor in the state once this rule switched it there, so it doesn't flicker at a threshold; a rule above it can still switch, and a switchState Block elsewhere ends it sooner. Left out, or 0, for none.")
        @SerialName("minimumSeconds") val minimumSeconds: NumberValue? = null,
    ) : BlockDefinition

    @Serializable
    @SerialName("goToScene")
    @Description("Removes every Actor from the game, but those of types with staysBetweenScenes, and adds the Actors of another Scene instead. Manager types keep their Property values. Going to the Scene already shown or being loaded does nothing; restartScene loads it again. From the next frame on, until the other Scene is there, the Actors that leave stand still, and so do those that stay if they, or another type of their family, are solid, in a collision Event on either side, or extend a Kotlin class with a collision mask of its own. Any other Actor that stays goes on, as Manager types do: one that asks in an Event that repeats runs all of that Event's Blocks on every frame until the other Scene is there (a life lost each time), so have the Actor that was hit ask, or change first what the Event checks.")
    public data class GoToScene(
        @Description("The Scene.")
        @SerialName("scene") val scene: SceneValue = SceneValue.Fixed(""),
    ) : BlockDefinition {
        public constructor(scene: String) : this(SceneValue.Fixed(scene))
    }

    @Serializable
    @SerialName("restartScene")
    @Description("Removes every Actor from the game, but those of types with staysBetweenScenes, and adds the Actors of the current Scene again, as they were placed. Manager types keep their Property values. From the next frame on, until the Scene is there, the Actors that leave stand still, and so do those that stay if they, or another type of their family, are solid, in a collision Event on either side, or extend a Kotlin class with a collision mask of its own. Any other Actor that stays goes on, as Manager types do: one that asks in an Event that repeats runs all of that Event's Blocks on every frame until the Scene is there (a life lost each time), so have the Actor that was hit ask, or change first what the Event checks.")
    public data object RestartScene : BlockDefinition

    @Serializable
    @SerialName("pauseGame")
    @Description("Pauses or resumes the game. While it is paused, Actors and Timers stop, and neither every frame nor key held Events run, nor the key pressed Events of Actor types, but those of Manager types still do, so a key can resume it.")
    public data class PauseGame(
        @Description("Whether it pauses the game, resumes it, or switches between the two.")
        @SerialName("action") val action: PauseAction = PauseAction.TOGGLE,
    ) : BlockDefinition

    @Serializable
    @SerialName("playSound")
    @Description("Plays a sound effect once. Several sounds, and the same sound several times, can play at once.")
    public data class PlaySound(
        @Description(SOUND_DESCRIPTION)
        @SerialName("sound") val sound: SoundValue = SoundValue.Fixed(""),
        @Description(VOLUME_DESCRIPTION)
        @SerialName("volume") val volume: NumberValue = NumberValue.Fixed(FULL_VOLUME),
    ) : BlockDefinition

    @Serializable
    @SerialName("playMusic")
    @Description("Plays music instead of the music that plays now (if it is the same music, it keeps playing). It pauses while the game's window isn't focused, and goes on when it is again.")
    public data class PlayMusic(
        @Description(MUSIC_DESCRIPTION)
        @SerialName("music") val music: MusicValue = MusicValue.Fixed(""),
        @Description("True to start it again each time it ends, false to play it once.")
        @SerialName("isLooping") val isLooping: Boolean = true,
        @Description(VOLUME_DESCRIPTION + " Playing the same music again changes it.")
        @SerialName("volume") val volume: NumberValue = NumberValue.Fixed(FULL_VOLUME),
    ) : BlockDefinition

    @Serializable
    @SerialName("stopMusic")
    @Description("Stops the music that plays, whether a playMusic Block or the Scene settings started it.")
    public data object StopMusic : BlockDefinition

    @Serializable
    @SerialName("setFrame")
    @Description("Shows a frame of the Actor's sprite, when its sprite is cut into frames; the animation goes on from there.")
    public data class SetFrame(
        @Description("The frame, from 0 for the first; one past the last shows the last.")
        @Serializable(with = WholeNumberValueSerializer::class)
        @SerialName("frame") val frame: NumberValue = NumberValue.Fixed(0f),
    ) : BlockDefinition

    @Serializable
    @SerialName("setAnimation")
    @Description("Sets how the Actor's sprite plays its frames, when it is cut into them. Actors start at speed 1, looping.")
    public data class SetAnimation(
        @Description("How fast the frames play: 1 for the sprite's own frames per second, 2 for twice as fast, 0 to stop on the frame shown, and below 0 to play backwards.")
        @SerialName("speed") val speed: NumberValue = NumberValue.Fixed(1f),
        @Description("Whether the animation starts over after its last frame, rather than stopping on it.")
        @SerialName("isLooping") val isLooping: Boolean = true,
    ) : BlockDefinition

    @Serializable
    @SerialName("setColor")
    @Description("Sets the color of the Actor, keeping its opacity: its shape is drawn in it, and its sprite tinted with it if the type tints its sprite. With several colors, one of them is picked at random each time the Block runs.")
    public data class SetColor(
        @Description("The colors, as #RRGGBB (opaque; the opacity Blocks set the opacity) or property color values: one, or up to $MAXIMUM_COLORS to pick one of at random.")
        @SerialName("colors") val colors: List<ColorValue> = listOf(ColorValue.Fixed(DEFAULT_COLOR)),
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock {
        public companion object {
            /** The most colors one Block picks from. */
            public const val MAXIMUM_COLORS: Int = 8

            /** The color a new Block sets. */
            public const val DEFAULT_COLOR: Long = 0xFFE05050
        }
    }

    @Serializable
    @SerialName("setOpacity")
    @Description("Sets the opacity of the Actor, which its shape or sprite is drawn with, tinted or not, on top of its color's own. Every Actor starts at 100.")
    public data class SetOpacity(
        @Description("The opacity, in percent: 100 is opaque, 0 invisible (an invisible Actor still collides). A number from 0 to 100; a random number or a Property's value is kept between them. Not an edge.")
        @SerialName("percent") val percent: NumberValue = NumberValue.Fixed(50f),
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock

    @Serializable
    @SerialName("changeOpacity")
    @Description("Adds to the opacity of the Actor in percent, or subtracts from it with a negative amount, kept between 0 and 100, so a few percent every frame fades it in or out.")
    public data class ChangeOpacity(
        @Description("The percent added, such as -10 to fade it a little. Not an edge.")
        @SerialName("by") val by: NumberValue = NumberValue.Fixed(-10f),
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock

    @Serializable
    @SerialName("setSize")
    @Description("Sets the width and height of the Actor in scene units, which its shape or sprite is drawn at and its collision mask follows (a circle's as an oval). It grows or shrinks around its pivot (its middle, or its sprite's origin), and its scale still applies on top.")
    public data class SetSize(
        @Description("The width in scene units, 0 or more. Not an edge.")
        @SerialName("width") val width: NumberValue = NumberValue.Fixed(DEFAULT_SIZE),
        @Description("The height in scene units, 0 or more. Not an edge.")
        @SerialName("height") val height: NumberValue = NumberValue.Fixed(DEFAULT_SIZE),
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock

    @Serializable
    @SerialName("setScale")
    @Description("Sets the scale of the Actor, the same across and down, which it is drawn and collides at around its pivot: 1 is its size, 2 twice as large, 0.5 half.")
    public data class SetScale(
        @Description("The scale, 0 or more. Not an edge.")
        @SerialName("scale") val scale: NumberValue = NumberValue.Fixed(2f),
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock

    @Serializable
    @SerialName("changeScale")
    @Description("Adds to the scale of the Actor across and down, or subtracts from it with a negative amount, kept at 0 or more, so a little every frame grows or shrinks it.")
    public data class ChangeScale(
        @Description("What is added to the scale, such as 0.1, or -0.1 to shrink it. Not an edge.")
        @SerialName("by") val by: NumberValue = NumberValue.Fixed(0.1f),
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("onOther") override val onOther: Boolean = false,
    ) : ActingBlock

    @Serializable
    @SerialName("animate")
    @Description("Takes the Actor's scale, opacity, color, or position from a start to an end over some seconds, and can remove the Actor at the end. One animation per value: another animate Block of it starts over. It sets the value every frame before the Events run, so Blocks in Events win. The collision mask scales with the Actor.")
    public data class Animate(
        @Description("What it changes.")
        @SerialName("value") val value: AnimatedValue = AnimatedValue.Scale(),
        @Description("How long it takes, in seconds. Not an edge.")
        @SerialName("seconds") val seconds: NumberValue = NumberValue.Fixed(0.5f),
        @Description("How it speeds up and slows down.")
        @SerialName("easing") val easing: AnimationEasing = AnimationEasing.EASE_OUT,
        @Description("Removes the Actor at the end.")
        @SerialName("removesActor") val removesActor: Boolean = false,
    ) : BlockDefinition

    @Serializable
    @SerialName("if")
    @Description("Runs the Blocks after it, up to the matching else or end Block, only when its condition is true. An if Block without an end runs to the end of the Event.")
    public data class If(
        @Description("What it checks.")
        @SerialName("condition") override val condition: ConditionDefinition = ConditionDefinition.Chance(),
        @Description("In everyFrame, the seconds between checks; 0 for every frame. Left out, 0.25 if it uses a @BlockSentence with isExpensive = true.")
        @SerialName("checkedEvery") val checkedEvery: NumberValue? = null,
        @Description("Runs the Blocks only when its condition is true and wasn't the last time the Block ran (the first time counting as false), so once each time it becomes true, like When hp is 0 or less; else runs every other time. Only in everyFrame, outside repeat and withActors sections; inside an if section, or in an Event limited to a state, it compares with the last frame it ran on, however long ago, so it fires as the section starts running only if it was false when the section last ran.")
        @EncodeDefault(EncodeDefault.Mode.NEVER) @SerialName("whenBecomesTrue") val whenBecomesTrue: Boolean = false,
    ) : ConditionBlock

    @Serializable
    @SerialName("else")
    @Description("Between an if Block and its end: the Blocks after it run only when the if Block's condition is false.")
    public data object Else : BlockDefinition

    @Serializable
    @SerialName("repeat")
    @Description("Runs the Blocks after it, up to the matching end Block, a number of times.")
    public data class Repeat(
        @Description("How many times, from 0.")
        @Serializable(with = WholeNumberValueSerializer::class)
        @SerialName("times") val times: NumberValue = NumberValue.Fixed(3f),
    ) : BlockDefinition

    @Serializable
    @SerialName("withActors")
    @Description("Runs the Blocks after it, up to the matching end Block, for other Actors of a type, each as the other Actor: they can remove it, send to it, and use its Properties.")
    @FieldsTogether("which name")
    public data class WithActors(
        @Description("The Actor type, its children's Actors included, or a member of the cast, with every.")
        @SerialName("actorType") val actorType: String = "",
        @Description("Which of its Actors.")
        @SerialName("which") val which: WhichActors = WhichActors.EVERY,
        @Description("For named: the Actors' name, or a property text value.")
        @SerialName("name") val name: TextValue? = null,
    ) : BlockDefinition

    @Serializable
    @SerialName("end")
    @Description("Ends the Blocks of the closest if, repeat, or withActors Block before it that isn't ended yet.")
    public data object End : BlockDefinition

    @Serializable
    @SerialName("callBlock")
    @Description("Runs a custom Block (a customBlock Event) here, giving its parameters values: one of the type's own or inherited, or a Manager type's in manager. A parameter left out gets its initialValue.")
    public data class CallBlock(
        @Description("The name of the custom Block, or the full name of a Kotlin function with a @BlockSentence.")
        @SerialName("block") override val block: String = "",
        @Description("The Manager type whose custom Block it calls, or left out for the type's own (or, in an Actor type, one it inherits).")
        @SerialName("manager") override val manager: String? = null,
        @Description("At most one per parameter.")
        @SerialName("arguments") override val arguments: List<BlockArgument> = emptyList(),
    ) : BlockDefinition, CallsCustomBlock

    @Serializable
    @SerialName("sendEvent")
    @Description("Sends one of the project's custom Events, giving its parameters values, to whoever it names: every type with a customEvent Event for it reacts at once, before the next Block runs (from an addedToScene Event, once every Actor added with it ran its own and the game isn't paused). A parameter left out gets its initialValue.")
    @FieldsTogether("to actorType")
    public data class SendEvent(
        @Description("The name of the custom Event.")
        @SerialName("event") val event: String = "",
        @Description("Who receives it.")
        @SerialName("to") val to: EventReceivers = EventReceivers.EVERYONE,
        @Description("The Actor type whose Actors receive it, or the member of the cast that does, for actorsOfType only.")
        @SerialName("actorType") val actorType: String? = null,
        @Description("At most one per parameter.")
        @SerialName("arguments") val arguments: List<BlockArgument> = emptyList(),
    ) : BlockDefinition

    @Serializable
    @SerialName("resultNumber")
    @Description("Ends a customBlock whose result is a number, working out value.")
    public data class ResultNumber(
        @Description("The number.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(0f),
    ) : BlockDefinition

    @Serializable
    @SerialName("resultText")
    @Description("Ends a customBlock whose result is a text, working out value.")
    public data class ResultText(
        @Description("The text.")
        @SerialName("value") val value: TextValue = TextValue.Fixed(""),
    ) : BlockDefinition

    @Serializable
    @SerialName("resultToggle")
    @Description("Ends a customBlock whose result is a toggle, working out value; in an if Block to work it out from a condition.")
    public data class ResultToggle(
        @Description("True for on, false for off, or a property toggle value.")
        @SerialName("value") val value: ToggleValue = ToggleValue.Fixed(true),
    ) : BlockDefinition

    @Serializable
    @SerialName("log")
    @Description("Writes a line to Kubriko Creator's console while the game runs, with the type as its source. The way to see what happens in the game: println doesn't reach the console.")
    public data class Log(
        @Description("The text of the line. {name} is replaced by the value of the Property called name, and {Other.name} by a Property of the Manager type Other, as in \"Score: {Game.score}\".")
        @SerialName("message") val message: String = "",
    ) : TemplateBlock

    @Serializable
    @SerialName("kotlin")
    @Description("Kotlin statements inserted verbatim into the Event, in a scope of their own, for anything the other Blocks can't express. In scope: the type's Properties (number Properties are Floats), actorManager, and viewportManager, and in an Actor type also velocity (a SceneOffset in scene units per second), body (the BoxBody of the Actor), color, and opacity (a Float from 0 to 1). Also deltaTimeInMilliseconds (an Int) in every-frame, key-held, edge-touched, left-the-Scene, and Timer Events, kubriko in added-to-the-Scene and game-started Events, and other (the other Actor) where there is one. `return` ends this Event's Blocks, and those of the type's later Events of the same kind; in a customBlock with a result, it returns one. Leading import lines become imports of the generated file. println doesn't reach the console; use the log Block (Logger.log reaches it only from the desktop).")
    public data class Kotlin(
        @Description("The Kotlin statements.")
        @SerialName("code") val code: String = "",
    ) : BlockDefinition
}
