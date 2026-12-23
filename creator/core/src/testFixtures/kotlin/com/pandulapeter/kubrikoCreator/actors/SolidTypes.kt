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
 * The types of the behavior tests about solid Actors: a pilgrim and a boulder that are types of their own, an arrow that
 * isn't solid, and a family of which one type isn't.
 */
object SolidTypes {

    /**
     * Moves by `pushX` and `pushY` from order 1 on, jumps to [JUMP_X] at order 2, and walks to [WALK_X] from order 3 on, counting its
     * `arrivals`; at order 4 it grows to [GROWN_SIZE], and at order 5 it
     * jumps to [PRESSED_X]. Counts the frames it hits each kind of Actor.
     */
    val pilgrim = ActorTypeDefinition(
        name = "Pilgrim",
        shape = ActorShape.RECTANGLE,
        width = SIZE,
        height = SIZE,
        isSolid = true,
        properties = numbers("order", "pushX", "pushY", "arrivals", "boulders", "pilgrims"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = order(1, push) +
                    order(2, BlockDefinition.JumpTo(NumberValue.Fixed(JUMP_X))) +
                    order(3, RoutineBlock.StartRoutine("walk")) +
                    order(4, BlockDefinition.SetSize(NumberValue.Fixed(GROWN_SIZE), NumberValue.Fixed(GROWN_SIZE))) +
                    order(5, BlockDefinition.JumpTo(NumberValue.Fixed(PRESSED_X))),
            ),
            EventDefinition(
                EventType.ROUTINE,
                routine = "walk",
                blocks = listOf(MovingBlock.WalkTo(PlaceValue.Point(NumberValue.Fixed(WALK_X)), NumberValue.Fixed(500f)), BlockDefinition.ChangeNumber("arrivals")),
            ),
            counting("Boulder", "boulders"),
            counting("Pilgrim", "pilgrims"),
        ),
    )

    /**
     * Never moves, counting the frames it is hit by a [pilgrim] and by an [arrow].
     */
    val boulder = ActorTypeDefinition(
        name = "Boulder",
        shape = ActorShape.RECTANGLE,
        width = SIZE,
        height = SIZE,
        isSolid = true,
        properties = numbers("pilgrims", "arrows"),
        events = listOf(counting("Pilgrim", "pilgrims"), counting("Arrow", "arrows")),
    )

    /**
     * Isn't solid, and flies by `pushX` and `pushY` from order 1 on.
     */
    val arrow = ActorTypeDefinition(
        name = "Arrow",
        shape = ActorShape.RECTANGLE,
        width = 20f,
        height = 20f,
        properties = numbers("order", "pushX", "pushY", "boulders"),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = order(1, push)), counting("Boulder", "boulders")),
    )

    /**
     * A round one with children, which bounces off every [boulder] if it `bounces`.
     */
    val beast = ActorTypeDefinition(
        name = "Beast",
        shape = ActorShape.CIRCLE,
        width = SIZE,
        height = SIZE,
        isSolid = true,
        properties = numbers("order", "pushX", "pushY", "bounces"),
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME, blocks = order(1, push)),
            EventDefinition(
                EventType.COLLISION,
                otherActorType = "Boulder",
                blocks = listOf(BlockDefinition.If(ConditionDefinition.Number("bounces")), BlockDefinition.BounceOffOther, BlockDefinition.End),
            ),
        ),
    )

    val bear = ActorTypeDefinition(name = "Bear", parent = "Beast")

    val phantom = ActorTypeDefinition(name = "Phantom", parent = "Beast", isSolid = false)

    val all = listOf(pilgrim, boulder, arrow, beast, bear, phantom)

    private val push get() = BlockDefinition.SetVelocity(NumberValue.Property("pushX"), NumberValue.Property("pushY"))

    private fun counting(actorType: String, property: String) = EventDefinition(EventType.COLLISION, otherActorType = actorType, blocks = listOf(BlockDefinition.ChangeNumber(property)))

    const val SIZE = 40f
    const val GROWN_SIZE = 80f
    const val JUMP_X = 300f
    const val WALK_X = 200f
    const val PRESSED_X = 61f
}
