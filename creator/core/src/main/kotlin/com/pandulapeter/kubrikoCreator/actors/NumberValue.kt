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
 * A number a Block takes: a fixed number, a random number between two, the value of a number Property, an item of a list Property or how many it has, where an edge of
 * the Scene is, a random number between two edges, what a custom Block works out, how long an Actor has been in its state, or what the Actor senses of
 * the Actors around it ([Sensing]). Every number field of every Block is one, so any of them can be any
 * of these, worked out each time the Block runs.
 *
 * A fixed number is written as a bare JSON number, as every number field was before it could be anything else, and the
 * others as objects naming their kind in `type` ([NumberValueSerializer]).
 */
@Serializable(with = NumberValueSerializer::class)
public sealed interface NumberValue {

    /**
     * The same number every time.
     */
    public data class Fixed(val value: Float) : NumberValue

    @Serializable
    @SerialName("random")
    @Description("A random number from from up to to, drawn anew each time the Block runs; a whole one can also be to itself.")
    public data class Random(
        @Description("The smallest number it can be.")
        @SerialName("from") val from: Float = 0f,
        @Description("The largest number it can be.")
        @SerialName("to") val to: Float = 1f,
        @Description("True for whole numbers only. A field that only takes whole numbers draws whole numbers either way.")
        @SerialName("isWhole") val isWhole: Boolean = false,
    ) : NumberValue

