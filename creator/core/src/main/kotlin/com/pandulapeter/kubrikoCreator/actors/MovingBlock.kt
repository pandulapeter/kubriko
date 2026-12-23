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
 * A Block that moves the Actor in relation to a place ([PlaceValue]) at a speed, taking time as it goes, through the one
 * movement step every such Block shares. It moves the Actor through its velocity, which it sets on every frame it moves and
 * clears once it stops, or once its routine stopped running it, except for turning ([TurnTowards]), which turns its body,
 * and slowing to a stop ([SlowToStop]), which changes the velocity it has.
 * One that keeps a distance ([KeepingDistance]), wanders ([Wander]), or patrols ([Patrol]) never ends on its own, unless
 * the Actor its place is gets removed.
 */
@Serializable
public sealed interface MovingBlock : TimeBlock {
    public val speed: NumberValue

    /**
     * A moving Block in relation to one place.
     */
    @Serializable
    public sealed interface ToPlace : MovingBlock {
        public val place: PlaceValue
    }

    @Serializable
    @SerialName("walkTo")
    @Description("Takes time: moves the Actor towards a place at a speed until it is there, stopping it there, when the routine goes on with the Blocks after it on the next frame. A place that is an Actor is followed as it moves; once it is removed, or where there is none, the routine goes on at once. It sets the velocity on each frame it moves, and clears it once the routine no longer runs it. A solid Actor goes around the other solid ones standing in the way, and stops at one that moves, or slides along it; where no way leads to the place, or nobody fits there, it ends at the nearest place it can get to. One that isn't solid goes straight, through everything. Only in a routine (stateRoutine or routine) or a customBlock without a result of an Actor type, outside withActors sections.")
    public data class WalkTo(
        @Description("Where it goes.")
        @SerialName("place") override val place: PlaceValue = PlaceValue.Point(),
        @Description("The speed, in scene units per second, worked out on each frame; with 0 or less it stands still until it rises. Not an edge.")
        @SerialName("speed") override val speed: NumberValue = NumberValue.Fixed(150f),
    ) : ToPlace

    /**
     * A Block that keeps the Actor at a distance from a place, which only a state switching or a routine stopping ends,
     * unless the place is an Actor that is removed.
     */
    @Serializable
    public sealed interface KeepingDistance : ToPlace {
        public val distance: NumberValue
    }

    @Serializable
    @SerialName("follow")
    @Description("Takes time: keeps the Actor within a distance of a place, moving it towards the place at a speed whenever it is farther, and leaving its velocity alone while it is near enough. It never ends on its own: a place that is an Actor is followed as it moves until it is removed, or where there is none, when the routine goes on at once; any other place, until the routine stops. A solid Actor goes around other solid ones, as walkTo does, and waits as near as it gets where no way leads on. Only in a routine (stateRoutine or routine) or a customBlock without a result of an Actor type, outside withActors sections.")
    public data class Follow(
        @Description("What it follows.")
        @SerialName("place") override val place: PlaceValue = PlaceValue.Nearest(),
        @Description("How near it stays, in scene units, worked out on each frame; 0 goes all the way. Not an edge.")
        @SerialName("distance") override val distance: NumberValue = NumberValue.Fixed(50f),
        @Description("The speed, in scene units per second, worked out on each frame; with 0 or less it stands still until it rises. Not an edge.")
        @SerialName("speed") override val speed: NumberValue = NumberValue.Fixed(150f),
    ) : KeepingDistance

    @Serializable
    @SerialName("keepAway")
    @Description("Takes time: keeps the Actor at least a distance away from a place, moving it straight away from the place at a speed whenever it is nearer, and leaving its velocity alone while it is far enough. It never ends on its own: a place that is an Actor is avoided as it moves until it is removed, or where there is none, when the routine goes on at once; any other place, until the routine stops. It goes straight: a solid Actor stops at other solid ones, or slides along them. Only in a routine (stateRoutine or routine) or a customBlock without a result of an Actor type, outside withActors sections.")
    public data class KeepAway(
        @Description("What it keeps away from.")
        @SerialName("place") override val place: PlaceValue = PlaceValue.Nearest(),
        @Description("How far it keeps, in scene units, worked out on each frame. Not an edge.")
        @SerialName("distance") override val distance: NumberValue = NumberValue.Fixed(200f),
        @Description("The speed, in scene units per second, worked out on each frame; with 0 or less it stands still until it rises. Not an edge.")
        @SerialName("speed") override val speed: NumberValue = NumberValue.Fixed(150f),
    ) : KeepingDistance

