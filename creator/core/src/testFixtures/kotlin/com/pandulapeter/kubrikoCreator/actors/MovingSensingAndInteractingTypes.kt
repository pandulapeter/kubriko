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
 * The types the behavior tests of moving, sensing, and interacting play: an Actor with a routine for each moving Block and
 * each kind of place, one that looks and measures, and the Actor that interacts with those offering it something.
 */
object MovingSensingAndInteractingTypes {

    /**
     * What the others go after, look for, and measure to: [REMOVE_ORDER] makes it remove itself.
     */
    val quarry = ActorTypeDefinition(
        name = "Quarry",
        properties = numbers("order"),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = order(REMOVE_ORDER, BlockDefinition.RemoveSelf))),
    )

    /**
     * Starts the routine of the number `order` is among [hikes], from 1, or stops them all with [STOP_ORDER], in which case
     * it also moves right at [SPEED] if it `bolts`. After its moving Block, each routine counts it (`ends`), and whether its
     * Actor was gone (`losses`), and drifts on with the velocity `driftX` and `driftY` if it `drifts`.
     */
    val hiker = ActorTypeDefinition(
        name = "Hiker",
        properties = numbers("order", "ends", "losses", "drifts", "driftX", "driftY", "bolts"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = hikes.keys.flatMapIndexed { index, routine -> order(index + 1, RoutineBlock.StartRoutine(routine)) } +
                    BlockDefinition.If(ConditionDefinition.Number("order", Comparison.EQUAL, NumberValue.Fixed(STOP_ORDER.toFloat()))) +
                    hikes.keys.map { RoutineBlock.StopRoutine(it) } +
                    BlockDefinition.SetNumber("order") +
                    BlockDefinition.If(ConditionDefinition.Number("bolts")) +
                    BlockDefinition.SetVelocity(NumberValue.Fixed(SPEED)) +
                    BlockDefinition.End +
                    BlockDefinition.End,
            ),
        ) + hikes.map { (routine, block) ->
            EventDefinition(
                EventType.ROUTINE,
                routine = routine,
                blocks = listOf(
                    block,
                    BlockDefinition.ChangeNumber("ends"),
                    BlockDefinition.If(ConditionDefinition.LostActor()),
                    BlockDefinition.ChangeNumber("losses"),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.Number("drifts")),
                    BlockDefinition.SetVelocity(NumberValue.Property("driftX"), NumberValue.Property("driftY")),
                    BlockDefinition.End,
                ),
            )
        },
    )

    /**
     * Bounces off the edges and every [hedge], moving as `pushX` and `pushY` say from order 1 on, or walking right to
     * [POINT_X] from order 2 until 3.
     */
    val rambler = ActorTypeDefinition(
        name = "Rambler",
        properties = numbers("order", "pushX", "pushY"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = order(1, BlockDefinition.SetVelocity(NumberValue.Property("pushX"), NumberValue.Property("pushY"))) +
                    order(2, RoutineBlock.StartRoutine("walk")) +
                    order(3, RoutineBlock.StopRoutine("walk")),
            ),
            EventDefinition(EventType.ROUTINE, routine = "walk", blocks = listOf(MovingBlock.WalkTo(PlaceValue.Point(NumberValue.Fixed(POINT_X)), NumberValue.Fixed(SPEED)))),
            EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(BlockDefinition.BounceOffEdge)),
            EventDefinition(EventType.COLLISION, otherActorType = "Hedge", blocks = listOf(BlockDefinition.BounceOffOther)),
        ),
    )

    /**
     * Turns away from the edges in a custom Block of its own, which it calls on every frame and which counts its `calls`, moving as
     * `pushX` says from order 1 on.
     */
    val pacer = ActorTypeDefinition(
        name = "Pacer",
        properties = numbers("order", "pushX", "calls"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("turnBack")) + order(1, BlockDefinition.SetVelocity(NumberValue.Property("pushX"), NumberValue.Fixed(0f)))),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "turnBack", blocks = listOf(BlockDefinition.BounceOffEdge, BlockDefinition.ChangeNumber("calls"))),
        ),
    )

    /**
     * A child that stays inside the Scene, and turns back only in its edge Event, through the custom Block it inherits.
     */
    val captive = ActorTypeDefinition(
        name = "Captive",
        parent = "Pacer",
        staysInsideScene = true,
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = order(1, BlockDefinition.SetVelocity(NumberValue.Property("pushX"), NumberValue.Fixed(0f)))),
            EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(BlockDefinition.CallBlock("turnBack"))),
        ),
    )

    /**
     * What stands in the way of a [spotter]'s sight, and of a [rambler].
     */
    val hedge = ActorTypeDefinition(name = "Hedge", width = HEDGE_SIZE, height = HEDGE_SIZE)

    /**
     * Notes on every frame whether it `sees` a [quarry] within [SIGHT_DISTANCE] in the quarter turn around where it is
     * `facing`, past every [hedge], how far the nearest is and in which direction, and how many are within [SIGHT_DISTANCE].
     */
    val spotter = ActorTypeDefinition(
        name = "Spotter",
        properties = numbers("facing", "sees", "distance", "direction", "count"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.If(
                        ConditionDefinition.CanSee("Quarry", NumberValue.Fixed(SIGHT_DISTANCE), NumberValue.Fixed(90f), NumberValue.Property("facing"), listOf("Hedge")),
                        checkedEvery = NumberValue.Fixed(0f),
                    ),
                    BlockDefinition.SetNumber("sees", NumberValue.Fixed(1f)),
                    BlockDefinition.Else,
                    BlockDefinition.SetNumber("sees"),
                    BlockDefinition.End,
                    BlockDefinition.SetNumber("distance", NumberValue.DistanceTo("Quarry")),
                    BlockDefinition.SetNumber("direction", NumberValue.DirectionTo("Quarry")),
                    BlockDefinition.SetNumber("count", NumberValue.ActorsWithin("Quarry", NumberValue.Fixed(SIGHT_DISTANCE))),
                ),
            ),
        ),
    )

    /**
     * The Actor that interacts, showing what it is offered (`offer`): [REMOVE_ORDER] makes it remove itself.
     */
    val visitor = ActorTypeDefinition(
        name = "Visitor",
        properties = numbers("order") + PropertyDefinition.Text("offer"),
        interacts = Interactor(button = GamepadButtonChoice.SOUTH),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = order(REMOVE_ORDER, BlockDefinition.RemoveSelf) + BlockDefinition.SetText("offer", TextValue.Offered))),
    )

    /**
     * A [visitor] that is solid and stays when the Scene changes.
     */
    val patron = ActorTypeDefinition(name = "Patron", parent = "Visitor", staysBetweenScenes = true, isSolid = true)

    /**
     * Offers what its `sign` says within its `reach` while it is `open`, counting how often it came into reach, left it, and
     * was used. One that `closes` closes every booth as it leaves reach, and [REMOVE_ORDER] makes it remove itself.
     */
    val booth = ActorTypeDefinition(
        name = "Booth",
        properties = listOf(PropertyDefinition.Text("sign", initialValue = "Buy"), PropertyDefinition.Number("open", initialValue = 1f), PropertyDefinition.Number("reach", initialValue = 100f)) +
            numbers("order", "arrivals", "departures", "uses", "closes"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = order(REMOVE_ORDER, BlockDefinition.RemoveSelf)),
            EventDefinition(
                EventType.OFFER_INTERACTION,
                blocks = listOf(BlockDefinition.If(ConditionDefinition.Number("open")), OfferInteraction(TextValue.Property("sign"), NumberValue.Property("reach")), BlockDefinition.End),
            ),
            EventDefinition(EventType.IN_REACH, blocks = listOf(BlockDefinition.ChangeNumber("arrivals"))),
            EventDefinition(
                EventType.OUT_OF_REACH,
                blocks = listOf(
                    BlockDefinition.ChangeNumber("departures"),
                    BlockDefinition.If(ConditionDefinition.Number("closes")),
                    BlockDefinition.SendEvent(CLOSE, EventReceivers.ACTORS_OF_TYPE, "Booth"),
                    BlockDefinition.End,
                ),
            ),
            EventDefinition(EventType.INTERACTED_WITH, blocks = listOf(BlockDefinition.ChangeNumber("uses"))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = CLOSE, blocks = listOf(BlockDefinition.SetNumber("open"))),
        ),
    )

    val all: List<BlockTypeDefinition> = listOf(quarry, hiker, rambler, pacer, captive, hedge, spotter, visitor, patron, booth)

    val customEvents: List<CustomEventDefinition> = listOf(CustomEventDefinition(CLOSE))

    /**
     * The moving Block of each of a [hiker]'s routines, by its name, in the order of their numbers.
     */
    val hikes: Map<String, MovingBlock>
        get() {
            val point = PlaceValue.Point(NumberValue.Fixed(POINT_X))
            val nearest = PlaceValue.Nearest("Quarry")
            val marker = PlaceValue.Marker(TextValue.Fixed(MARKER))
            val speed = NumberValue.Fixed(SPEED)
            val distance = NumberValue.Fixed(DISTANCE)
            val pause = NumberValue.Fixed(PAUSE_SECONDS)
            return mapOf(
                "walkToPoint" to MovingBlock.WalkTo(point, speed),
                "walkToQuarry" to MovingBlock.WalkTo(nearest, speed),
                "walkToMarker" to MovingBlock.WalkTo(marker, speed),
                "walkToStart" to MovingBlock.WalkTo(PlaceValue.Start, speed),
                "follow" to MovingBlock.Follow(nearest, distance, speed),
                "keepAway" to MovingBlock.KeepAway(nearest, distance, speed),
                "wanderAtStart" to MovingBlock.Wander(PlaceValue.Start, distance, speed, pause),
                "wanderAroundQuarry" to MovingBlock.Wander(nearest, distance, speed, pause),
                "turn" to MovingBlock.TurnTowards(nearest, NumberValue.Fixed(TURN_SPEED)),
                "patrol" to MovingBlock.Patrol(listOf(point, nearest, marker, PlaceValue.Start), speed),
                "slow" to MovingBlock.SlowToStop(NumberValue.Fixed(SPEED)),
            )
        }

    private const val CLOSE = "Close"

    const val REMOVE_ORDER = 1
    const val STOP_ORDER = 100

    /**
     * How fast a [hiker] walks, in scene units per second, how much it slows down each second, and how fast it turns, in
     * degrees.
     */
    const val SPEED = 500f
    const val TURN_SPEED = 180f

    /**
     * Where [hikes] go: the point, and the name of the Marker.
     */
    const val POINT_X = 100f
    const val MARKER = "camp"

    /**
     * How near or far a [hiker] keeps, and how far it wanders, pausing for [PAUSE_SECONDS].
     */
    const val DISTANCE = 50f
    const val PAUSE_SECONDS = 0.1f

    const val HEDGE_SIZE = 20f
    const val SIGHT_DISTANCE = 300f
}
