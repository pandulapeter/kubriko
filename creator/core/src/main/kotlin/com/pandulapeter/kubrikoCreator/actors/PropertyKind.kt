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

/**
 * The kinds of Property, in the order the editor offers them, with the Kotlin type each one becomes.
 *
 * @param defaultName What a new Property of this kind is called, unless the Actor type has one by that name already.
 * @param savedType The type a saved state keeps it as, when it isn't [kotlinType]: a Compose `Color` is saved through
 *   Kubriko's serializer for it.
 */
public enum class PropertyKind(
    internal val kotlinType: String,
    public val defaultName: String,
    public val create: (name: String) -> PropertyDefinition,
    internal val savedType: String = kotlinType,
) {
    NUMBER("Float", "value", { PropertyDefinition.Number(it) }),
    TEXT("String", "label", { PropertyDefinition.Text(it) }),
    TOGGLE("Boolean", "isOn", { PropertyDefinition.Toggle(it) }),
    COLOR("Color", "tint", { PropertyDefinition.Color(it) }, savedType = "SerializableColor"),
    ACTOR_TYPE("String", "actorType", { PropertyDefinition.ActorType(it) }),
    SOUND("String", "sound", { PropertyDefinition.Sound(it) }),
    MUSIC("String", "music", { PropertyDefinition.Music(it) }),
    SCENE("String", "scene", { PropertyDefinition.Scene(it) }),
    KEY("Key", "hotkey", { PropertyDefinition.Key(it) }),
    NUMBER_LIST("List<Float>", "numbers", { PropertyDefinition.NumberList(it) }),
    TEXT_LIST("List<String>", "texts", { PropertyDefinition.TextList(it) }),
    ACTOR("Actor", "actor", { PropertyDefinition.Actor(it) }),
    PLACE("SceneOffset", "place", { PropertyDefinition.Place(it) });

    /**
     * Whether a type's Property can be of this kind, rather than only a parameter.
     */
    public val isPropertyKind: Boolean get() = this != SCENE && this != KEY && this != ACTOR && this != PLACE

    /**
     * Whether a Property of this kind holds several values.
     */
    public val isList: Boolean get() = this == NUMBER_LIST || this == TEXT_LIST

    public companion object {

        public fun of(property: PropertyDefinition): PropertyKind = when (property) {
            is PropertyDefinition.Number -> NUMBER
            is PropertyDefinition.Text -> TEXT
            is PropertyDefinition.Toggle -> TOGGLE
            is PropertyDefinition.Color -> COLOR
            is PropertyDefinition.ActorType -> ACTOR_TYPE
            is PropertyDefinition.Sound -> SOUND
            is PropertyDefinition.Music -> MUSIC
            is PropertyDefinition.Scene -> SCENE
            is PropertyDefinition.Key -> KEY
            is PropertyDefinition.NumberList -> NUMBER_LIST
            is PropertyDefinition.TextList -> TEXT_LIST
            is PropertyDefinition.Actor -> ACTOR
            is PropertyDefinition.Place -> PLACE
        }
    }
}
