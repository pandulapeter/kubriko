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
 * The states of [EveryBlockTypes]' Actor types, and every way Events, Blocks, conditions, and Kotlin use them: in a type
 * of its own, whose first state starts as it is added, and in the family, whose topmost type has none and whose
 * generations add their own, so its Actors start in different ones. A state of each carries an Actor: the family's, of a
 * type of its own, and the other's, of a family, whose Events reach it as their other Actor. Rules decide the states of
 * both: the type's in Events of two groups, read group by group, one grouped by a state and handing the carried Actor the
 * nearest, and one of a group no function can be named after, and the family's in a group of the child, which the
 * grandchild puts its own rule before, and a group of the grandchild's own after it, running its parent's rules of a group
 * it has none of, each with one keeping its state for a minimum time. Rules check the other Actor's state too, as a type
 * it may be (a family member's) and as the type it always is. Routines run in states of each: going round forever through
 * sections that take time, and one With Actors section with a wait, which can't, in the type of its own; the carried
 * Actor's state waiting for it; the child's, which the grandchild replaces, running its parent's routine, which it can't;
 * and ones of a state that doesn't exist and in the Manager type, which has none.
 */
object EveryStateUse {

    /**
     * The states of the type of its own: one named with a capital and a digit, which its constant splits into words.
     */
    val states: List<String> = listOf("idle", "fleeing", "isAsleep2")

    val carriedActors: List<CarriedActor> = listOf(CarriedActor("fleeing", "scarer", "EveryParent"))

    val childStates: List<String> = listOf("wandering", "chasing")

    val childCarriedActors: List<CarriedActor> = listOf(CarriedActor("chasing", "target", "EveryBlock"))

    val grandchildStates: List<String> = listOf("resting", "chasing")

    private val switching = listOf(
        BlockDefinition.SwitchState("fleeing"),
        BlockDefinition.If(ConditionDefinition.InState("fleeing", isIn = false)),
        BlockDefinition.SwitchState("isAsleep2"),
        BlockDefinition.End,
        BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.InState("idle"), ConditionDefinition.InState("missing")), isAll = false)),
        BlockDefinition.SwitchState("missing"),
        BlockDefinition.SwitchState(),
        BlockDefinition.End,
        BlockDefinition.Kotlin(code = "if (currentState == STATE_IS_ASLEEP2) switchState(STATE_IDLE)"),
    )

    /**
     * The Events of the type of its own: each kind limited to a state, two of one kind limited to different ones beside
     * one in every state, the starting and ending of each state, a switch while one ends, and ones limited to or about a
     * state it doesn't have.
     */
    val events: List<EventDefinition> = listOf(
        EventDefinition(EventType.STATE_STARTED, state = "idle", blocks = switching),
        EventDefinition(EventType.STATE_STARTED, state = "fleeing", blocks = listOf(BlockDefinition.StartTimer("calmDown", NumberValue.Fixed(2f)))),
        EventDefinition(EventType.STATE_ENDED, state = "fleeing", blocks = listOf(BlockDefinition.SwitchState("idle"), BlockDefinition.Log("Calm after {EveryParent.score}"))),
        EventDefinition(EventType.STATE_STARTED, state = "missing", blocks = listOf(BlockDefinition.Log("Never"))),
        EventDefinition(EventType.EVERY_FRAME, state = "fleeing", blocks = listOf(BlockDefinition.MoveInDirection(), BlockDefinition.MoveTowardsOther(), BlockDefinition.Kotlin(code = "other.score += 1f"))),
        EventDefinition(EventType.EVERY_FRAME, state = "isAsleep2", blocks = listOf(BlockDefinition.Stop())),
        EventDefinition(EventType.EVERY_FRAME, state = "missing", blocks = listOf(BlockDefinition.Log("Never"))),
        EventDefinition(
            EventType.EVERY_FRAME,
            blocks = listOf(
                BlockDefinition.Repeat(NumberValue.TimeInState()),
                BlockDefinition.Log("A second more"),
                BlockDefinition.End,
                BlockDefinition.WithActors("EveryParent"),
                BlockDefinition.SetVelocity(x = NumberValue.TimeInState("EveryChild"), y = NumberValue.TimeInState("EveryParent"), onOther = true),
                BlockDefinition.End,
            ),
        ),
        EventDefinition(EventType.TIMER_FINISHED, timer = "calmDown", state = "fleeing", blocks = listOf(BlockDefinition.SwitchState("idle"))),
        EventDefinition(EventType.COLLISION, otherActorType = "Ball", state = "idle", blocks = listOf(BlockDefinition.SwitchState("fleeing"), BlockDefinition.BounceOffOther)),
        EventDefinition(EventType.COLLISION, otherActorType = "EveryParent", state = "idle", blocks = listOf(BlockDefinition.SwitchState("fleeing"))),
        EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, state = "isAsleep2", blocks = listOf(BlockDefinition.SwitchState("idle"))),
        EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE, state = "fleeing", blocks = listOf(BlockDefinition.Log("Released"))),
        EventDefinition(EventType.KEY_HELD, key = KeyChoice.SPACE, state = "idle", blocks = listOf(BlockDefinition.Log("Held"))),
        EventDefinition(EventType.EDGE_TOUCHED, state = "fleeing", blocks = listOf(BlockDefinition.BounceOffEdge)),
        EventDefinition(EventType.LEFT_SCENE, state = "fleeing", blocks = listOf(BlockDefinition.SwitchState("idle"))),
        EventDefinition(EventType.REMOVED_FROM_SCENE, state = "isAsleep2", blocks = listOf(BlockDefinition.Log("Gone while asleep"))),
        EventDefinition(
            EventType.DECIDE_STATE,
            blocks = listOf(
                BlockDefinition.If(ConditionDefinition.InState("isAsleep2")),
                BlockDefinition.If(ConditionDefinition.Chance()),
                BlockDefinition.SwitchState("idle"),
                BlockDefinition.End,
                BlockDefinition.End,
                BlockDefinition.WithActors("EveryParent", which = WhichActors.NEAREST),
                BlockDefinition.If(
                    ConditionDefinition.Combined(
                        listOf(
                            ConditionDefinition.Chance(NumberValue.Fixed(1f)),
                            ConditionDefinition.InState("wandering", isIn = false, actorType = "EveryChild"),
                            ConditionDefinition.InState("resting", actorType = "EveryGrandchild"),
                        ),
                        isAll = false,
                    ),
                ),
                BlockDefinition.SwitchState("fleeing"),
                BlockDefinition.End,
                BlockDefinition.End,
                BlockDefinition.SwitchState("missing"),
            ),
        ),
        EventDefinition(EventType.DECIDE_STATE, group = "calm", blocks = listOf(BlockDefinition.Repeat(NumberValue.Fixed(2f)), BlockDefinition.SwitchState("idle", minimumSeconds = NumberValue.Fixed(0.5f)), BlockDefinition.End)),
        EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("isAsleep2"), BlockDefinition.End)),
        EventDefinition(EventType.DECIDE_STATE, group = "Not a group", blocks = listOf(BlockDefinition.SwitchState("idle"))),
        EventDefinition(
            EventType.STATE_ROUTINE,
            state = "idle",
            blocks = listOf(
                BlockDefinition.Log("Looking around"),
                TimeBlock.RepeatForever,
                BlockDefinition.If(ConditionDefinition.Chance()),
                TimeBlock.Wait(NumberValue.Fixed(0.5f)),
                BlockDefinition.Else,
                BlockDefinition.Repeat(NumberValue.Fixed(2f)),
                BlockDefinition.SetVelocity(x = NumberValue.Fixed(10f)),
                TimeBlock.Wait(NumberValue.Fixed(0.25f)),
                BlockDefinition.End,
                BlockDefinition.End,
                BlockDefinition.WithActors("EveryParent"),
                TimeBlock.Wait(),
                BlockDefinition.SetVelocity(onOther = true),
                BlockDefinition.End,
                BlockDefinition.Kotlin(code = "if (score > 10f) return"),
                TimeBlock.WaitUntil(ConditionDefinition.InState("fleeing", isIn = false)),
                BlockDefinition.End,
                BlockDefinition.Log("Never reached"),
            ),
        ),
        EventDefinition(EventType.STATE_ROUTINE, state = "fleeing", blocks = listOf(BlockDefinition.MoveTowardsOther(), MovingBlock.WalkTo(PlaceValue.Other), TimeBlock.WaitUntil(ConditionDefinition.Distance(ActorTypeValue.Fixed("EveryParent"), Comparison.GREATER, NumberValue.Fixed(500f))), BlockDefinition.SwitchState("idle"))),
        EventDefinition(EventType.STATE_ROUTINE, state = "missing", blocks = listOf(TimeBlock.Wait())),
    )

    /**
     * The child's Events: the state it adds starting, and an Event limited to it beside its parent's in every state.
     */
    val childEvents: List<EventDefinition> = listOf(
        EventDefinition(EventType.STATE_STARTED, state = "chasing", blocks = listOf(BlockDefinition.Log("Chasing {EveryBlock.title}"))),
        EventDefinition(EventType.EVERY_FRAME, state = "chasing", blocks = listOf(BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("EveryBlock")), BlockDefinition.MoveTowardsOther())),
        EventDefinition(EventType.COLLISION, otherActorType = "EveryBlock", state = "chasing", blocks = listOf(BlockDefinition.SwitchState("chasing"))),
        EventDefinition(
            EventType.DECIDE_STATE,
            group = "danger",
            blocks = listOf(
                BlockDefinition.WithActors("EveryBlock", which = WhichActors.NEAREST),
                BlockDefinition.If(ConditionDefinition.InState("isAsleep2", isIn = false, actorType = "EveryBlock")),
                BlockDefinition.SwitchState("chasing", minimumSeconds = NumberValue.Property("score")),
                BlockDefinition.End,
                BlockDefinition.End,
            ),
        ),
    )

    /**
     * The grandchild's Events: replacing the child's Event limited to the state they share, and one about the state it
     * adds, which it starts in after the inherited one.
     */
    val grandchildEvents: List<EventDefinition> = listOf(
        EventDefinition(EventType.EVERY_FRAME, state = "chasing", blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.SwitchState("resting"))),
        EventDefinition(EventType.STATE_ENDED, state = "resting", blocks = listOf(BlockDefinition.If(ConditionDefinition.InState("chasing")), BlockDefinition.Log("Odd"), BlockDefinition.End)),
        EventDefinition(EventType.DECIDE_STATE, group = "danger", blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("resting"), BlockDefinition.End, BlockDefinition.RunParentEvent)),
        EventDefinition(EventType.DECIDE_STATE, group = "tired", blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.RunParentEvent, BlockDefinition.End, BlockDefinition.SwitchState("wandering"))),
        EventDefinition(EventType.STATE_ROUTINE, state = "wandering", blocks = listOf(BlockDefinition.RunParentEvent, TimeBlock.Wait(NumberValue.Property("extra")), BlockDefinition.SwitchState("resting"))),
        EventDefinition(EventType.STATE_ROUTINE, state = "resting", blocks = listOf(BlockDefinition.Stop(), TimeBlock.Wait(NumberValue.Fixed(3f)))),
    )

    /**
     * A Manager type's: Blocks and an Event limited to a state, none of which it can have, its own time in a state, which it
     * doesn't have either, and the other Actor's, which it reads.
     */
    val managerEvents: List<EventDefinition> = listOf(
        EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SwitchState("idle"), BlockDefinition.If(ConditionDefinition.InState("idle")), BlockDefinition.Log("Never"), BlockDefinition.End)),
        EventDefinition(EventType.EVERY_FRAME, state = "idle", blocks = listOf(BlockDefinition.Log("Never"))),
        EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState("idle"))),
        EventDefinition(EventType.STATE_ROUTINE, state = "idle", blocks = listOf(TimeBlock.Wait())),
        EventDefinition(
            EventType.EVERY_FRAME,
            blocks = listOf(
                BlockDefinition.Repeat(NumberValue.TimeInState()),
                BlockDefinition.Log("Never"),
                BlockDefinition.End,
                BlockDefinition.WithActors("EveryBlock"),
                BlockDefinition.Repeat(NumberValue.TimeInState("EveryBlock")),
                BlockDefinition.Log("A second of the Actor"),
                BlockDefinition.End,
                BlockDefinition.End,
            ),
        ),
    )
}
