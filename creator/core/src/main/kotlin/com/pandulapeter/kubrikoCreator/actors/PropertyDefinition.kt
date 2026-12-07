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
import com.pandulapeter.kubrikoCreator.schema.SummarizedSchema
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A value each Actor of a block-built Actor type keeps, like its score or a name: a property of the generated class,
 * saved with the Actor in the Scene and editable per Actor in the Scene editor. Blocks change it while the game runs.
 */
@Serializable
@Description("A value each Actor of the type keeps (like a score), saved in the Scene and editable per Actor there. The type property says what kind of value it is.")
@SummarizedSchema(
    "Its kind, with name (a lowercase letter, then letters and numbers, also its name in Kotlin) and initialValue (what it starts as, unless a Scene says " +
        "otherwise; left out for its kind's default): a number, a text, a toggle (true or false), a color (#RRGGBB, or #AARRGGBB when it isn't opaque), " +
        "an actorType (an Actor type's name, or empty for none), a sound or music file (its path from composeResources, or empty for none), " +
        "a numberList or textList (an array; only Properties), " +
        "or, only as a custom Block's parameter, a scene (a Scene's name) or a key.",
)
public sealed interface PropertyDefinition {

    /**
     * Also the name of the Kotlin property, and its key in the Scene.
     */
    public val name: String

    public fun withName(name: String): PropertyDefinition

    @Serializable
    @SerialName("number")
    @Description("A number.")
    public data class Number(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") val initialValue: Float = 0f,
    ) : PropertyDefinition {
        override fun withName(name: String): Number = copy(name = name)
    }

    @Serializable
    @SerialName("text")
    @Description("A piece of text.")
    public data class Text(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") val initialValue: String = "",
    ) : PropertyDefinition {
        override fun withName(name: String): Text = copy(name = name)
    }

    @Serializable
    @SerialName("toggle")
    @Description("Either on (true) or off (false).")
    public data class Toggle(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") val initialValue: Boolean = false,
    ) : PropertyDefinition {
        override fun withName(name: String): Toggle = copy(name = name)
    }

    @Serializable
    @SerialName("color")
    @Description("A color, as #RRGGBB, or #AARRGGBB when it isn't opaque.")
    public data class Color(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") @Serializable(with = HexColorSerializer::class) val initialValue: Long = 0xFFFFFFFF,
    ) : PropertyDefinition {
        override fun withName(name: String): Color = copy(name = name)
    }

    @Serializable
    @SerialName("actorType")
    @Description("An Actor type's name, or empty for none.")
    public data class ActorType(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") val initialValue: String = "",
    ) : PropertyDefinition {
        override fun withName(name: String): ActorType = copy(name = name)
    }

    @Serializable
    @SerialName("sound")
    @Description("A sound file's path, or empty for none.")
    public data class Sound(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") override val initialValue: String = "",
    ) : AudioFile {
        override fun withName(name: String): Sound = copy(name = name)

        override fun withInitialValue(initialValue: String): Sound = copy(initialValue = initialValue)
    }

    @Serializable
    @SerialName("music")
    @Description("A music file's path, or empty for none.")
    public data class Music(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") override val initialValue: String = "",
    ) : AudioFile {
        override fun withName(name: String): Music = copy(name = name)

        override fun withInitialValue(initialValue: String): Music = copy(initialValue = initialValue)
    }

    @Serializable
    @SerialName("scene")
    @Description("A Scene's name, or empty for none. Only a custom Block's parameter.")
    public data class Scene(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") val initialValue: String = "",
    ) : PropertyDefinition {
        override fun withName(name: String): Scene = copy(name = name)
    }

    @Serializable
    @SerialName("key")
    @Description("A key. Only a custom Block's parameter.")
    public data class Key(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") val initialValue: KeyChoice = KeyChoice.SPACE,
    ) : PropertyDefinition {
        override fun withName(name: String): Key = copy(name = name)
    }

    @Serializable
    @SerialName("numberList")
    @Description("A list of numbers. Not a custom Block's parameter.")
    public data class NumberList(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") val initialValue: List<Float> = emptyList(),
    ) : PropertyDefinition {
        override fun withName(name: String): NumberList = copy(name = name)
    }

    @Serializable
    @SerialName("textList")
    @Description("A list of texts. Not a custom Block's parameter.")
    public data class TextList(
        @Description(NAME_DESCRIPTION)
        @SerialName("name") override val name: String,
        @Description(INITIAL_VALUE_DESCRIPTION)
        @SerialName("initialValue") val initialValue: List<String> = emptyList(),
    ) : PropertyDefinition {
        override fun withName(name: String): TextList = copy(name = name)
    }

    /**
     * An Actor a hand-written function takes ([KotlinWord]), which no Property or parameter in a file is.
     */
    @Serializable(with = ActorParameterSerializer::class)
    public data class Actor(
        override val name: String,
    ) : PropertyDefinition {
        override fun withName(name: String): Actor = copy(name = name)
    }

    /**
     * A place a hand-written function takes as a `SceneOffset` ([KotlinWord]), which no Property or parameter in a file is.
     */
    @Serializable(with = PlaceParameterSerializer::class)
    public data class Place(
        override val name: String,
    ) : PropertyDefinition {
        override fun withName(name: String): Place = copy(name = name)
    }

    /**
     * A [Sound] or [Music] Property, which starts as the file at [initialValue] (from `composeResources`), or as none
     * when it is empty.
     */
    public sealed interface AudioFile : PropertyDefinition {
        public val initialValue: String

        public fun withInitialValue(initialValue: String): AudioFile
    }
}

private const val NAME_DESCRIPTION = "Its name, also in Kotlin: a lowercase letter, then letters and numbers."
private const val INITIAL_VALUE_DESCRIPTION = "What each Actor starts with, unless its Scene says otherwise."
