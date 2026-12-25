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
 * The types the behavior tests of custom Blocks given another Actor play: a [hammer] driving in [nail]s with its own ones, a parent's
 * its [mallet] replaces, and a Manager type's.
 */
object GivenOtherTypes {
    private const val STRIKE = "strike"
    private const val PULL = "pull"
    private const val DEPTH = "depthOf"

    /**
     * How deep it is.
     */
    val nail = ActorTypeDefinition(name = "Nail", properties = numbers("depth"))
    val tack = ActorTypeDefinition(name = "Tack", parent = "Nail")

    /**
     * On order 1 it strikes every nail with a force of 2, on 2 [toolbox] pulls every tack out, on 3 it notes how deep the nearest nail
     * is in `seen`, and on 4 it strikes the nearest nail until it is gone. A nail 5 deep is removed.
     */
    val hammer = ActorTypeDefinition(
        name = "Hammer",
        properties = numbers("order", "seen", "blows"),
        events = listOf(
            EventDefinition(
                EventType.CUSTOM_BLOCK,
                name = STRIKE,
                otherActorType = "Nail",
                parameters = listOf(PropertyDefinition.Number("force", 1f)),
                blocks = listOf(
                    BlockDefinition.ChangeNumber("depth", NumberValue.Property("force"), manager = "Nail"),
                    BlockDefinition.If(ConditionDefinition.Number("depth", Comparison.GREATER_OR_EQUAL, NumberValue.Fixed(5f), manager = "Nail")),
                    BlockDefinition.RemoveOther,
                    BlockDefinition.End,
                ),
            ),
            EventDefinition(EventType.CUSTOM_BLOCK, name = DEPTH, otherActorType = "Nail", result = CustomBlockResult.NUMBER, blocks = listOf(BlockDefinition.ResultNumber(NumberValue.Property("depth", "Nail")))),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = order(1, BlockDefinition.WithActors("Nail"), BlockDefinition.CallBlock(STRIKE, arguments = listOf(BlockArgument.Number("force", NumberValue.Fixed(2f)))), BlockDefinition.End) +
                    order(2, BlockDefinition.WithActors("Tack"), BlockDefinition.CallBlock(PULL, manager = "Toolbox"), BlockDefinition.End) +
                    order(3, BlockDefinition.WithActors("Nail", WhichActors.NEAREST), BlockDefinition.SetNumber("seen", NumberValue.Result(DEPTH)), BlockDefinition.End) +
                    order(4, BlockDefinition.WithActors("Nail", WhichActors.NEAREST), BlockDefinition.CallBlock(STRIKE), BlockDefinition.End),
            ),
        ),
    )

    /**
     * A hammer that counts its `blows`.
     */
    val mallet = ActorTypeDefinition(
        name = "Mallet",
        parent = "Hammer",
        events = listOf(
            EventDefinition(
                EventType.CUSTOM_BLOCK,
                name = STRIKE,
                otherActorType = "Nail",
                parameters = listOf(PropertyDefinition.Number("force", 1f)),
                blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.ChangeNumber("blows")),
            ),
        ),
    )
    val toolbox = ManagerTypeDefinition(
        name = "Toolbox",
        events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = PULL, otherActorType = "Nail", blocks = listOf(BlockDefinition.SetNumber("depth", manager = "Nail")))),
    )
    val all: List<BlockTypeDefinition> = listOf(nail, tack, hammer, mallet, toolbox)
}
