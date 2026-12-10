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
 * The types the behavior tests of a frame's time play: how far a frame moves an Actor, by its velocity and by a moving
 * Block, beside a Timer counting the same time.
 */
object FrameTimeTypes {

    /**
     * Goes right at [SPEED] from the moment it is added, until a Timer of [RUNNING_SECONDS] started then stops it.
     */
    val runner = ActorTypeDefinition(
        name = "Runner",
        events = listOf(
            EventDefinition(
                EventType.ADDED_TO_SCENE,
                blocks = listOf(
                    BlockDefinition.SetVelocity(x = NumberValue.Fixed(SPEED)),
                    BlockDefinition.StartTimer("stop", NumberValue.Fixed(RUNNING_SECONDS)),
                ),
            ),
            EventDefinition(EventType.TIMER_FINISHED, timer = "stop", blocks = listOf(BlockDefinition.Stop())),
        ),
    )

    /**
     * Walks right at [SPEED] towards a point [WALKING_DISTANCE] away, with a walk Block of its routine.
     */
    val walker = ActorTypeDefinition(
        name = "Walker",
        states = listOf("walking"),
        events = listOf(
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "walking",
                blocks = listOf(MovingBlock.WalkTo(PlaceValue.Point(NumberValue.Fixed(WALKING_DISTANCE)), NumberValue.Fixed(SPEED))),
            ),
        ),
    )

    val all: List<BlockTypeDefinition> = listOf(runner, walker)

    /**
     * How fast the types move, in scene units per second.
     */
    const val SPEED = 100f

    /**
     * How long a [runner] runs for.
     */
    const val RUNNING_SECONDS = 1f

    /**
     * How far right of the Scene's center a [walker] walks to.
     */
    const val WALKING_DISTANCE = 1_000f
}
