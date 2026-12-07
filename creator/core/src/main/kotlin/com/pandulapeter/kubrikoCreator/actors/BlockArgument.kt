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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a call ([BlockDefinition.CallBlock]) gives one parameter of the custom Block it calls, of the parameter's kind, worked
 * out in the caller (so a Property it reads is the caller's) each time the call runs.
 */
@Serializable
@Description("A value for one parameter; one left out gets its initialValue.")
public sealed interface BlockArgument {

    /**
     * The name of the parameter.
     */
    public val parameter: String

    /**
     * The kind of parameter it is for.
     */
    public val kind: PropertyKind

    public fun withParameter(parameter: String): BlockArgument

    @Serializable
    @SerialName("number")
    @Description("A number parameter's value.")
    public data class Number(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("The number.")
        @SerialName("value") val value: NumberValue = NumberValue.Fixed(0f),
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.NUMBER

        override fun withParameter(parameter: String): Number = copy(parameter = parameter)
    }

    @Serializable
    @SerialName("text")
    @Description("A text parameter's value.")
    public data class Text(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("The text.")
        @SerialName("value") val value: TextValue = TextValue.Fixed(""),
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.TEXT

        override fun withParameter(parameter: String): Text = copy(parameter = parameter)
    }

    @Serializable
    @SerialName("toggle")
    @Description("A toggle parameter's value.")
    public data class Toggle(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("Whether it is on.")
        @SerialName("value") val value: ToggleValue = ToggleValue.Fixed(false),
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.TOGGLE

        override fun withParameter(parameter: String): Toggle = copy(parameter = parameter)
    }

    @Serializable
    @SerialName("color")
    @Description("A color parameter's value.")
    public data class Color(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("The color.")
        @SerialName("value") val value: ColorValue = ColorValue.Fixed(0xFFFFFFFF),
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.COLOR

        override fun withParameter(parameter: String): Color = copy(parameter = parameter)
    }

    @Serializable
    @SerialName("actorType")
    @Description("An Actor type parameter's value.")
    public data class ActorType(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("The Actor type.")
        @SerialName("value") val value: ActorTypeValue = ActorTypeValue.Fixed(""),
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.ACTOR_TYPE

        override fun withParameter(parameter: String): ActorType = copy(parameter = parameter)
    }

    @Serializable
    @SerialName("sound")
    @Description("A sound parameter's value.")
    public data class Sound(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("The sound.")
        @SerialName("value") val value: SoundValue = SoundValue.Fixed(""),
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.SOUND

        override fun withParameter(parameter: String): Sound = copy(parameter = parameter)
    }

    @Serializable
    @SerialName("music")
    @Description("A music parameter's value.")
    public data class Music(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("The music.")
        @SerialName("value") val value: MusicValue = MusicValue.Fixed(""),
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.MUSIC

        override fun withParameter(parameter: String): Music = copy(parameter = parameter)
    }

    @Serializable
    @SerialName("scene")
    @Description("A Scene parameter's value.")
    public data class Scene(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("The Scene.")
        @SerialName("value") val value: SceneValue = SceneValue.Fixed(""),
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.SCENE

        override fun withParameter(parameter: String): Scene = copy(parameter = parameter)
    }

    @Serializable
    @SerialName("key")
    @Description("A key parameter's value.")
    public data class Key(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("The key.")
        @SerialName("value") val value: KeyValue = KeyValue.Fixed(KeyChoice.SPACE),
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.KEY

        override fun withParameter(parameter: String): Key = copy(parameter = parameter)
    }

    @Serializable
    @SerialName("actor")
    @Description("An Actor parameter's value, which only a hand-written Kotlin function has.")
    public data class Actor(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("The Actor.")
        @SerialName("value") val value: ActorValue = ActorValue.THIS,
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.ACTOR

        override fun withParameter(parameter: String): Actor = copy(parameter = parameter)
    }

    @Serializable
    @SerialName("place")
    @Description("A place parameter's value, which only a hand-written Kotlin function taking a SceneOffset has: worked out each time the call runs, where the Actor is for a nearest Actor of a type that isn't there.")
    public data class Place(
        @Description(PARAMETER_DESCRIPTION)
        @SerialName("parameter") override val parameter: String,
        @Description("The place.")
        @SerialName("value") val value: PlaceValue = PlaceValue.Point(),
    ) : BlockArgument {
        override val kind: PropertyKind get() = PropertyKind.PLACE

        override fun withParameter(parameter: String): Place = copy(parameter = parameter)
    }

    public companion object {

        /**
         * The kinds a custom Block's parameter can be.
         */
        public val PARAMETER_KINDS: List<PropertyKind> = listOf(
            PropertyKind.NUMBER,
            PropertyKind.TEXT,
            PropertyKind.TOGGLE,
            PropertyKind.COLOR,
            PropertyKind.ACTOR_TYPE,
            PropertyKind.SOUND,
            PropertyKind.MUSIC,
            PropertyKind.SCENE,
            PropertyKind.KEY,
        )

        /**
         * An argument for [parameter] holding the value it has when a call leaves it out, or null for a kind a custom Block's
         * parameter can't be.
         */
        public fun defaultOf(parameter: PropertyDefinition): BlockArgument? = when (parameter) {
            is PropertyDefinition.Number -> Number(parameter.name, NumberValue.Fixed(parameter.initialValue))
            is PropertyDefinition.Text -> Text(parameter.name, TextValue.Fixed(parameter.initialValue))
            is PropertyDefinition.Toggle -> Toggle(parameter.name, ToggleValue.Fixed(parameter.initialValue))
            is PropertyDefinition.Color -> Color(parameter.name, ColorValue.Fixed(parameter.initialValue))
            is PropertyDefinition.ActorType -> ActorType(parameter.name, ActorTypeValue.Fixed(parameter.initialValue))
            is PropertyDefinition.Sound -> Sound(parameter.name, SoundValue.Fixed(parameter.initialValue))
            is PropertyDefinition.Music -> Music(parameter.name, MusicValue.Fixed(parameter.initialValue))
            is PropertyDefinition.Scene -> Scene(parameter.name, SceneValue.Fixed(parameter.initialValue))
            is PropertyDefinition.Key -> Key(parameter.name, KeyValue.Fixed(parameter.initialValue))
            is PropertyDefinition.Place -> Place(parameter.name)
            is PropertyDefinition.NumberList, is PropertyDefinition.TextList, is PropertyDefinition.Actor -> null
        }
    }
}

/**
 * The text [this] always gives, or null if it gives anything else.
 */
public val BlockArgument.fixedText: String?
    get() = ((this as? BlockArgument.Text)?.value as? TextValue.Fixed)?.text

private const val PARAMETER_DESCRIPTION = "The parameter's name."