    @Serializable
    @SerialName("property")
    @Description("The value of a number Property, of the type itself or of a Manager type, as it is when the Block runs.")
    public data class Property(
        @Description("The name of one of the number Properties of the type itself, or of the Manager type in manager.")
        @SerialName("property") val property: String = "",
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : NumberValue

    @Serializable
    @SerialName("item")
    @Description("The item at a position of a number list Property, or 0 where it has none.")
    public data class Item(
        @Description("The number list Property\'s name.")
        @SerialName("property") val property: String = "",
        @Description("Which item, counting from 0.")
        @SerialName("position") @Serializable(with = WholeNumberValueSerializer::class) val position: NumberValue = Fixed(0f),
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : NumberValue

    @Serializable
    @SerialName("count")
    @Description("How many items a number list or text list Property has.")
    public data class Count(
        @Description("The list Property\'s name.")
        @SerialName("property") val property: String = "",
        @Description(MANAGER_DESCRIPTION)
        @SerialName("manager") val manager: String? = null,
    ) : NumberValue

    @Serializable
    @SerialName("edge")
    @Description("Where an edge of the Scene's bounds is (of the screen while the Scene has none, as the edge Event decides), plus offset, as it is when the Block runs; an Actor added from this one still goes to the edge itself.")
    public data class Edge(
        @Description("Which edge: left or right for an x, top or bottom for a y.")
        @SerialName("edge") val edge: SceneEdge = SceneEdge.LEFT,
        @Description("Added to where the edge is: positive is right or down, negative left or up.")
        @SerialName("offset") val offset: Float = 0f,
    ) : NumberValue

    @Serializable
    @SerialName("betweenEdges")
    @Description("A random number between two edges of the Scene's bounds (of the screen while the Scene has none), each plus its offset, drawn anew each time the Block runs.")
    public data class BetweenEdges(
        @Description("The edge one end is at: left or right for an x, top or bottom for a y, as the to edge.")
        @SerialName("from") val from: SceneEdge = SceneEdge.LEFT,
        @Description("Added to where the from edge is: positive is right or down, negative left or up.")
        @SerialName("fromOffset") val fromOffset: Float = 0f,
        @Description("The edge the other end is at, on the same axis as the from edge.")
        @SerialName("to") val to: SceneEdge = SceneEdge.RIGHT,
        @Description("Added to where the to edge is: positive is right or down, negative left or up.")
        @SerialName("toOffset") val toOffset: Float = 0f,
    ) : NumberValue

    @Serializable
    @SerialName("result")
    @Description("What a customBlock whose result is a number works out, called each time the Block runs.")
    public data class Result(
        @Description("As callBlock's.")
        @SerialName("block") override val block: String = "",
        @Description("As callBlock's.")
        @SerialName("manager") override val manager: String? = null,
        @Description("As callBlock's.")
        @SerialName("arguments") override val arguments: List<BlockArgument> = emptyList(),
    ) : NumberValue, CallsCustomBlock {
        override val readsResult: CustomBlockResult get() = CustomBlockResult.NUMBER

        public fun withCall(call: CustomBlockCall): Result = Result(call.block, call.manager, call.arguments)
    }

    @Serializable
    @SerialName("timeInState")
    @Description("How many seconds the Actor, or the other Actor, has been in the state it is in, as it is when the Block runs; 0 for one of a type without states. Only Actor types have it for the Actor itself.")
    public data class TimeInState(
        @Description("Leave out for the Actor itself. Otherwise the Actor type the other Actor has to be of (or inherit from), whose time it reads; 0 while it is of another.")
        @SerialName("actorType") val actorType: String? = null,
    ) : NumberValue

    /**
     * What an Actor senses of the Actors around it: only Actor types have it, since it is measured from where the Actor is.
     */
    public sealed interface Sensing : NumberValue {
        /**
         * The Actor type whose nearest Actor it measures to, or whose Actors it counts; null for the other Actor.
         */
        public val sensedType: String?
    }

    @Serializable
    @SerialName("distanceTo")
    @Description("The distance from the Actor's position to the nearest other Actor's of an Actor type (inheriting types included, removed ones not), or to the other Actor's, as it is when the Block runs; endlessly far (Float.MAX_VALUE) while there is none. Only Actor types have it.")
    public data class DistanceTo(
        @Description("The Actor type whose nearest Actor it measures to. Leave out for the other Actor; empty, it measures to none.")
        @SerialName("actorType") val actorType: String? = null,
    ) : Sensing {
        override val sensedType: String? get() = actorType
    }

    @Serializable
    @SerialName("directionTo")
    @Description("The direction from the Actor's position towards the nearest other Actor of an Actor type (inheriting types included, removed ones not), or towards the other Actor, in degrees from 0 up to 360: 0 is right, 90 is down, 180 is left, and 270 is up, as Move in a direction takes it; 0 while there is none. Only Actor types have it.")
    public data class DirectionTo(
        @Description("The Actor type whose nearest Actor it is the direction towards. Leave out for the other Actor; empty, it is towards none.")
        @SerialName("actorType") val actorType: String? = null,
    ) : Sensing {
        override val sensedType: String? get() = actorType
    }

    @Serializable
    @SerialName("actorsWithin")
    @Description("How many other Actors of an Actor type (inheriting types included, removed ones not) are within a distance of the Actor, between their positions, as it is when the Block runs. Only Actor types have it.")
    public data class ActorsWithin(
        @Description("The Actor type whose Actors it counts. Always give one: left out or empty, it counts none.")
        @SerialName("actorType") val actorType: String = "",
        @Description("The distance, in scene units. Not an edge.")
        @SerialName("distance") val distance: NumberValue = Fixed(100f),
    ) : Sensing {
        override val sensedType: String get() = actorType
    }
}

/**
 * [this] value reading the Property [newName] instead, if it reads [oldName] of [manager] (the type's own one, if null).
 */
internal fun NumberValue.withPropertyRenamed(oldName: String, newName: String, manager: String?) =
    if (propertyReference?.let { it.manager == manager && it.name == oldName } == true) withPropertyReference(manager, newName) else this

/**
 * [this] value reading its Property from the Manager type [newName] instead, if it reads one of [oldName].
 */
internal fun NumberValue.withManagerRenamed(oldName: String, newName: String) =
    propertyReference?.takeIf { it.manager == oldName }?.let { withPropertyReference(newName, it.name) } ?: this

/**
 * [this] value reading the Property called [name] of [manager] instead, if it reads one.
 */
internal fun NumberValue.withPropertyReference(manager: String?, name: String) = when (this) {
    is NumberValue.Property -> copy(property = name, manager = manager)
    is NumberValue.Item -> copy(property = name, manager = manager)
    is NumberValue.Count -> copy(property = name, manager = manager)
    is NumberValue.Fixed, is NumberValue.Random, is NumberValue.Edge, is NumberValue.BetweenEdges, is NumberValue.Result, is NumberValue.TimeInState, is NumberValue.Sensing -> this
}

/**
 * The Property [this] value reads, if it reads one.
 */
public val NumberValue.propertyReference: PropertyReference?
    get() = when (this) {
        is NumberValue.Property -> PropertyReference(property, PropertyKind.NUMBER, manager)
        is NumberValue.Item -> PropertyReference(property, PropertyKind.NUMBER_LIST, manager)
        is NumberValue.Count -> PropertyReference.ofAnyList(property, manager)
        is NumberValue.Fixed, is NumberValue.Random, is NumberValue.Edge, is NumberValue.BetweenEdges, is NumberValue.Result, is NumberValue.TimeInState, is NumberValue.Sensing -> null
    }

/**
 * Whether every number [this] value names is finite: one that isn't would generate code that doesn't compile.
 */
public val NumberValue.isFinite: Boolean
    get() = when (this) {
        is NumberValue.Fixed -> value.isFinite()
        is NumberValue.Random -> from.isFinite() && to.isFinite()
        is NumberValue.Property, is NumberValue.Item, is NumberValue.Count, is NumberValue.Result, is NumberValue.TimeInState, is NumberValue.DistanceTo, is NumberValue.DirectionTo -> true
        is NumberValue.ActorsWithin -> distance.isFinite
        is NumberValue.Edge -> offset.isFinite()
        is NumberValue.BetweenEdges -> fromOffset.isFinite() && toOffset.isFinite()
    }

/**
 * Whether [this] value reads where the edges of the Scene are.
 */
public val NumberValue.readsEdges: Boolean
    get() = this is NumberValue.Edge || this is NumberValue.BetweenEdges

/**
 * Whether [this] value reads an edge that isn't a position on [axis], as the top edge in an x position.
 */
public fun NumberValue.readsEdgeAcross(axis: Axis): Boolean = when (this) {
    is NumberValue.Edge -> edge.axis != axis
    is NumberValue.BetweenEdges -> from.axis != axis || to.axis != axis
    is NumberValue.Fixed, is NumberValue.Random, is NumberValue.Property, is NumberValue.Item, is NumberValue.Count, is NumberValue.Result, is NumberValue.TimeInState, is NumberValue.Sensing -> false
}

/**
 * Whether the x and y of a position or a velocity read only edges of their own axes.
 */
public fun areEdgesAlong(x: NumberValue, y: NumberValue): Boolean = !x.readsEdgeAcross(Axis.HORIZONTAL) && !y.readsEdgeAcross(Axis.VERTICAL)
