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
 * A place in the Scene a Block takes: a point, where the Actor started, or an Actor or a Marker, which the Block follows as
 * it moves.
 * Every place field of every Block is one, so any of them can be any of these. Where a place measures from the Actor, only
 * Actor types have it.
 */
@Serializable
@Description("A place in the Scene; type says which.")
public sealed interface PlaceValue {

    @Serializable
    @SerialName("point")
    @Description("A point in the Scene, worked out as the Block starts.")
    public data class Point(
        @Description("The horizontal position, where 0 is the center of the Scene.")
        @SerialName("x") val x: NumberValue = NumberValue.Fixed(0f),
        @Description("The vertical position, where 0 is the center of the Scene, positive downwards.")
        @SerialName("y") val y: NumberValue = NumberValue.Fixed(0f),
    ) : PlaceValue

    @Serializable
    @SerialName("start")
    @Description("Where the Actor was when it was added to the Scene.")
    public data object Start : PlaceValue

    @Serializable
    @SerialName("other")
    @Description("The other Actor, followed as it moves; nowhere while there is none, or once it is removed.")
    public data object Other : PlaceValue

    @Serializable
    @SerialName("nearest")
    @Description("The nearest other Actor of an Actor type (inheriting types included, removed ones not) as the Block starts, followed as it moves; nowhere while there is none, or once it is removed.")
    public data class Nearest(
        @Description("The name of the Actor type. Always give one: left out or empty, it is nowhere.")
        @SerialName("actorType") val actorType: String = "",
    ) : PlaceValue

    @Serializable
    @SerialName("marker")
    @Description("The nearest Marker of a name (a point Scenes place, which only the editor shows) as the Block starts; nowhere while there is none, or once it is removed with its Scene.")
    public data class Marker(
        @Description("The Marker's name, a text value. Always give one: left out or empty, it is nowhere.")
        @SerialName("name") val name: TextValue = TextValue.Fixed(""),
    ) : PlaceValue
}

/**
 * [this] place, the nearest Actor of [newName] instead if it is the nearest of [oldName].
 */
public fun PlaceValue.withActorTypeRenamed(oldName: String, newName: String): PlaceValue =
    if (this is PlaceValue.Nearest && actorType == oldName) copy(actorType = newName) else this