    @Serializable
    @SerialName("wander")
    @Description("Takes time: walks the Actor at a speed to a random point within a distance of a place, pauses there, then on to another, and so on. It never ends on its own: a place that is an Actor is wandered around as it moves until it is removed, or where there is none, when the routine goes on at once; any other place, until the routine stops. A solid Actor chooses points where it fits, and goes around other solid ones, as walkTo does. Only in a routine (stateRoutine or routine) or a customBlock without a result of an Actor type, outside withActors sections.")
    public data class Wander(
        @Description("What it wanders around.")
        @SerialName("place") override val place: PlaceValue = PlaceValue.Start,
        @Description("How far from the place a point may be, in scene units, worked out for each point. Not an edge.")
        @SerialName("distance") val distance: NumberValue = NumberValue.Fixed(100f),
        @Description("The speed, in scene units per second, worked out on each frame; with 0 or less it stands still until it rises. Not an edge.")
        @SerialName("speed") override val speed: NumberValue = NumberValue.Fixed(100f),
        @Description("How long it pauses at each point, in seconds, worked out at each. Not an edge.")
        @SerialName("pauseSeconds") val pauseSeconds: NumberValue = NumberValue.Fixed(1f),
    ) : ToPlace

    @Serializable
    @SerialName("turnTowards")
    @Description("Takes time: turns the Actor towards a place at a speed, the shorter way round, until it faces it, when the routine goes on with the Blocks after it on the next frame. It turns the Actor's body, so its drawing and its box or ellipse collision mask turn with it; 0 degrees faces right, and the Actor turns clockwise towards 90, down. A place that is an Actor is followed as it moves; once it is removed, or where there is none, or where the place is right on the Actor, the routine goes on at once. Only in a routine (stateRoutine or routine) or a customBlock without a result of an Actor type, outside withActors sections.")
    public data class TurnTowards(
        @Description("What it turns towards.")
        @SerialName("place") override val place: PlaceValue = PlaceValue.Nearest(),
        @Description("The speed, in degrees per second, worked out on each frame; with 0 or less it stays as it is until it rises. Not an edge.")
        @SerialName("speed") override val speed: NumberValue = NumberValue.Fixed(180f),
    ) : ToPlace

    @Serializable
    @SerialName("patrol")
    @Description("Takes time: walks the Actor at a speed to each of its places in turn, then from the first again, and so on: it never ends on its own, until the routine stops. Each place is worked out as the Actor sets off for it, so a random point is another on each round; a place that is an Actor is followed as it moves, and one that is removed, or where there is none, is passed over. A solid Actor goes around other solid ones, as walkTo does. Only in a routine (stateRoutine or routine) or a customBlock without a result of an Actor type, outside withActors sections.")
    public data class Patrol(
        @Description("The places, in the order it walks to them. With none, it takes no time.")
        @SerialName("places") val places: List<PlaceValue> = listOf(PlaceValue.Point(), PlaceValue.Start),
        @Description("The speed, in scene units per second, worked out on each frame; with 0 or less it stands still until it rises. Not an edge.")
        @SerialName("speed") override val speed: NumberValue = NumberValue.Fixed(100f),
    ) : MovingBlock

    @Serializable
    @SerialName("slowToStop")
    @Description("Takes time: slows the Actor down at a rate until it stands still, keeping its direction, when the routine goes on with the Blocks after it on the next frame; one standing still already goes on at once. It changes the velocity on each frame it runs. Only in a routine (stateRoutine or routine) or a customBlock without a result of an Actor type, outside withActors sections.")
    public data class SlowToStop(
        @Description("How much speed it loses each second, in scene units per second, worked out on each frame; with 0 or less it keeps its speed until it rises. Not an edge.")
        @SerialName("speed") override val speed: NumberValue = NumberValue.Fixed(300f),
    ) : MovingBlock
}
