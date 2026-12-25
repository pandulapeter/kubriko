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
 * The cast of [EveryBlockTypes] and every way Blocks, values, and conditions name one of it: a member of the type of its own, with
 * a value for a Property of every kind that has some, one of a family's last generation with none, one whose type is gone,
 * and one nothing is known of; by the type of its own and by the Manager type, which has no Actor to be the member itself.
 */
object EveryCastUse {
    private const val SMITH = "Smith"
    private const val ELDER = "Elder"
    private const val NOBODY = "Nobody"
    private val smith = ActorTypeValue.Fixed(SMITH)

    val cast: List<CastMemberDefinition> = listOf(
        CastMemberDefinition(
            name = SMITH,
            actorType = "EveryBlock",
            title = "The \"old\" smith's",
            description = "Shoes the horses",
            portrait = "drawable/every-block.png",
            values = listOf(PropertyDefinition.Number("score", 9f), PropertyDefinition.Text("title", "Say \"\$hi\""), PropertyDefinition.Toggle("isShielded", initialValue = true)),
        ),
        CastMemberDefinition(ELDER, "EveryGrandchild"),
        CastMemberDefinition("Ghost"),
    )

    private val checks = (CastCheck.entries.flatMap { check -> listOf(SMITH, ELDER, NOBODY).map { ConditionDefinition.CastMember(it, check) } } + ConditionDefinition.CastMember(SMITH, CastCheck.GONE, isSo = false) + ConditionDefinition.CastMember())
        .flatMap { listOf(BlockDefinition.If(it), BlockDefinition.End) }

    private val acting = listOf(
        BlockDefinition.WithActors(SMITH),
        BlockDefinition.RemoveOther,
        BlockDefinition.End,
        BlockDefinition.WithActors(ELDER, WhichActors.NEAREST),
        BlockDefinition.If(ConditionDefinition.CastMember(ELDER, CastCheck.OTHER_ACTOR)),
        BlockDefinition.RemoveOther,
        BlockDefinition.End,
        BlockDefinition.End,
        BlockDefinition.SendEvent("LevelUp", EventReceivers.ACTORS_OF_TYPE, SMITH),
        BlockDefinition.SendEvent("LevelUp", EventReceivers.ACTORS_OF_TYPE, ELDER),
        BlockDefinition.AddActor(smith, NumberValue.Fixed(1f), arguments = listOf(BlockArgument.Number("score", NumberValue.Fixed(3f)))),
        BlockDefinition.AddActor(ActorTypeValue.Fixed(ELDER), isRelative = false),
        BlockDefinition.If(ConditionDefinition.InState("fleeing", actorType = SMITH)),
        BlockDefinition.End,
        BlockDefinition.If(ConditionDefinition.InState("resting", isIn = false, actorType = ELDER)),
        BlockDefinition.End,
    )

    /**
     * The Events of the type of its own, whose Actors may be a member.
     */
    val events: List<EventDefinition> = listOf(
        EventDefinition(
            EventType.EVERY_FRAME,
            blocks = acting + checks + listOf(
                BlockDefinition.MoveTowardsNearest(smith),
                BlockDefinition.SetVelocity(NumberValue.DistanceTo(ELDER), NumberValue.DirectionTo(SMITH)),
                BlockDefinition.SetVelocity(NumberValue.TimeInState(SMITH), NumberValue.TimeInState(ELDER)),
                BlockDefinition.If(ConditionDefinition.CanSee(SMITH, blockedBy = listOf("EveryParent"))),
                BlockDefinition.End,
                BlockDefinition.If(ConditionDefinition.Distance(smith)),
                BlockDefinition.End,
            ),
        ),
        EventDefinition(EventType.ROUTINE, routine = "visit", blocks = listOf(MovingBlock.WalkTo(PlaceValue.Nearest(SMITH)), MovingBlock.Follow(PlaceValue.Nearest(ELDER)))),
        EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(RoutineBlock.StartRoutine("visit"))),
        EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(BlockDefinition.If(ConditionDefinition.CastMember(SMITH, CastCheck.GONE)), BlockDefinition.Log("Gone"), BlockDefinition.End)),
    )

    val managerEvents: List<EventDefinition> = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = acting + checks))
}
