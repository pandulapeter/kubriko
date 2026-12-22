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
 * Actor types of [EveryBlockTypes] whose code only another type's Blocks change, by being counted, having the time in their
 * state read, or being scaled (moved and drawn, every Actor is already, by an Event of hand-written Kotlin): each with a
 * type of its own doing that and nothing else, so that a cache of the generated code missing one of them can't be saved by
 * another.
 */
object EveryChangeOfAnother {
    private val counted = ActorTypeDefinition(name = "EveryCounted", shape = ActorShape.RECTANGLE)
    private val timed = ActorTypeDefinition(name = "EveryTimed", shape = ActorShape.RECTANGLE, states = listOf("waiting", "done"))
    private val scaled = ActorTypeDefinition(name = "EveryScaled", shape = ActorShape.RECTANGLE)

    val types: List<ActorTypeDefinition> = listOf(
        counted,
        timed,
        scaled,
        acting("EveryCounting", BlockDefinition.If(ConditionDefinition.ActorCount(counted.name)), BlockDefinition.Log("Counted"), BlockDefinition.End),
        acting(
            "EveryTiming",
            BlockDefinition.WithActors(timed.name),
            BlockDefinition.Repeat(NumberValue.TimeInState(timed.name)),
            BlockDefinition.Log("A second more"),
            BlockDefinition.End,
            BlockDefinition.End,
        ),
        acting("EveryScaling", BlockDefinition.WithActors(scaled.name), BlockDefinition.SetScale(NumberValue.Fixed(2f), onOther = true), BlockDefinition.End),
    )

    private fun acting(name: String, vararg blocks: BlockDefinition) =
        ActorTypeDefinition(name = name, shape = ActorShape.RECTANGLE, events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList())))
}
