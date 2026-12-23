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
 * The types of the behavior tests about solid Actors going around others: a round courier going anywhere it is told to, its
 * child that isn't solid, and a keeper that stays inside the Scene. What they go around are the boulders of [SolidTypes].
 */
object GoingAroundTypes {

    /**
     * From order 1 on, walks to `goalX` and `goalY` at `speed`, counting its `arrivals`; from order 2 on, follows the nearest arrow; from
     * order 3 on, wanders around where it started; from order 4 on, patrols between the goal and where it started; and from
     * order 5 on, keeps away from the nearest arrow.
     */
    val courier = ActorTypeDefinition(
        name = "Courier",
        shape = ActorShape.CIRCLE,
        width = SolidTypes.SIZE,
        height = SolidTypes.SIZE,
        isSolid = true,
        properties = numbers("order", "goalX", "goalY", "arrivals") + PropertyDefinition.Number("speed", initialValue = 300f),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf("walk", "follow", "wander", "patrol", "flee").flatMapIndexed { index, routine -> order(index + 1, RoutineBlock.StartRoutine(routine)) },
            ),
            routine("walk", MovingBlock.WalkTo(goal, NumberValue.Property("speed")), BlockDefinition.ChangeNumber("arrivals")),
            routine("follow", MovingBlock.Follow(PlaceValue.Nearest("Arrow"), NumberValue.Fixed(FOLLOWING_DISTANCE), speed)),
            routine("wander", MovingBlock.Wander(PlaceValue.Start, NumberValue.Fixed(WANDERING_DISTANCE), speed, pauseSeconds = NumberValue.Fixed(0.1f))),
            routine("patrol", MovingBlock.Patrol(listOf(goal, PlaceValue.Start), speed)),
            routine("flee", MovingBlock.KeepAway(PlaceValue.Nearest("Arrow"), NumberValue.Fixed(400f), speed)),
        ),
    )

    val specter = ActorTypeDefinition(name = "Specter", parent = "Courier", isSolid = false)

    /**
     * Walks to `goalX` and `goalY` from the start, never leaving the Scene.
     */
    val keeper = ActorTypeDefinition(
        name = "Keeper",
        shape = ActorShape.CIRCLE,
        width = SolidTypes.SIZE,
        height = SolidTypes.SIZE,
        isSolid = true,
        staysInsideScene = true,
        properties = numbers("goalX", "goalY", "arrivals"),
        events = listOf(
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(RoutineBlock.StartRoutine("walk"))),
            routine("walk", MovingBlock.WalkTo(goal, speed), BlockDefinition.ChangeNumber("arrivals")),
        ),
    )

    val all = listOf(courier, specter, keeper)

    private val goal get() = PlaceValue.Point(NumberValue.Property("goalX"), NumberValue.Property("goalY"))
    private val speed get() = NumberValue.Fixed(300f)

    private fun routine(name: String, vararg blocks: BlockDefinition) = EventDefinition(EventType.ROUTINE, routine = name, blocks = blocks.toList())

    const val FOLLOWING_DISTANCE = 50f
    const val WANDERING_DISTANCE = 100f
}
